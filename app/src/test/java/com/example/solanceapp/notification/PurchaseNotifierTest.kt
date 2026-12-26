package com.example.solanceapp.notification

import com.example.solanceapp.R
import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.WaiverPeriod
import com.example.solanceapp.data.repository.SavedPurchase
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.PriceRise
import com.example.solanceapp.utils.WaiverProgress
import io.mockk.mockk
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class PurchaseNotifierTest {
    private val context = RuntimeEnvironment.getApplication()
    private val notifier = PurchaseNotifier(context, mockk(relaxed = true))
    private val card = CreditCard(id = 1, cardNickname = "Oro diario", cardType = CardType.VISA, bankType = BankType.BBVA, lastFourDigits = "4821",
        creditLimit = 45_000.0, cutoffDay = 12, paymentDueDay = 2, customGradientId = "blue_electric")
    private val purchase = DetectedPurchase(7, 89.0, merchant = "Starbucks", category = "Comida y Bebidas", cardLastDigits = "4821", cardId = 1,
        bankName = "BBVA", postedAt = System.currentTimeMillis())

    private fun Notification.labels() = actions.map { it.title.toString() }
    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    /** Dibuja la vista abierta o la cerrada: un RemoteViews con algo no permitido falla aquí y no en el teléfono. */
    private fun render(notification: Notification, name: String, open: Boolean = true): View {
        val parcel = android.os.Parcel.obtain()
        (if (open) notification.bigContentView else notification.contentView).writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        val view = android.widget.RemoteViews(parcel).apply(context, FrameLayout(context))
        parcel.recycle()
        view.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        // Android 12 deja 48 dp a la vista cerrada.
        assertTrue("No cabe: ${view.measuredHeight / 2} dp", view.measuredHeight <= if (open) 420 else 96)
        val night = context.resources.configuration.isNightModeActive
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        Canvas(image).apply { drawColor(if (night) 0xFF1D1D22.toInt() else android.graphics.Color.WHITE) }.also(view::draw)
        val dir = File(System.getenv("RENDER_DIR") ?: "build/renders").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return view
    }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xhdpi") fun `closed notices are one row with the amount and the card`() {
        val saved = SavedPurchase(Transaction(3, 1, "Starbucks", 89.0), card)
        val rise = PriceRise(RecurringExpense(4, 1, "Spotify", 129.0, "Suscripciones", RecurringFrequency.MONTHLY, 0), 149.0, purchase)
        val row = render(notifier.buildDetected(purchase, card, 42_000.0, null), "notice_purchase", open = false)
        assertEquals("Starbucks, $89.00, Visa, Oro diario", row.findViewById<View>(R.id.notice_row).contentDescription.toString())
        render(notifier.buildSaved(7, saved, 100.0), "notice_saved", open = false)
        val over = render(notifier.buildSaved(7, saved, -5.0), "notice_over", open = false)
        assertTrue("Rebasaste tu límite" in over.findViewById<View>(R.id.notice_row).contentDescription)
        render(notifier.buildRecurring(saved, false), "notice_recurring", open = false)
        render(notifier.buildPriceRise(purchase.copy(merchant = "Spotify"), card, rise), "notice_rise", open = false)
        val hidden = listOf(notifier.buildSaved(7, saved, null, true), notifier.buildRecurring(saved, true), notifier.buildPriceRise(purchase, card, rise, hideAmounts = true))
            .map { render(it, "notice_hidden", open = false).findViewById<View>(R.id.notice_row).contentDescription.toString() }
        hidden.forEach { assertFalse(it, it.contains('$')) }
    }

    @Test @Config(fontScale = 1.6f, qualifiers = "w320dp-h640dp-xhdpi") fun `nothing overlaps with large text on a small phone`() {
        val long = purchase.copy(merchant = "Restaurante El Cardenal de Palmas", amount = 123_456.78)
        val view = render(notifier.buildDetected(long, card, 42_000.0, null), "notice_large")
        val detail = view.findViewById<View>(R.id.slab_detail)
        assertTrue((detail.parent as View).bottom <= view.findViewById<View>(R.id.slab_amount).top)
    }

    @Test fun `a complete purchase can be saved from the notice`() {
        val notification = notifier.buildDetected(purchase, card, 42_000.0, null)
        assertEquals("$89.00 en Starbucks", notification.title())
        assertEquals(listOf("Guardar", "Revisar", "Descartar"), notification.labels())
        assertEquals("El monto no se ve con el teléfono bloqueado", "Compra por revisar", notification.publicVersion.title())
        render(notification, "notification_purchase")
    }

    @Test fun `anything left to decide removes the one tap save`() {
        val incomplete = listOf(
            notifier.buildDetected(purchase.copy(cardId = null), null, null, null),
            notifier.buildDetected(purchase.copy(currencyCode = "USD"), card, null, null),
            notifier.buildDetected(purchase, card, null, Transaction(1, 1, "Café", 89.0)),
        )
        incomplete.forEach { assertFalse("Guardar" in it.labels()) }
        render(incomplete[0], "notification_no_card")
        render(incomplete[1], "notification_usd")
        render(incomplete.last(), "notification_duplicate")
    }

    @Test fun `a reminder says who to remind and offers the message`() {
        val fired = com.example.solanceapp.data.model.Reminder(java.time.LocalDateTime.of(2026, 12, 28, 10, 0))
        val market = Transaction(3, 1, "Súper", 2_000.0, "Supermercado", java.time.LocalDate.of(2026, 12, 21).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
        val debt = com.example.solanceapp.utils.ReminderDebt("Papá", 500.0, 1_000.0)
        fun notice(remaining: Double, vararg debts: com.example.solanceapp.utils.ReminderDebt) = com.example.solanceapp.utils.ReminderNotice(market, card, debts.toList(), remaining)

        val person = notifier.buildReminder(notice(1_500.0, debt), fired, false)
        assertEquals("Recuérdale a Papá", person.title())
        assertEquals(listOf("Enviarle mensaje", "Ya pagó", "Mañana"), person.labels())
        assertEquals("Recordatorio de una compra", person.publicVersion.title())
        val view = render(person, "reminder_person")
        assertEquals("Recuérdale a Papá, $500.00, Súper · 21 de diciembre", view.findViewById<View>(R.id.slab).contentDescription.toString())
        render(person, "reminder_person_closed", open = false)
        val chooser = org.robolectric.Shadows.shadowOf(person.actions[0].actionIntent).savedIntent
        @Suppress("DEPRECATION") val message = chooser.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!.getStringExtra(android.content.Intent.EXTRA_TEXT)
        assertEquals("Hola, te recuerdo lo de Súper del 21 de diciembre. Te faltan $500.00 de los $1,000.00 que te tocan.", message)
        val pay = org.robolectric.Shadows.shadowOf(person.actions[1].actionIntent).savedIntent
        assertEquals("add_payment_transaction/1/3?refund=false&person=Pap%C3%A1", com.example.solanceapp.navigation.AppLink.routeOf(pay))

        val several = notifier.buildReminder(notice(2_000.0, debt.copy(name = "Ana"), debt.copy(name = "Luis")), fired, false)
        assertEquals("Recuérdales a Ana y Luis", several.title())
        assertEquals(listOf("Enviarles mensaje", "Ya pagaron", "Mañana"), several.labels())
        render(several, "reminder_several")

        val own = notifier.buildReminder(notice(2_000.0), fired, false)
        assertEquals("Súper" to listOf("Pagar", "Mañana", "Listo"), own.title() to own.labels())
        render(own, "reminder_own")
        assertEquals("Ya pagada no se ofrece pagar", listOf("Mañana", "Listo"), notifier.buildReminder(notice(0.0), fired, false).labels())

        val hidden = notifier.buildReminder(notice(1_500.0, debt), fired, true)
        assertFalse(hidden.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains('$'))
        assertEquals("Pasa antes por la app", "transaction_detail/1/3?send=true",
            com.example.solanceapp.navigation.AppLink.routeOf(org.robolectric.Shadows.shadowOf(hidden.actions[0].actionIntent).savedIntent))
    }

    @Test fun `saved and budget notices offer the next step`() {
        val saved = notifier.buildSaved(7, SavedPurchase(Transaction(3, 1, "Starbucks", 89.0), card), 100.0)
        assertEquals(listOf("Deshacer"), saved.labels())
        assertTrue(notifier.buildBudget(BudgetStatus("Salud", 100.0, 120.0)).title().contains("Salud"))
    }

    @Test fun `a dearer subscription offers to save and update in one tap`() {
        val rise = PriceRise(RecurringExpense(4, 1, "Spotify", 129.0, "Suscripciones", RecurringFrequency.MONTHLY, 0), 149.0, purchase)
        val notice = notifier.buildPriceRise(purchase.copy(merchant = "Spotify", amount = 149.0), card, rise)
        assertEquals("Spotify subió 16%", notice.title())
        assertEquals(listOf("Guardar y actualizar", "Revisar", "Descartar"), notice.labels())
        assertEquals("Subió una suscripción", notice.publicVersion.title())
        assertFalse("Guardar y actualizar" in notifier.buildPriceRise(purchase.copy(cardId = null), null, rise).labels())
    }

    @Test fun `the fee notice hides the amount when asked`() {
        val progress = WaiverProgress(1_000.0, 5_000.0, 199.0, LocalDate.of(2026, 5, 12), WaiverPeriod.MONTHLY)
        fun text(hide: Boolean) = notifier.buildFee(card, progress, hide).extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertTrue(text(false).contains("4,000.00"))
        assertFalse(text(true).contains("4,000"))
    }

    @Test fun `hidden amounts stay out of every notice that only informs`() {
        val rise = PriceRise(RecurringExpense(4, 1, "Spotify", 129.0, "Suscripciones", RecurringFrequency.MONTHLY, 0), 149.0, purchase)
        val saved = SavedPurchase(Transaction(3, 1, "Starbucks", 89.0), card)
        fun all(hide: Boolean) = listOf(
            notifier.buildPriceRise(purchase, card, rise, hideAmounts = hide), notifier.buildSaved(7, saved, 100.0.takeUnless { hide }, hide),
            notifier.buildRecurring(saved, hide), notifier.buildBudget(BudgetStatus("Salud", 100.0, 80.0), hide),
        ).map { it.title() + " " + it.extras.getCharSequence(Notification.EXTRA_TEXT) }
        all(false).forEach { assertTrue(it, it.contains('$')) }
        all(true).forEach { assertFalse(it, it.contains('$')) }
        assertTrue(all(false)[1].endsWith("$89.00 en Starbucks. Te quedan $100.00."))
    }
}
