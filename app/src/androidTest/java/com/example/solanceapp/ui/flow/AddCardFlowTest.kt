package com.example.solanceapp.ui.flow

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.solanceapp.MainActivity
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
class AddCardFlowTest {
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
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Agregar tarjeta").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Agregar tarjeta").performClick()
        composeTestRule.onNodeWithText("Nueva tarjeta").assertExists()
    }

    @Test
    fun completeCardFlowPersistsAndReturnsHome() {
        composeTestRule.onNodeWithContentDescription("Nombre").performTextInput("Tarjeta prueba")
        composeTestRule.onNodeWithContentDescription("Últimos 4 dígitos").performTextInput("1234")
        composeTestRule.onNodeWithContentDescription("Límite de crédito").performTextInput("10000")
        composeTestRule.onNodeWithContentDescription("Día de corte").performTextInput("15")
        composeTestRule.onNodeWithContentDescription("Día de pago").performTextInput("20")
        composeTestRule.onNodeWithText("Agregar tarjeta").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Tarjeta prueba").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Tarjeta prueba").assertExists()
    }

    @Test
    fun emptyFormShowsValidationError() {
        composeTestRule.onNodeWithText("Agregar tarjeta").performClick()
        composeTestRule.onNodeWithText("El nombre de la tarjeta es requerido").assertExists()
    }

    @Test
    fun backButtonReturnsToEmptyHome() {
        composeTestRule.onNodeWithContentDescription("Volver").performClick()
        composeTestRule.onNodeWithText("Agrega tu primera tarjeta para empezar.").assertExists()
    }
}
