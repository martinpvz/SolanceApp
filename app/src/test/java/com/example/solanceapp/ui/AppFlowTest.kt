package com.example.solanceapp.ui

import org.junit.Assert.assertTrue
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import com.example.solanceapp.MainActivity
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.di.DataModule
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject
import javax.inject.Singleton

/** Recorre la app real (actividad, navegación y Room en memoria) como lo haría una persona. */
@HiltAndroidTest
@UninstallModules(DataModule::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AppFlowTest {
    @Module
    @InstallIn(SingletonComponent::class)
    object InMemoryData {
        @Provides @Singleton
        fun database(@ApplicationContext context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

        @Provides @Singleton
        fun repository(db: AppDatabase) = FinanceRepository(
            db, db.creditCardDao(), db.transactionDao(), db.paymentDao(), db.userProfileDao(), db.installmentPaymentDao(),
        )

        @Provides fun cards(db: AppDatabase) = db.creditCardDao()
        @Provides fun transactions(db: AppDatabase) = db.transactionDao()
        @Provides fun payments(db: AppDatabase) = db.paymentDao()
        @Provides fun profile(db: AppDatabase) = db.userProfileDao()
        @Provides fun installments(db: AppDatabase) = db.installmentPaymentDao()

        @Provides @Singleton
        fun preferences(@ApplicationContext context: Context) = UserPreferencesRepository(context)
    }

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var repository: FinanceRepository
    @Inject lateinit var planning: PlanningRepository
    @Inject lateinit var preferences: UserPreferencesRepository

    @Before fun setup() {
        hilt.inject()
        runBlocking {
            preferences.setBiometricEnabled(false)
            preferences.setOnboardingSeen(true)
        }
        waitFor("Agrega tu primera tarjeta para empezar.")
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitGone(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }

    private fun addCard() {
        compose.onNodeWithText("Agregar tarjeta").performClick()
        waitFor("Nueva tarjeta")
        mapOf("Nombre" to "Tarjeta prueba", "Últimos 4 dígitos" to "1234", "Límite de crédito" to "10000",
            "Día de corte" to "15", "Día de pago" to "5").forEach { (field, value) ->
            compose.onNodeWithContentDescription(field).performScrollTo().performTextInput(value)
        }
        compose.onNodeWithText("Agregar tarjeta").performClick()
        waitGone("Nueva tarjeta")
        waitFor("Tarjeta prueba")
    }

    @Test fun purchaseAndPaymentTravelThroughEveryTab() {
        addCard()
        compose.onNodeWithText("Compra").performClick()
        waitFor("Nueva compra")
        waitFor("BBVA México · 1234")
        compose.onNodeWithText("BBVA México · 1234").performClick()
        compose.onNodeWithContentDescription("¿Dónde compraste?").performTextInput("Café prueba")
        listOf("5", "0", "0").forEach { compose.onNodeWithContentDescription("Tecla $it").performClick() }
        compose.onNodeWithText("Registrar compra").performClick()
        waitGone("Nueva compra")
        waitFor("Café prueba")
        assertEquals(500.0, runBlocking { repository.getAllTransactions().first() }.single().amount, 0.0)

        compose.onNodeWithText("Movimientos").performClick()
        waitFor("Total de 1 compra")
        compose.onNodeWithText("Análisis").performClick()
        waitFor("Ritmo de gasto")
        compose.onNodeWithText("Ajustes").performClick()
        waitFor("Bloqueo de la app")
        compose.onAllNodesWithText("Ajustes").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Tema y color").performClick()
        waitFor("Color de acento")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Bloqueo de la app")
        compose.onNodeWithText("Inicio").performClick()
        waitFor("Gastos activos")

        // La tarjeta viaja de Inicio a su detalle y de vuelta.
        compose.onAllNodesWithText("Tarjeta prueba").onFirst().performClick()
        waitFor("Próximo corte")
        compose.onNodeWithText("Pago").performClick()
        waitFor("Nuevo pago")
        waitFor("Debes $500.00")
        compose.onNodeWithText("Todo").performClick()
        compose.onNodeWithText("Registrar pago").performClick()
        waitGone("Nuevo pago")
        waitFor("BBVA México · 1234")
        // El ciclo abierto puede quedar debajo de la parte visible.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ciclo abierto"))
        assertEquals(500.0, runBlocking { repository.getAllPayments().first() }.single().amount, 0.0)
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Saldo total · 1 tarjeta")
    }

    @Test fun aPurchaseOpenedFromActiveExpensesReturnsThere() {
        addCard()
        val cardId = runBlocking { repository.getAllCards().first() }.single().id
        runBlocking {
            listOf("Vuelos", "Playeras").forEach { repository.insertTransaction(Transaction(cardId = cardId, description = it, amount = 80.0, category = "Viajes")) }
        }
        val list = hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        waitFor("Gastos activos")
        compose.onNode(list).performScrollToNode(hasText("Gastos activos"))
        waitFor("Ver todos")
        compose.onNodeWithText("Ver todos").performClick()
        waitFor("Todos tus gastos activos")
        waitGone("Ver todos")
        compose.onNodeWithText("Tarjeta prueba · 1234").performClick()
        compose.onNodeWithText("Vuelos").performClick()
        waitFor("Pagar esta compra")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitGone("Pagar esta compra")
        waitFor("Todos tus gastos activos")
        // Se conserva el filtro y Inicio no se ve detrás.
        compose.onNodeWithText("Tarjeta prueba · 1234").assertIsSelected()
        compose.onAllNodesWithText("Próximos pagos").assertCountEquals(0)

        // Pagar deslizando: el aviso de deshacer cabe completo en la pantalla.
        compose.onNodeWithText("Vuelos").performTouchInput { swipeRight(startX = centerX, endX = centerX + 400f, durationMillis = 300) }
        waitFor("Pagaste $80.00 de Vuelos")
        val screen = compose.onAllNodes(isRoot()).onFirst().getUnclippedBoundsInRoot()
        assertTrue(compose.onNodeWithText("Deshacer").getUnclippedBoundsInRoot().bottom < screen.bottom)
        compose.onNodeWithText("Deshacer").performClick()
        waitFor("Vuelos")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitGone("Todos tus gastos activos")
        waitFor("Gastos activos")
    }

    @Test fun recentActivityOpensThePurchaseAndPlansAreCreated() {
        addCard()
        compose.onNodeWithContentDescription("Agregar").performClick()
        waitFor("Un cargo que se repite")
        compose.onNodeWithText("Un cargo que se repite").performClick()
        waitFor("Nueva suscripción")
        waitFor("Spotify")
        compose.onNodeWithText("Spotify").performClick()
        listOf("1", "2", "9").forEach { compose.onNodeWithContentDescription("Tecla $it").performClick() }
        compose.onNodeWithText("Agregar suscripción").performClick()
        waitGone("Nueva suscripción")
        val saved = runBlocking { planning.recurring.first() }.single()
        assertEquals("Spotify", saved.description)
        assertEquals(129.0, saved.amount, 0.0)

        // Tocar una compra reciente abre esa compra, no la pestaña Movimientos.
        val cardId = saved.cardId
        runBlocking { repository.insertTransaction(Transaction(cardId = cardId, description = "Tacos", amount = 80.0, category = "Comida y Bebidas")) }
        // Inicio también tiene un carrusel: se busca la lista vertical.
        val list = hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        compose.onNode(list).performScrollToNode(hasText("Tu semana"))
        waitFor("Tacos")
        // Se aleja del borde inferior, donde la barra flotante recibiría el toque.
        compose.onNode(list).performTouchInput { swipeUp() }
        compose.onAllNodesWithText("Tacos").onLast().performClick()
        waitFor("Pagar esta compra")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitGone("Pagar esta compra")

        compose.onNodeWithText("Ajustes").performClick()
        waitFor("Presupuestos")
        compose.onNodeWithText("Presupuestos").performClick()
        waitFor("Agregar presupuesto")
        compose.onNodeWithText("Agregar presupuesto").performClick()
        waitFor("Comida y Bebidas")
        compose.onAllNodesWithText("Comida y Bebidas").onLast().performClick()
        waitFor("Tope al mes · llevas $80.00")
        listOf("5", "0", "0").forEach { compose.onNodeWithContentDescription("Tecla $it").performClick() }
        compose.onAllNodesWithText("Agregar presupuesto").onLast().performClick()
        waitFor("$80.00 de $500.00")
        assertEquals(500.0, runBlocking { planning.budgets.first() }.single().monthlyLimit, 0.0)
    }

    @Test fun deletingACardReturnsHomeOnlyAfterItIsGone() {
        addCard()
        compose.onAllNodesWithText("Tarjeta prueba").onFirst().performClick()
        waitFor("Próximo corte")
        compose.onNodeWithContentDescription("Eliminar tarjeta").performClick()
        compose.onNodeWithText("Eliminar").performClick()
        waitFor("Agrega tu primera tarjeta para empezar.")
        assertEquals(0, runBlocking { repository.getAllCards().first() }.size)
    }

    @Test fun rotationKeepsTheCurrentScreen() {
        addCard()
        compose.onNodeWithText("Movimientos").performClick()
        waitFor("Aún no hay movimientos")
        compose.activityRule.scenario.recreate()
        waitFor("Aún no hay movimientos")
    }

    @Test fun lockingHidesEverythingAndUnlockingReturnsToTheSamePlace() {
        addCard()
        compose.onNodeWithText("Movimientos").performClick()
        waitFor("Aún no hay movimientos")
        runBlocking { preferences.setBiometricEnabled(true) }
        compose.waitForIdle()
        compose.onNodeWithText("Aún no hay movimientos").assertExists("Encender el bloqueo no expulsa a nadie")

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        // Este teléfono de prueba no tiene PIN ni huella: se explica cómo salir de ahí.
        waitFor("Abrir ajustes del teléfono")
        compose.onNodeWithText("Aún no hay movimientos").assertDoesNotExist()
        compose.onNodeWithText("Inicio").assertDoesNotExist()

        runBlocking { preferences.setBiometricEnabled(false) }
        waitFor("Aún no hay movimientos")
    }

    @Test fun swipingAPurchasePaysItOrDeletesItAfterConfirming() {
        addCard()
        val cardId = runBlocking { repository.getAllCards().first() }.single().id
        runBlocking {
            repository.insertTransaction(Transaction(cardId = cardId, description = "Tacos", amount = 80.0, category = "Comida y Bebidas"))
            repository.insertTransaction(Transaction(cardId = cardId, description = "Pantalla", amount = 3_000.0, category = "Tecnología", isInstallment = true, installmentMonths = 6))
        }
        fun payments() = runBlocking { repository.getAllPayments().first() }
        fun row(name: String) = compose.onNodeWithText(name)
        compose.onNodeWithText("Movimientos").performClick()
        waitFor("Tacos")

        // Un movimiento corto no hace nada.
        row("Tacos").performTouchInput { swipe(center, center.copy(x = center.x + 60), 200) }
        compose.waitForIdle()
        assertEquals(0, payments().size)

        // Un gesto interrumpido tampoco, aunque ya hubiera llegado al punto de pagar.
        row("Tacos").performTouchInput { down(center); moveBy(Offset(100f, 0f)); moveBy(Offset(400f, 0f)); cancel() }
        compose.waitForIdle()
        assertEquals(0, payments().size)

        row("Tacos").performTouchInput { swipe(center, center.copy(x = center.x + 500), 300) }
        waitFor("Pagaste $80.00 de Tacos")
        assertEquals(80.0, payments().single().amount, 0.0)
        compose.onNodeWithText("Deshacer").performClick()
        compose.waitUntil(10_000) { payments().isEmpty() }

        // A meses es más dinero: primero pregunta.
        row("Pantalla").performTouchInput { swipe(center, center.copy(x = center.x + 500), 300) }
        waitFor("¿Liquidar todos los meses?")
        assertEquals(0, payments().size)
        compose.onNodeWithText("Pagar todo").performClick()
        compose.waitUntil(10_000) { payments().singleOrNull()?.amount == 3_000.0 }

        row("Tacos").performTouchInput { swipe(center, center.copy(x = center.x - 500), 300) }
        waitFor("¿Eliminar esta compra?")
        compose.onNodeWithText("Cancelar").performClick()
        waitGone("¿Eliminar esta compra?")
        assertEquals(2, runBlocking { repository.getAllTransactions().first() }.size)
        row("Tacos").performTouchInput { swipe(center, center.copy(x = center.x - 500), 300) }
        waitFor("¿Eliminar esta compra?")
        compose.onNodeWithText("Eliminar").performClick()
        compose.waitUntil(10_000) { runBlocking { repository.getAllTransactions().first() }.singleOrNull()?.description == "Pantalla" }
    }

    @Test fun refundsTagsAndProjectionsReachEveryScreen() {
        addCard()
        val cardId = runBlocking { repository.getAllCards().first() }.single().id
        runBlocking {
            repository.insertTransaction(Transaction(cardId = cardId, description = "Zapatos", amount = 900.0, category = "Ropa y Accesorios", tags = "viaje"))
            repository.insertTransaction(Transaction(cardId = cardId, description = "Pantalla", amount = 3_000.0, category = "Tecnología", isInstallment = true, installmentMonths = 6))
        }
        compose.onNodeWithText("Movimientos").performClick()
        waitFor("Zapatos")
        compose.onNodeWithText("Zapatos").performClick()
        waitFor("¿Te devolvieron dinero?")
        compose.onNodeWithText("Registrar").performScrollTo().performClick()
        waitFor("Nueva devolución")
        waitFor("Te pueden devolver hasta $900.00")
        compose.onNodeWithText("Todo").performClick()
        compose.onNodeWithText("Registrar devolución").performClick()
        waitGone("Nueva devolución")
        waitFor("Te devolvieron")
        val refund = runBlocking { repository.getAllPayments().first() }.single()
        assertEquals(900.0, refund.amount, 0.0)
        assertEquals(PaymentKind.REFUND, refund.kind)

        // La etiqueta abre los movimientos ya filtrados, y de ahí se vuelve a la compra.
        compose.onNodeWithText("#viaje").performScrollTo().performClick()
        waitFor("Total de 1 compra")
        compose.onNodeWithText("Pantalla").assertDoesNotExist()
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Te devolvieron")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Pantalla")

        compose.onNodeWithText("Ajustes").performClick()
        waitFor("Próximos meses")
        compose.onNodeWithText("Próximos meses").performScrollTo().performClick()
        waitFor("Compras a meses")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Comercios aprendidos")
        // Se baja un poco más para que la fila no quede detrás de la barra flotante.
        compose.onNodeWithText("Exportar datos").performScrollTo()
        compose.onNodeWithText("Comercios aprendidos").performClick()
        waitFor("Aún no has corregido ninguno")
    }

    @Test fun theStatementIsReviewedFromTheCard() {
        addCard()
        compose.onAllNodesWithText("Tarjeta prueba").onFirst().performClick()
        waitFor("Próximo corte")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Comparar con mi estado de cuenta"))
        compose.onNodeWithText("Comparar con mi estado de cuenta").performClick()
        waitFor("Estado de cuenta")
        waitFor("No registraste movimientos en este corte.")
        compose.onNodeWithContentDescription("«Pago para no generar intereses» de tu banco").performTextInput("0")
        waitFor("Todo cuadra")
        compose.onNodeWithText("Terminar revisión").performScrollTo().performClick()
        waitFor("Revisado")
        compose.waitUntil(10_000) { runBlocking { planning.statementChecks(repository.getAllCards().first().single().id).first() }.singleOrNull()?.finishedAt != null }
    }

    /** Android puede quitar el permiso al actualizar: hay que decirlo aunque no se abra la app. */
    @Test fun anUpdateThatLosesThePermissionIsNotified() {
        val app = compose.activity.application
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val shown = org.robolectric.Shadows.shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        val replaced = android.content.Intent.ACTION_MY_PACKAGE_REPLACED
        app.registerReceiver(com.example.solanceapp.notification.BootReceiver(), android.content.IntentFilter(replaced), Context.RECEIVER_NOT_EXPORTED)
        runBlocking { preferences.setBankNotificationsEnabled(true) }
        app.sendBroadcast(android.content.Intent(replaced).setPackage(app.packageName))
        compose.waitUntil(10_000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            shown.allNotifications.any { it.extras.getString(android.app.Notification.EXTRA_TITLE) == "Ya no se detectan tus compras" }
        }
        // El inicio dice lo mismo.
        addCard()
        waitFor("Ya no se detectan tus compras")
    }
}
