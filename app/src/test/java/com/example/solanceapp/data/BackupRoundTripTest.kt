package com.example.solanceapp.data

import android.app.Application
import android.net.Uri
import androidx.room.Room
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.export.CardData
import com.example.solanceapp.data.export.DataExporter
import com.example.solanceapp.data.export.DataImporter
import com.example.solanceapp.data.export.ExportData
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CategoryBudget
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.FrequentPeople
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.StatementCheck
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.security.BackupCrypto
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** Restaura respaldos de esta versión y de la anterior. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BackupRoundTripTest {
    private val context = RuntimeEnvironment.getApplication()
    private lateinit var db: AppDatabase
    private lateinit var finance: FinanceRepository
    private val preferences = UserPreferencesRepository(context)
    private val card = CreditCard(8, "Oro", CardType.VISA, BankType.BBVA, "4821", 10_000.0, 12, 2)
    private val backup = ExportData(
        exportDate = "2026-12-22T10:00:00", userProfile = null,
        cards = listOf(CardData(card, listOf(Transaction(4, 8, "Netflix", 249.0, date = 1_780_000_000_000)), emptyList())),
        recurring = listOf(RecurringExpense(id = 3, cardId = 8, description = "Netflix", amount = 249.0, nextDate = 21_000, lastTransactionId = 4)),
        budgets = listOf(CategoryBudget("Salud", 900.0)),
    )

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        finance = FinanceRepository(db, db.creditCardDao(), db.transactionDao(), db.paymentDao(), db.userProfileDao(), db.installmentPaymentDao())
    }

    @After fun tearDown() = db.close()

    private fun restore(json: String) = runBlocking {
        val file = File(context.cacheDir, "respaldo.solance").apply { writeBytes(BackupCrypto.encrypt(json.toByteArray(), "clave-segura".toCharArray())) }
        DataImporter(context, finance, preferences).importData(Uri.fromFile(file), "clave-segura".toCharArray())
    }

    @Test fun `subscriptions and budgets come back tied to the restored card`() = runBlocking {
        // Una tarjeta previa hace que la restaurada reciba otro identificador.
        finance.insertCard(card.copy(id = 0)); finance.insertCard(card.copy(id = 0))
        restore(Gson().toJson(backup)).getOrThrow()
        val restored = finance.getAllCards().first().single()
        val expense = db.planningDao().recurringOnce().single()
        assertEquals(restored.id, expense.cardId)
        assertNull(expense.lastTransactionId)
        assertEquals(900.0, db.planningDao().budgetsOnce().single().monthlyLimit, 0.0)
    }

    @Test fun `a backup from version 2_0 without plans still opens`() = runBlocking {
        val old = Gson().toJsonTree(backup).asJsonObject.apply { addProperty("version", "1.2"); remove("recurring"); remove("budgets") }
        restore((old as JsonObject).toString()).getOrThrow()
        assertEquals(1, finance.getAllTransactions().first().size)
        assertTrue(db.planningDao().recurringOnce().isEmpty())
    }

    @Test fun `a damaged plan leaves current data untouched`() = runBlocking {
        finance.insertCard(card.copy(id = 0, cardNickname = "Actual"))
        val broken = backup.copy(recurring = backup.recurring!!.map { it.copy(cardId = 99) })
        assertTrue(restore(Gson().toJson(broken)).isFailure)
        assertEquals("Actual", finance.getAllCards().first().single().cardNickname)
    }

    @Test fun `an incomplete or impossible subscription is rejected before touching anything`() = runBlocking {
        finance.insertCard(card.copy(id = 0, cardNickname = "Actual"))
        val withoutName = Gson().toJsonTree(backup).asJsonObject.apply { getAsJsonArray("recurring").single().asJsonObject.remove("description") }
        assertTrue(restore(withoutName.toString()).isFailure)
        assertTrue(restore(Gson().toJson(backup.copy(recurring = backup.recurring!!.map { it.copy(nextDate = 10) }))).isFailure)
        assertEquals("Actual", finance.getAllCards().first().single().cardNickname)
    }

    @Test fun `a budget already exceeded in the backup is not announced as new`() = runBlocking {
        val spent = Transaction(4, 8, "Farmacia", 950.0, category = "Salud", date = System.currentTimeMillis())
        restore(Gson().toJson(backup.copy(cards = listOf(CardData(card, listOf(spent), emptyList())), recurring = null))).getOrThrow()
        assertEquals(100, db.planningDao().budgetsOnce().single().alertedLevel)
    }

    @Test fun `an incomplete purchase or budget is explained and changes nothing`() = runBlocking {
        finance.insertCard(card.copy(id = 0, cardNickname = "Actual"))
        val spent = Transaction(4, 8, "Farmacia", 950.0, category = "Salud", date = System.currentTimeMillis())
        val full = backup.copy(cards = listOf(CardData(card, listOf(spent), emptyList())), recurring = null)
        val noCategory = Gson().toJsonTree(full).asJsonObject.apply {
            getAsJsonArray("cards").single().asJsonObject.getAsJsonArray("transactions").single().asJsonObject.remove("category")
        }
        assertEquals("Compra incompleta", restore(noCategory.toString()).exceptionOrNull()?.message)
        val noBudget = Gson().toJsonTree(full).asJsonObject.apply { getAsJsonArray("budgets").first().asJsonObject.remove("category") }
        assertEquals("Presupuesto incompleto", restore(noBudget.toString()).exceptionOrNull()?.message)
        assertEquals("Actual", finance.getAllCards().first().single().cardNickname)
    }

    @Test fun `the new data travels too and older backups still open`() = runBlocking {
        val day = System.currentTimeMillis()
        val spent = Transaction(4, 8, "Hotel", 950.0, category = "Viajes", date = day, tags = "viaje", originalAmount = 50.0, originalCurrency = "USD", split = "|1;Papá|1|10000@5",
            reminder = "2099-01-05T10:00|W|PEOPLE|")
        val refund = Payment(6, 8, transactionId = 4, amount = 100.0, date = day, kind = PaymentKind.REFUND)
        val full = backup.copy(cards = listOf(CardData(card.copy(rewards = "MILES|MileagePlus|0|1|250|1|*=2;Viajes=3", additionals = "Papá|4830", annualFee = 700.0, annualFeeMonth = 5), listOf(spent), listOf(refund))), recurring = null,
            merchantRules = listOf(MerchantRule("upr", "Uber", "Transporte")), statementChecks = listOf(StatementCheck(8, 20_000, 850.0, "t4 p6 t99")))
        restore(Gson().toJson(full)).getOrThrow()
        val saved = finance.getAllTransactions().first().single()
        val back = finance.getAllPayments().first().single()
        assertEquals(listOf("viaje", "USD", "|1;Papá|1|10000@5", "2099-01-05T10:00|W|PEOPLE|"), listOf(saved.tags, saved.originalCurrency, saved.split, saved.reminder))
        assertEquals("Papá|4830", finance.getAllCards().first().single().additionals)
        assertEquals(PaymentKind.REFUND, back.kind)
        val snapshot = finance.createBackupSnapshot()
        assertEquals("MILES|MileagePlus|0|1|250|1|*=2;Viajes=3", snapshot.cards.single().card.rewards)
        assertEquals("Uber", snapshot.merchantRules.single().name)
        assertEquals("t${saved.id} p${back.id}", snapshot.statementChecks.single().checked)

        val old = Gson().toJsonTree(full.copy(version = "1.3", merchantRules = null, statementChecks = null)).asJsonObject.apply {
            getAsJsonArray("cards").single().asJsonObject.apply {
                getAsJsonObject("card").apply { remove("rewards"); addProperty("cashback", "*=2"); remove("additionals") }
                getAsJsonArray("transactions").single().asJsonObject.apply { remove("tags"); remove("split"); remove("reminder"); addProperty("reimbursable", true); addProperty("reimbursedAt", 9) }
                getAsJsonArray("payments").single().asJsonObject.remove("kind")
            }
        }
        restore(old.toString()).getOrThrow()
        assertEquals(PaymentKind.PAYMENT, finance.getAllPayments().first().single().kind)
        val converted = finance.getAllTransactions().first().single()
        assertEquals("Lo que ya te habían pagado sigue saldado", "Alguien|1|95000@9" to false, converted.split to converted.reimbursable)
        assertEquals("El cashback de antes sigue", "*=2" to "", finance.getAllCards().first().single().let { it.cashback to it.rewards })
        assertEquals("", converted.reminder)
    }

    @Test fun `the people you added come back on another phone`() = runBlocking {
        val mine = FrequentPeople().with("Tía Lupita").with("Luis").without("Pareja")
        finance.insertCard(card.copy(id = 0))
        preferences.updateFrequentPeople { mine }
        val file = File(context.cacheDir, "personas.solance").apply { writeBytes(DataExporter(context, finance, preferences).encryptedBackup("clave-segura".toCharArray())) }
        suspend fun open() = DataImporter(context, finance, preferences).importData(Uri.fromFile(file), "clave-segura".toCharArray()).getOrThrow()

        preferences.updateFrequentPeople { FrequentPeople(listOf("Otra")) }
        open()
        assertEquals(mine, preferences.frequentPeopleFlow.first())

        // Un respaldo de antes no trae la lista: se queda la que hay.
        restore(Gson().toJson(backup)).getOrThrow()
        assertEquals(mine, preferences.frequentPeopleFlow.first())

        // Un archivo dañado no mete nombres vacíos ni repetidos, y si no se pudo abrir no cambia nada.
        fun withPeople(people: String) = Gson().toJsonTree(backup).asJsonObject.apply { add("people", com.google.gson.JsonParser.parseString(people)) }
        assertTrue(restore(withPeople("""{"saved":["Eva"]}""").apply { addProperty("version", "9") }.toString()).isFailure)
        assertEquals(mine, preferences.frequentPeopleFlow.first())
        restore(withPeople("""{"saved":["Ana|1;",null,"","ana 1","yo"],"hidden":null}""").toString()).getOrThrow()
        assertEquals(FrequentPeople(listOf("Ana 1")), preferences.frequentPeopleFlow.first())
        val gone = (1..300).joinToString(",") { "\"X$it\"" }
        restore(withPeople("""{"saved":["Papá"],"hidden":["papa","Mamá",$gone]}""").toString()).getOrThrow()
        val cleaned = preferences.frequentPeopleFlow.first()
        assertEquals(listOf("Papá"), cleaned.saved)
        assertTrue("Quien está en la lista no está quitado", "papa" !in cleaned.hidden && "mama" in cleaned.hidden && cleaned.hidden.size == 100)
        preferences.updateFrequentPeople { FrequentPeople() }
    }

    @Test fun `a refund larger than its purchase or a foreign amount without currency is refused`() = runBlocking {
        val day = System.currentTimeMillis()
        val spent = Transaction(4, 8, "Hotel", 100.0, category = "Viajes", date = day)
        val refunds = listOf(60.0, 50.0).mapIndexed { i, value -> Payment(i + 1L, 8, transactionId = 4, amount = value, date = day, kind = PaymentKind.REFUND) }
        fun file(purchase: Transaction, payments: List<Payment>) = Gson().toJson(backup.copy(cards = listOf(CardData(card, listOf(purchase), payments)), recurring = null))
        assertEquals("Una devolución supera el importe de su compra", restore(file(spent, refunds)).exceptionOrNull()?.message)
        assertEquals("Importe en otra divisa inválido", restore(file(spent.copy(originalAmount = 5.0), emptyList())).exceptionOrNull()?.message)
        restore(file(spent, refunds.take(1))).getOrThrow()
        Unit
    }
}
