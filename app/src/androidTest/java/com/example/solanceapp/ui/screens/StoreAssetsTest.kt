package com.example.solanceapp.ui.screens

import android.content.ContentValues
import android.provider.MediaStore
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.solanceapp.data.model.*
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.utils.*
import com.example.solanceapp.viewmodel.*
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Real Compose screens with fictional records, exported for the Play listing. */
class StoreAssetsTest {
    @get:Rule val compose = createComposeRule()
    private fun save(bitmap: Bitmap, name: String) {
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "store-assets").apply { mkdirs() }
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SolanceStoreTest")
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        resolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun exportStoreScreens() {
        val card = CreditCard(id=1, cardNickname="Mi tarjeta", cardType=CardType.VISA, bankType=BankType.OTRO, lastFourDigits="1234", creditLimit=25000.0, cutoffDay=15, paymentDueDay=5)
        val transactions = listOf(
            Transaction(id=1,cardId=1,description="Computadora",amount=6304.0,isInstallment=true,installmentMonths=3),
            Transaction(id=2,cardId=1,description="Supermercado",amount=850.0,category="Supermercado"),
            Transaction(id=3,cardId=1,description="Transporte",amount=240.0,category="Transporte")
        )
        val dashboard = DashboardSummary(
            active=listOf(ActiveExpense(transactions[0],3654.0),ActiveExpense(transactions[1],850.0),ActiveExpense(transactions[2],240.0)),recent=transactions,
            months=listOf(ConsumptionBucket("abr 26",2400.0),ConsumptionBucket("may 26",3100.0),ConsumptionBucket("jun 26",1850.0),ConsumptionBucket("jul 26",4200.0),ConsumptionBucket("ago 26",3600.0),ConsumptionBucket("sep 26",7394.0)),
            categories=listOf(ConsumptionBucket("Tecnología",6304.0),ConsumptionBucket("Supermercado",850.0),ConsumptionBucket("Transporte",240.0)),monthTotal=7394.0,previousMonthTotal=3600.0)
        val vm = mockk<CardsViewModel>(relaxed=true)
        every { vm.uiState } returns MutableStateFlow(CardsUiState(cards=listOf(CardWithStats(card,4744.0,20256.0,18.976f)),recentTransactions=transactions.map { tx -> RecentTx(tx,card,TransactionPaymentAllocation(tx.id,tx.amount,0.0,0.0,0.0,tx.amount)) },dashboard=dashboard))
        compose.setContent { SolanceAppTheme(darkTheme=true,dynamicColor=false) { HomeScreen(vm,{},{}) } }
        compose.waitForIdle()
        compose.onNodeWithText("SALDO TOTAL", substring=true).assertIsDisplayed()
        save(compose.onRoot().captureToImage().asAndroidBitmap(),"1.6-inicio.png")
        compose.onNodeWithTag("active-expenses-preview").performScrollTo()
        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY - 250f) }
        compose.waitForIdle()
        save(compose.onRoot().captureToImage().asAndroidBitmap(),"1.6.2-inicio-pendientes.png")
        compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasTestTag("active-expenses-preview"))).performScrollToIndex(0)
        compose.onNodeWithText("SALDO TOTAL", substring=true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Tu consumo").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        save(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot(),"1.6-consumo.png")
    }
}
