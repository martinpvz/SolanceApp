package com.example.solanceapp.notification

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.SavedPurchase
import com.example.solanceapp.utils.BudgetStatus
import io.mockk.mockk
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

    /** Dibuja la vista abierta: un RemoteViews con algo no permitido falla aquí y no en el teléfono. */
    private fun render(notification: Notification, name: String) {
        val view = notification.bigContentView.apply(context, FrameLayout(context))
        view.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        assertTrue("La vista abierta cabe en los 256 dp que da Android", view.measuredHeight <= 512)
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        Canvas(image).apply { drawColor(android.graphics.Color.WHITE) }.also(view::draw)
        val dir = File(System.getenv("RENDER_DIR") ?: "build/renders").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
        render(incomplete.last(), "notification_duplicate")
    }

    @Test fun `saved and budget notices offer the next step`() {
        val saved = notifier.buildSaved(7, SavedPurchase(Transaction(3, 1, "Starbucks", 89.0), card), 100.0)
        assertEquals(listOf("Deshacer"), saved.labels())
        assertTrue(notifier.buildBudget(BudgetStatus("Salud", 100.0, 120.0)).title().contains("Salud"))
    }
}
