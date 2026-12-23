package com.example.solanceapp.ui.screens

import androidx.compose.ui.test.onFirst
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
class HomeScreenTest {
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
            composeTestRule.onAllNodesWithText("Agrega tu primera tarjeta para empezar.")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun emptyHomeShowsSafeFirstRunActions() {
        composeTestRule.onNodeWithContentDescription("Todo empieza aquí").assertExists()
        composeTestRule.onNodeWithText("Agregar tarjeta").assertExists()
        composeTestRule.onNodeWithText("Importar datos desde respaldo").assertExists()
    }

    @Test
    fun addCardActionNavigatesToCurrentRedesign() {
        composeTestRule.onNodeWithText("Agregar tarjeta").performClick()
        composeTestRule.onNodeWithText("Nueva tarjeta").assertExists()
        composeTestRule.onNodeWithContentDescription("Volver").assertExists()
    }

    @Test
    fun importActionNavigatesToSettings() {
        composeTestRule.onNodeWithText("Importar datos desde respaldo").performClick()
        composeTestRule.onAllNodesWithText("Ajustes").onFirst().assertExists()
    }
}
