package com.example.solanceapp.ui.flow

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.solanceapp.MainActivity
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class AddTransactionFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var repository: FinanceRepository
    @Inject lateinit var preferences: UserPreferencesRepository

    @Before
    fun setup() {
        hiltRule.inject()
        runBlocking {
            preferences.setBiometricEnabled(false)
            preferences.setOnboardingSeen(true)
            repository.clearAllData()
            repository.insertCard(
                CreditCard(
                    cardNickname = "Tarjeta pruebas",
                    cardType = CardType.VISA,
                    bankType = BankType.BBVA,
                    lastFourDigits = "1234",
                    creditLimit = 10_000.0,
                    cutoffDay = 15,
                    paymentDueDay = 20,
                )
            )
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Tarjeta pruebas").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription("Agregar").performClick()
        composeTestRule.onNodeWithText("Compra").performClick()
        composeTestRule.onNodeWithText("Nueva compra").assertExists()
        composeTestRule.onNodeWithText("BBVA México · 1234").performClick()
    }

    @Test
    fun completeFlowPersistsPurchase() {
        composeTestRule.onNodeWithContentDescription("¿Dónde compraste?")
            .performTextInput("Café prueba")
        composeTestRule.onNodeWithContentDescription("Tecla 5").performClick()
        composeTestRule.onNodeWithContentDescription("Tecla 0").performClick()
        composeTestRule.onNodeWithContentDescription("Tecla 0").performClick()
        composeTestRule.onNodeWithText("Registrar compra").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Café prueba").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Café prueba").assertExists()
    }

    @Test
    fun missingAmountShowsValidationError() {
        composeTestRule.onNodeWithContentDescription("¿Dónde compraste?")
            .performTextInput("Sin monto")
        composeTestRule.onNodeWithText("Registrar compra").performClick()
        composeTestRule.onNodeWithText("Ingresa un monto válido").assertExists()
    }

    @Test
    fun installmentModeShowsExactMonthlyAmount() {
        composeTestRule.onNodeWithContentDescription("Tecla 3").performClick()
        composeTestRule.onNodeWithContentDescription("Tecla 0").performClick()
        composeTestRule.onNodeWithContentDescription("Tecla 0").performClick()
        composeTestRule.onNodeWithContentDescription("Meses sin intereses").performClick()

        composeTestRule.onNodeWithText("3 meses · \$100.00/mes").assertExists()
    }
}
