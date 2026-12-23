package com.example.solanceapp.ui.screens

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.utils.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeInsightsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun activeExpenseShowsRemainingAndOpensItsCard() {
        var openedCard = 0L
        var openedTransaction = 0L
        val transaction = Transaction(id = 1, cardId = 7, description = "Compra de prueba", amount = 6304.0, isInstallment = true, installmentMonths = 3)
        compose.setContent {
            val list = rememberLazyListState()
            MaterialTheme {
                LazyColumn(state = list) {
                    activeExpenses(DashboardSummary(active = listOf(ActiveExpense(transaction, 3654.0))), emptyMap(), list, {}) { card, tx -> openedCard = card; openedTransaction = tx }
                }
            }
        }
        compose.onNodeWithText("Gastos activos", ignoreCase = true).assertIsDisplayed()
        compose.onAllNodesWithText(FormatUtils.formatCurrency(3654.0)).onLast().assertIsDisplayed()
        compose.onNodeWithText("Compra de prueba").performClick()
        compose.runOnIdle { assertEquals(7L, openedCard) }
        compose.runOnIdle { assertEquals(1L, openedTransaction) }
    }

    @Test fun statisticsExposeNumericAmountsAndNavigateToMovements() {
        var opened = false
        compose.setContent {
            MaterialTheme {
                ConsumptionSheet(DashboardSummary(monthTotal = 100.0, months = listOf(ConsumptionBucket("sep 26", 100.0))), {}, { opened = true })
            }
        }
        compose.onNodeWithText("Panorama financiero").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("sep 26: compras", substring = true).onFirst().assertExists()
        compose.onNodeWithText("Explorar movimientos").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, opened) }
    }
}
