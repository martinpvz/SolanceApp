package com.example.solanceapp.data.rates

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TreeMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Pesos por dólar de cada día, por número de día. */
class DollarTable(days: Map<Long, Double> = emptyMap()) {
    private val days = TreeMap(days)
    val isEmpty: Boolean get() = days.isEmpty()
    val first: LocalDate? get() = days.firstEntry()?.let { LocalDate.ofEpochDay(it.key) }
    val last: LocalDate? get() = days.lastEntry()?.let { LocalDate.ofEpochDay(it.key) }
    val latest: Double? get() = days.lastEntry()?.value

    /** El de ese día, o el último publicado antes: en fin de semana no hay. */
    fun on(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Double? {
        val day = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()
        return (days.floorEntry(day) ?: days.firstEntry())?.value
    }

    operator fun plus(other: Map<Long, Double>) = DollarTable(days + other)

    override fun equals(other: Any?) = other is DollarTable && other.days == days
    override fun hashCode() = days.hashCode()

    fun format(): String = days.entries.joinToString("\n") { "${it.key}=${it.value}" }

    companion object {
        fun parse(stored: String) = DollarTable(stored.lineSequence().mapNotNull { line ->
            val day = line.substringBefore('=').toLongOrNull() ?: return@mapNotNull null
            line.substringAfter('=', "").toDoubleOrNull()?.takeIf(::isSane)?.let { day to it }
        }.toMap())

        /** Un dato absurdo no debe convertir una compra en un millón de millas. */
        fun isSane(rate: Double) = rate.isFinite() && rate in 5.0..100.0
    }
}

/** Lo último que se sabe del dólar, para quien haga cuentas. Lo llena [DollarUpdater]. */
@Singleton
class DollarRates @Inject constructor() {
    private val _table = MutableStateFlow(DollarTable())
    val table: StateFlow<DollarTable> = _table.asStateFlow()

    fun set(table: DollarTable) { _table.value = table }
}
