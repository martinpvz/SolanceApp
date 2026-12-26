package com.example.solanceapp.notification

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.room.Room
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.model.Reminder.Until
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.localNow
import io.mockk.coEvery
import io.mockk.mockk
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Los recordatorios contra la base, la alarma y los avisos del sistema. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReminderSchedulerTest {
    private val context = RuntimeEnvironment.getApplication()
    private lateinit var db: AppDatabase
    private lateinit var finance: FinanceRepository
    private lateinit var scheduler: ReminderScheduler
    private val preferences = mockk<UserPreferencesRepository> { coEvery { hidesAmounts() } returns false }
    private var card = 0L
    private val now = System.currentTimeMillis()
    private val today: LocalDateTime = localNow(now).truncatedTo(ChronoUnit.MINUTES)

    @Before fun setUp() = runBlocking {
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        finance = FinanceRepository(db, db.creditCardDao(), db.transactionDao(), db.paymentDao(), db.userProfileDao(), db.installmentPaymentDao())
        scheduler = ReminderScheduler(context, finance, PurchaseNotifier(context, NotificationHelper(context)), preferences)
        card = finance.insertCard(CreditCard(cardNickname = "Oro", cardType = CardType.VISA, bankType = BankType.BBVA, lastFourDigits = "4821",
            creditLimit = 50_000.0, cutoffDay = 12, paymentDueDay = 2))
    }

    @After fun tearDown() = db.close()

    private suspend fun buy(reminder: Reminder?, split: String = "", name: String = "Súper") = finance.insertTransaction(Transaction(cardId = card, description = name,
        amount = 2_000.0, date = now - 3 * 86_400_000L, split = split)).also { finance.setReminder(it, reminder) }
    private suspend fun reminder(id: Long) = Reminder.parse(finance.getTransactionById(id).first()!!.reminder)
    private fun shown() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.map { it.extras.getCharSequence(Notification.EXTRA_TITLE).toString() }
    private fun alarm() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.singleOrNull()?.triggerAtMs
    private fun LocalDateTime.millis() = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun `what is due rings once and the alarm moves to the next one`() = runBlocking {
        val due = buy(Reminder(today.minusMinutes(5)), name = "Seguro")
        val later = buy(Reminder(today.plusDays(2)))
        scheduler.deliver(now)
        assertEquals(listOf("Seguro"), shown())
        assertNull(reminder(due))
        assertEquals(Reminder(today.plusDays(2)), reminder(later))
        assertEquals(today.plusDays(2).millis(), alarm())
        scheduler.deliver(now)
        assertEquals("No se repite", 1, shown().size)
    }

    @Test fun `a weekly one for him comes back until he pays`() = runBlocking {
        val id = buy(Reminder(today, weekly = true, until = Until.PEOPLE), "|1;Papá|1")
        scheduler.deliver(now)
        assertEquals(listOf("Recuérdale a Papá"), shown())
        assertEquals(today.plusWeeks(1), reminder(id)!!.at)
        finance.savePaymentAtomic(Payment(cardId = card, transactionId = id, amount = 1_000.0, date = now, person = "Papá"))
        context.getSystemService(NotificationManager::class.java).cancelAll()
        scheduler.deliver(today.plusWeeks(1).plusMinutes(1).millis())
        assertEquals(emptyList<String>(), shown())
        assertNull("Ya no queda programado", reminder(id))
        assertNull(alarm())
    }

    @Test fun `tomorrow and done from the notice`() = runBlocking {
        val once = Reminder(today.minusMinutes(1))
        val id = buy(once)
        scheduler.deliver(now)
        scheduler.snooze(id, once, null, now)
        assertEquals(once.at.plusDays(1), reminder(id)!!.at)
        scheduler.snooze(id, once, null, now + 86_400_000L)
        scheduler.finish(id, null)
        assertEquals("«Listo» en el aviso viejo no quita el nuevo", once.at.plusDays(1), reminder(id)!!.at)
        val weekly = Reminder(today.plusDays(7), weekly = true)
        finance.setReminder(id, weekly)
        scheduler.finish(id, weekly.copy(at = today))
        assertEquals("Se cambió en la app después de ese aviso", weekly, reminder(id))
        scheduler.finish(id, weekly)
        assertNull(reminder(id))
        // La compra se borró mientras el aviso seguía a la vista.
        finance.deleteTransaction(finance.getTransactionById(id).first()!!)
        scheduler.snooze(id, once, null, now)
    }

    @Test fun `the notice on screen follows what he owes, not what you pay`() = runBlocking {
        val clearing = launch(Dispatchers.IO) { scheduler.clearOutdated() }
        suspend fun until(condition: () -> Boolean) = withTimeout(10_000) { while (!condition()) delay(20) }
        fun text() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.single().extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        val id = buy(Reminder(today, weekly = true, until = Until.PEOPLE), "|1;Papá|1")
        scheduler.deliver(now)
        assertTrue(text(), "$1,000.00" in text())
        // Pagas toda la tarjeta: Papá te sigue debiendo lo mismo.
        finance.savePaymentAtomic(Payment(cardId = card, transactionId = null, amount = 2_000.0, date = now))
        delay(600)
        assertTrue(text(), "$1,000.00" in text())
        finance.receiveFrom("Papá", card, id, 400.0, now)
        until { "$600.00" in text() }
        finance.receiveFrom("Papá", card, id, 600.0, now)
        until { shown().isEmpty() }
        // Quitarlo en la app también retira el aviso que seguía a la vista.
        val other = buy(Reminder(today, weekly = true), name = "Seguro")
        scheduler.deliver(now)
        until { shown() == listOf("Seguro") }
        finance.setReminder(other, null)
        until { shown().isEmpty() }
        clearing.cancel()
    }

    @Test fun `the buttons do nothing while the phone is locked`() = runBlocking {
        val notice = PurchaseNotifier(context, NotificationHelper(context)).buildReminder(com.example.solanceapp.utils.ReminderNotice(
            Transaction(1, card, "Súper", 10.0), finance.getCardById(card).first()!!, emptyList(), 10.0), Reminder(today), false)
        assertEquals(listOf("Mañana", "Listo"), notice.actions.filter { it.isAuthenticationRequired }.map { it.title.toString() })
    }

    @Test fun `editing the purchase keeps the reminder that changed meanwhile`() = runBlocking {
        val id = buy(Reminder(today.plusDays(1)))
        val opened = finance.getTransactionById(id).first()!!
        finance.setReminder(id, Reminder(today.plusDays(9)))
        finance.updateTransaction(opened.copy(description = "Otro nombre"))
        assertEquals("Otro nombre" to Reminder(today.plusDays(9)), finance.getTransactionById(id).first()!!.description to reminder(id))
    }

    @Test fun `the alarm follows new and deleted purchases, and a paid one takes its notice away`() = runBlocking {
        val watching = launch(Dispatchers.IO) { scheduler.watch() }
        val clearing = launch(Dispatchers.IO) { scheduler.clearOutdated() }
        suspend fun until(what: String, condition: () -> Boolean) = withTimeout(10_000) { while (!condition()) delay(20) }.also { assertTrue(what, condition()) }
        val soon = buy(Reminder(today.plusDays(1)))
        val late = buy(Reminder(today.plusDays(3)))
        until("la más próxima") { alarm() == today.plusDays(1).millis() }
        finance.deleteTransaction(finance.getTransactionById(soon).first()!!)
        until("la que queda") { alarm() == today.plusDays(3).millis() }
        finance.setReminder(late, null)
        until("ninguna") { alarm() == null }

        finance.setReminder(late, Reminder(today))
        scheduler.deliver(now)
        assertEquals(1, shown().size)
        finance.savePaymentAtomic(Payment(cardId = card, transactionId = late, amount = 2_000.0, date = now))
        until("se retira") { shown().isEmpty() }
        watching.cancel(); clearing.cancel()
    }
}
