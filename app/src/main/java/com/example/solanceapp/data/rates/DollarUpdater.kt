package com.example.solanceapp.data.rates

import android.content.Context
import android.util.Log
import com.example.solanceapp.data.repository.FinanceRepository
import com.google.gson.JsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/**
 * Mantiene al día el tipo de cambio de referencia. Es lo único que la app busca en internet: solo si hay una tarjeta que
 * da por dólar, y solo se pide una lista de fechas por año. No sale nada de las compras.
 */
@Singleton
class DollarUpdater(private val file: File, private val finance: FinanceRepository, private val rates: DollarRates, private val fetch: suspend (String) -> String) {
    @Inject constructor(@ApplicationContext context: Context, finance: FinanceRepository, rates: DollarRates) :
        this(File(context.noBackupFilesDir, "dollar.txt"), finance, rates, ::download)

    private val opened = MutableStateFlow(0)
    private var checkedAt = 0L
    /** Desde cuándo se pidió la última lista completa: si el servicio no llega tan atrás, no se vuelve a pedir. */
    private var askedFrom: LocalDate? = null

    /** Se volvió a la app: quizá ya se publicó el de hoy. */
    fun check() { opened.value++ }

    suspend fun watch() {
        withContext(Dispatchers.IO) { load() }
        val needed = combine(finance.getAllCards(), finance.getAllTransactions()) { cards, purchases ->
            val ids = cards.filter { it.reward?.followsDollar == true }.map { it.id }.toSet()
            if (ids.isEmpty()) return@combine null
            // Por año completo: la fecha de la primera compra no tiene por qué saberse.
            val oldest = purchases.filter { it.cardId in ids }.minOfOrNull { it.date } ?: System.currentTimeMillis()
            Instant.ofEpochMilli(oldest).atZone(ZoneId.systemDefault()).toLocalDate().withDayOfYear(1)
        }.distinctUntilChanged()
        combine(needed, opened, ::Pair).collectLatest { (from, _) ->
            var wait = 60_000L
            // Volver a la app a media descarga no la tira: termina, y lo siguiente ya la encuentra hecha.
            while (from != null && !withContext(NonCancellable) { refresh(from) }) {
                delay(wait)
                wait = (wait * 3).coerceAtMost(60 * 60_000L)
            }
        }
    }

    /** Falso si no se pudo y conviene volver a intentar. */
    internal suspend fun refresh(from: LocalDate, today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()): Boolean {
        val table = rates.table.value
        val start = from.coerceAtLeast(today.minusYears(MAX_YEARS)).coerceAtMost(today)
        val covered = !table.isEmpty && (table.first!! <= start.plusDays(MAX_GAP) || askedFrom?.let { it <= start } == true)
        if (covered && (table.last == today || now - checkedAt < CHECK_EVERY)) return true
        // Los días de sobra traen el último publicado aunque hoy sea festivo.
        val since = if (covered) table.last!!.minusDays(3) else start.minusDays(MAX_GAP)
        val days = SOURCES.firstNotNullOfOrNull { source ->
            try {
                parse(fetch("$HOST?from=$since&base=USD&quotes=MXN$source")).takeIf { it.isNotEmpty() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("DollarUpdater", "No se pudo consultar el dólar", error)
                null
            }
        } ?: return false
        val updated = table + days
        checkedAt = now
        if (covered && updated == table) return true
        if (!covered) askedFrom = start
        rates.set(updated)
        try {
            withContext(Dispatchers.IO) { save(updated) }
        } catch (error: IOException) {
            Log.w("DollarUpdater", "No se pudo guardar el dólar", error)
        }
        return true
    }

    internal fun load() {
        if (!file.exists()) return
        val text = file.readText()
        askedFrom = text.lineSequence().first().removePrefix(FROM).toLongOrNull()?.let(LocalDate::ofEpochDay)
        rates.set(DollarTable.parse(text))
    }

    /** Se escribe aparte y se cambia de golpe: si se corta a la mitad, queda lo anterior. */
    private fun save(table: DollarTable) {
        val fresh = File(file.path + ".new")
        fresh.writeText("$FROM${askedFrom?.toEpochDay() ?: ""}\n${table.format()}")
        if (!fresh.renameTo(file)) throw IOException("No se pudo reemplazar ${file.name}")
    }

    internal companion object {
        const val FROM = "desde="
        const val HOST = "https://api.frankfurter.dev/v2/rates"
        /** Primero el FIX de Banxico; si no está, el que se arma con varios bancos centrales. */
        val SOURCES = listOf("&providers=BANXICO", "")
        const val MAX_YEARS = 10L
        const val MAX_GAP = 7L
        const val CHECK_EVERY = 3 * 60 * 60_000L
        const val MAX_CHARS = 2_000_000

        /** Un renglón incompleto se salta; los demás sirven. */
        fun parse(json: String): Map<Long, Double> = JsonParser.parseString(json).asJsonArray.mapNotNull { item ->
            runCatching {
                val row = item.asJsonObject
                if (row["base"].asString != "USD" || row["quote"].asString != "MXN") return@runCatching null
                row["rate"].asDouble.takeIf(DollarTable::isSane)?.let { LocalDate.parse(row["date"].asString).toEpochDay() to it }
            }.getOrNull()
        }.toMap()

        suspend fun download(address: String): String = withContext(Dispatchers.IO) {
            val connection = URL(address).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.setRequestProperty("Accept", "application/json")
                // El de siempre dice el modelo del teléfono.
                connection.setRequestProperty("User-Agent", "Solance")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Respuesta ${connection.responseCode}")
                connection.inputStream.bufferedReader().use { reader ->
                    val text = StringBuilder()
                    val buffer = CharArray(8_192)
                    while (true) {
                        val read = reader.read(buffer)
                        if (read < 0) break
                        text.appendRange(buffer, 0, read)
                        if (text.length > MAX_CHARS) throw IOException("Respuesta demasiado grande")
                    }
                    text.toString()
                }
            } finally {
                connection.disconnect()
            }
        }
    }
}
