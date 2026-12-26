package com.example.solanceapp.ui.screens

import android.content.ContentValues
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.example.solanceapp.data.model.*
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.utils.*
import com.example.solanceapp.viewmodel.*
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinancialDashboardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val zone = ZoneId.of("America/Mexico_City")
    private fun date(s: String) = LocalDate.parse(s).atStartOfDay(zone).toInstant().toEpochMilli()
    private val card = CreditCard(1,"Diaria",CardType.VISA,BankType.BBVA,"1234",25000.0,15,5,customGradientId="blue_ocean")
    private fun capture(name: String) {
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        android.os.SystemClock.sleep(300)
        val ins = InstrumentationRegistry.getInstrumentation()
        ins.waitForIdleSync()
        val resolver = ins.targetContext.contentResolver
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME,name)
            put(MediaStore.Images.Media.MIME_TYPE,"image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/SolanceStoreTest")
        }))
        resolver.openOutputStream(uri)!!.use { ins.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    private fun enableEdgeToEdge() { compose.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window,false) } }
    private fun assertBelowSystemBars(matcher: SemanticsMatcher, dialog: Boolean = false) {
        val top = WindowInsetsCompat.toWindowInsetsCompat(compose.activity.window.decorView.rootWindowInsets)
            .getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()).top
        val location = IntArray(2)
        compose.runOnUiThread {
            val root = if (dialog) android.view.inspector.WindowInspector.getGlobalWindowViews().last() else compose.activity.window.decorView
            root.getLocationOnScreen(location)
        }
        val actual = compose.onNode(matcher).fetchSemanticsNode().boundsInWindow.top + location[1]
        assertTrue("El encabezado ($actual) debe estar debajo del área reservada ($top)", actual >= top)
    }
    @Test fun dashboardInsetsFiltersValuesAndNavigation() {
        enableEdgeToEdge()
        val txs = listOf(
            Transaction(id=1,cardId=1,description="Computadora",category="Tecnología",amount=6304.0,isInstallment=true,installmentMonths=3,date=date("2026-09-01")),
            Transaction(id=2,cardId=1,description="Supermercado",category="Supermercado",amount=850.0,date=date("2026-09-03")),
            Transaction(id=3,cardId=1,description="Transporte",category="Transporte",amount=240.0,date=date("2026-09-07"))) +
            (1..11).map { index -> Transaction(id=10L+index,cardId=1,description="Compra anterior",amount=(index*317).toDouble(),date=LocalDate.of(2026,9,2).minusMonths(index.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()) }
        val payments = listOf(Payment(id=1,cardId=1,transactionId=1,amount=2650.0,date=date("2026-09-04")))
        val summary = DashboardCalculator.calculate(txs,payments,date("2026-09-07"),zone,listOf(card))
        var closed = false
        compose.setContent { SolanceAppTheme(darkTheme=true) { ConsumptionSheet(summary,{closed=true},{}) } }
        compose.onNodeWithText("Panorama financiero").assertIsDisplayed()
        capture("1.7-panorama-resumen.png")
        assertBelowSystemBars(hasText("Panorama financiero"), dialog=true)
        compose.onNodeWithText("Compras frente a pagos").performScrollTo()
        compose.onNodeWithText("12 meses").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithContentDescription("oct 25: compras $3,487.00, pagos $0.00").assertExists()
        compose.onNodeWithText("3 meses").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithContentDescription("oct 25: compras $3,487.00, pagos $0.00").assertDoesNotExist()
        // El mes también es una columna de la portada: aquí se busca el de la gráfica.
        compose.onAllNodesWithContentDescription("compras $7,394.00, pagos $2,650.00",substring=true).onLast().performScrollTo()
        capture("1.7-panorama-tendencias.png")
        compose.onNodeWithText("En qué se fue").performScrollTo()
        compose.onNodeWithContentDescription("Distribución del consumo por categoría").performScrollTo()
        capture("1.7-panorama-categorias.png")
        compose.onNodeWithText("Cómo se calculan las métricas").performScrollTo().performClick()
        compose.onNodeWithText("Datos locales de tus tarjetas.",substring=true).assertExists()
        compose.onNodeWithContentDescription("Cerrar panorama").performClick()
        compose.runOnIdle { assertTrue(closed) }
    }
    @Test fun transactionHeaderRespectsStatusBarAndCutout() {
        enableEdgeToEdge()
        val vm = mockk<TransactionDetailViewModel>(relaxed=true)
        every { vm.uiState } returns MutableStateFlow(TransactionDetailUiState(card=card,
            transaction=Transaction(id=1,cardId=1,description="Restaurante Puebla",amount=908.0,category="Comida y Bebidas"),
            totalPaid=908.0,isLoading=false))
        compose.setContent { SolanceAppTheme(darkTheme=true) { TransactionDetailScreen(vm,{},{_,_->},{_,_,_->},{_,_->}) } }
        compose.onNodeWithText("Compra").assertIsDisplayed()
        assertBelowSystemBars(hasContentDescription("Volver"))
        capture("1.7-transaccion-margenes.png")
    }
}
