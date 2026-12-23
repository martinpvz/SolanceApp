package com.example.solanceapp.ui.screens

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.solanceapp.data.model.*
import com.example.solanceapp.viewmodel.CardWithStats
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.utils.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import android.content.ContentValues
import android.provider.MediaStore
import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry

class ActiveExpensesNavigationTest {
    @get:Rule val compose = createComposeRule()
    @Test fun opensDedicatedPageFiltersAndReturnsWithoutExpandingHome() {
        val first = CreditCard(1,"Diaria",CardType.VISA,BankType.BBVA,"1234",25000.0,15,5,customGradientId="blue_ocean")
        val second = first.copy(id=2,cardNickname="Viajes",bankType=BankType.NU,lastFourDigits="5678",customGradientId="green_emerald")
        val expenses = listOf(
            ActiveExpense(Transaction(id=1,cardId=1,description="Computadora",amount=6304.0,isInstallment=true,installmentMonths=3),3654.0),
            ActiveExpense(Transaction(id=2,cardId=1,description="Supermercado",amount=850.0),850.0),
            ActiveExpense(Transaction(id=3,cardId=1,description="Compra tercera con un nombre muy largo para comprobar la altura",amount=200.0),200.0),
            ActiveExpense(Transaction(id=4,cardId=2,description="Hotel",amount=1800.0),1200.0)
        )
        var selectedTx = 0L
        compose.setContent {
            SolanceAppTheme(darkTheme=true) {
                val summary = DashboardSummary(active=expenses)
                val list = rememberLazyListState()
                var showAll by remember { mutableStateOf(false) }
                LazyColumn(state=list) {
                    activeExpenses(summary, listOf(first,second).associateBy { it.id }, list, { showAll=true }) { _, tx -> selectedTx=tx }
                }
                if (showAll) ActiveExpensesContent(summary,
                    listOf(CardWithStats(first,4704.0,20296.0,18f),CardWithStats(second,1200.0,23800.0,5f)), { showAll=false }, { _, tx -> selectedTx=tx })
            }
        }
        compose.onNodeWithText("Hotel").assertDoesNotExist()
        compose.onNodeWithTag("active-preview-1").assertHeightIsEqualTo(androidx.compose.ui.unit.Dp(70f))
        compose.onNodeWithTag("active-preview-3").assertHeightIsEqualTo(androidx.compose.ui.unit.Dp(70f))
        compose.onNodeWithText("Ver todos").performClick()
        compose.onNodeWithText("Todos tus gastos activos").assertIsDisplayed()
        compose.onNodeWithText("Todas").assertIsSelected()
        compose.onNodeWithTag("active-expenses-list").performScrollToNode(hasText("Hotel"))
        compose.onNode(hasText("Hotel") and hasAnyAncestor(hasTestTag("active-expenses-list"))).assertIsDisplayed()
        compose.onNodeWithTag("active-expenses-list").performScrollToIndex(0)
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        val resolver = instrumentation.targetContext.contentResolver
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME,"1.6.2-pendientes.png")
            put(MediaStore.Images.Media.MIME_TYPE,"image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/SolanceStoreTest")
        }))
        resolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        compose.onNodeWithText("Viajes · 5678").performClick()
        compose.onNodeWithText("Viajes · 5678").assertIsSelected()
        compose.onNode(hasText("Hotel") and hasAnyAncestor(hasTestTag("active-expenses-list"))).assertIsDisplayed()
        compose.onNode(hasText("Computadora") and hasAnyAncestor(hasTestTag("active-expenses-list"))).assertDoesNotExist()
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.onNodeWithText("Todos tus gastos activos").assertDoesNotExist()
        compose.onNodeWithText("Hotel").assertDoesNotExist()
        compose.onNodeWithText("Ver todos").performClick()
        compose.onNodeWithText("Diaria · 1234").performClick()
        compose.onNodeWithText("Diaria · 1234").assertIsSelected()
        compose.onNode(hasText("Computadora") and hasAnyAncestor(hasTestTag("active-expenses-list"))).performClick()
        compose.runOnIdle { assertEquals(1L,selectedTx) }
        // Abrir una compra ya no cierra la lista: al volver se regresa a ella.
        compose.onNodeWithText("Todos tus gastos activos").assertIsDisplayed()
    }
}
