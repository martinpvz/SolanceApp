package com.example.solanceapp.ui

import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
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

    private val verticalList = hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    /** Inicio crea sus renglones al bajar: se llega hasta el que se busca y se aleja de la barra flotante. */
    private fun scrollTo(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodes(verticalList).fetchSemanticsNodes().isNotEmpty() }
        // El renglón puede tardar un momento en llegar de la base de datos.
        compose.waitUntil(10_000) { runCatching { compose.onNode(verticalList).performScrollToNode(hasText(text)) }.isSuccess }
        compose.onNode(verticalList).performTouchInput { swipe(center, center.copy(y = center.y - 200f), 400) }
        waitFor(text)
    }

    /** La barra solo lleva iconos: cada pestaña se nombra para los lectores de pantalla. */
    private fun tab(name: String) = compose.onNodeWithContentDescription(name).performClick()

    private fun waitForTitle(title: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithContentDescription(title).fetchSemanticsNodes().isNotEmpty()
    }

    /** El botón que se desliza también responde a la acción que usa un lector de pantalla. */
    private fun slide(name: String) = compose.onNodeWithContentDescription(name).performSemanticsAction(SemanticsActions.OnClick)

    /** En Movimientos una compra de esta semana sale en el mosaico y en su renglón: aquí se usa el renglón. */
    private fun row(name: String): SemanticsNodeInteraction {
        val list = hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        compose.onNode(list).performTouchInput { swipeUp() }
        compose.waitForIdle()
        return compose.onAllNodesWithText(name).onLast()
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
        compose.onNodeWithContentDescription("Agregar").performClick()
        waitFor("Compra")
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

        tab("Movimientos")
        waitFor("Una sola compra en 7 días")
        tab("Análisis")
        waitFor("Ritmo de gasto")
        tab("Ajustes")
        waitFor("Bloqueo de la app")
        compose.onAllNodesWithText("Ajustes").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Tema y color").performClick()
        waitFor("Pareja de colores")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Bloqueo de la app")
        tab("Inicio")
        scrollTo("Gastos activos")
        compose.onNode(verticalList).performScrollToNode(hasText("Tarjeta prueba"))

        // La tarjeta viaja de Inicio a su detalle y de vuelta.
        compose.onAllNodesWithText("Tarjeta prueba").onFirst().performClick()
        waitFor("Debes en esta tarjeta")
        compose.onNodeWithText("Pagar").performClick()
        waitFor("Pagar Tarjeta prueba")
        waitFor("Debes $500.00")
        compose.onNodeWithText("Todo").performClick()
        slide("Registrar pago")

        // Pagar todo se celebra, y desde ahí se puede deshacer y volver a pagar.
        waitFor("Pagaste $500.00 y Tarjeta prueba quedó sin deuda.")
        compose.onNodeWithText("Deshacer").performClick()
        waitGone("Pagaste $500.00 y Tarjeta prueba quedó sin deuda.")
        waitFor("Debes $500.00")
        assertEquals(0, runBlocking { repository.getAllPayments().first() }.size)
        slide("Registrar pago")
        waitFor("Qué paz")
        compose.onNodeWithText("Qué paz").performClick()
        waitGone("Pagar Tarjeta prueba")
        waitFor("Debes en esta tarjeta")
        // El ciclo abierto puede quedar debajo de la parte visible.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ciclo abierto"))
        assertEquals(500.0, runBlocking { repository.getAllPayments().first() }.single().amount, 0.0)
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Debes en tu tarjeta")
    }

    private fun scrolled() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    /** Al cambiar de pestaña se empieza desde arriba; al volver de un detalle, donde uno estaba. */
    @Test fun aTabStartsAtTheTopButComingBackFromADetailDoesNot() {
        addCard()
        tab("Ajustes")
        waitFor("Bloqueo de la app")
        compose.onNodeWithText("Comercios aprendidos").performScrollTo()
        compose.onNodeWithText("Exportar datos").performScrollTo()
        val place = scrolled()
        assertTrue(place > 0f)
        compose.onNodeWithText("Comercios aprendidos").performClick()
        waitFor("Aún no has corregido ninguno")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Exportar datos")
        compose.waitUntil(10_000) { runCatching { scrolled() }.getOrNull() == place }

        tab("Análisis")
        waitForTitle("Análisis")
        waitGone("Exportar datos")
        tab("Ajustes")
        waitFor("Bloqueo de la app")
        compose.waitUntil(10_000) { runCatching { scrolled() }.getOrNull() == 0f }

        // También con el botón Atrás del teléfono, que lleva a Inicio.
        tab("Inicio")
        scrollTo("Gastos activos")
        assertTrue(scrolled() > 0f)
        tab("Ajustes")
        waitFor("Bloqueo de la app")
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitGone("Bloqueo de la app")
        compose.waitUntil(10_000) { runCatching { scrolled() }.getOrNull() == 0f }
    }

    @Test fun aPurchaseOpenedFromActiveExpensesReturnsThere() {
        addCard()
        val cardId = runBlocking { repository.getAllCards().first() }.single().id
        runBlocking {
            listOf("Vuelos", "Playeras").forEach { repository.insertTransaction(Transaction(cardId = cardId, description = it, amount = 80.0, category = "Viajes")) }
        }
        scrollTo("Ver todos")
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

        tab("Ajustes")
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
        waitFor("Debes en esta tarjeta")
        compose.onNodeWithContentDescription("Más opciones").performClick()
        waitFor("Eliminar tarjeta")
        compose.onNodeWithText("Eliminar tarjeta").performClick()
        compose.onNodeWithText("Eliminar").performClick()
        waitFor("Agrega tu primera tarjeta para empezar.")
        assertEquals(0, runBlocking { repository.getAllCards().first() }.size)
    }

    @Test fun rotationKeepsTheCurrentScreen() {
        addCard()
        tab("Movimientos")
        waitForTitle("Nada por aquí")
        compose.activityRule.scenario.recreate()
        waitForTitle("Nada por aquí")
    }

    @Test fun lockingHidesEverythingAndUnlockingReturnsToTheSamePlace() {
        addCard()
        tab("Movimientos")
        waitForTitle("Nada por aquí")
        runBlocking { preferences.setBiometricEnabled(true) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Nada por aquí").assertExists("Encender el bloqueo no expulsa a nadie")

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        // Este teléfono de prueba no tiene PIN ni huella: se explica cómo salir de ahí.
        waitFor("Abrir ajustes del teléfono")
        compose.onNodeWithContentDescription("Nada por aquí").assertDoesNotExist()
        compose.onNodeWithContentDescription("Inicio").assertDoesNotExist()

        runBlocking { preferences.setBiometricEnabled(false) }
        waitForTitle("Nada por aquí")
    }

    @Test fun swipingAPurchasePaysItOrDeletesItAfterConfirming() {
        addCard()
        val cardId = runBlocking { repository.getAllCards().first() }.single().id
        runBlocking {
            repository.insertTransaction(Transaction(cardId = cardId, description = "Tacos", amount = 80.0, category = "Comida y Bebidas"))
            repository.insertTransaction(Transaction(cardId = cardId, description = "Pantalla", amount = 3_000.0, category = "Tecnología", isInstallment = true, installmentMonths = 6))
        }
        fun payments() = runBlocking { repository.getAllPayments().first() }
        tab("Movimientos")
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

        // Lo que también es de otra persona no se paga completo sin preguntar.
        val tacos = runBlocking { repository.getAllTransactions().first() }.single { it.description == "Tacos" }
        runBlocking { repository.updateTransaction(tacos.copy(split = "|1;Papá|1")) }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("50% tuyo", substring = true).fetchSemanticsNodes().isNotEmpty() }
        row("Tacos").performTouchInput { swipe(center, center.copy(x = center.x + 500), 300) }
        waitFor("¿Pagarla toda tú?")
        assertEquals(1, payments().size)
        compose.onNodeWithText("Cancelar").performClick()
        waitGone("¿Pagarla toda tú?")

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
        tab("Movimientos")
        waitFor("Zapatos")
        row("Zapatos").performClick()
        waitFor("¿Te devolvieron dinero?")
        compose.onNodeWithText("Registrar").performScrollTo().performClick()
        waitFor("Nueva devolución")
        waitFor("Te pueden devolver hasta $900.00")
        compose.onNodeWithText("Todo").performClick()
        slide("Registrar devolución")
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

        tab("Ajustes")
        waitFor("Próximos meses")
        compose.onNodeWithText("Próximos meses").performScrollTo().performClick()
        waitFor("Lo que ya tienes comprometido")
        scrollTo("Compras a meses")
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
        waitFor("Debes en esta tarjeta")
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

    /** Lo que se agrega como frecuente sigue ahí en la siguiente compra. */
    @Test fun aNewPersonIsRememberedForTheNextPurchase() {
        addCard()
        val card = runBlocking { repository.getAllCards().first() }.single().id
        fun openForm() {
            compose.onNodeWithContentDescription("Agregar").performClick()
            waitFor("Compra"); compose.onNodeWithText("Compra").performClick()
            waitFor("Nueva compra")
            compose.onNodeWithText("¿De quién es?").performScrollTo().performClick()
            waitFor("Listo")
        }
        openForm()
        compose.onNodeWithText("Persona").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Nombre").performTextInput("Lupita")
        compose.onNodeWithText("Listo").performScrollTo().performClick()
        waitFor("Lupita 100%")
        runBlocking { assertEquals(listOf("Lupita"), preferences.frequentPeopleFlow.first { it.saved.isNotEmpty() }.saved) }
        assertEquals(0, runBlocking { repository.getAllTransactions().first() }.count { it.cardId == card })
        compose.activityRule.scenario.recreate()
        waitFor("Lupita 100%")
        compose.onNodeWithText("¿De quién es?").performScrollTo().performClick()
        waitFor("Lupita")
        runBlocking { preferences.updateFrequentPeople { com.example.solanceapp.data.model.FrequentPeople() } }
    }

    /** Navigation toma «null» como vacío: antes cerraba la app. */
    @Test fun aPersonCanBeCalledNull() {
        addCard()
        runBlocking {
            val card = repository.getAllCards().first().single().id
            repository.insertTransaction(Transaction(cardId = card, description = "Tacos", amount = 80.0, split = "null|1"))
        }
        compose.onNodeWithText("Tarjeta prueba").performClick()
        waitFor("Debes en esta tarjeta")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("1 compra"))
        compose.onNodeWithText("1 compra").performClick()
        waitFor("Mandar resumen")
        compose.onNodeWithText("Registrar un pago").performClick()
        waitFor("Pago de null")
    }

    /** De la tarjeta a la persona, y de ahí a registrar su pago. */
    @Test fun aPersonOpensFromTheCard() {
        addCard()
        runBlocking {
            val card = repository.getAllCards().first().single().id
            repository.insertTransaction(Transaction(cardId = card, description = "Tacos", amount = 80.0, split = "Papá|1"))
        }
        compose.onNodeWithText("Tarjeta prueba").performClick()
        waitFor("Debes en esta tarjeta")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("1 compra"))
        compose.onNodeWithText("1 compra").performClick()
        waitFor("Mandar resumen")
        waitFor("1 compra en Tarjeta prueba")
        compose.onNodeWithText("Registrar un pago").performClick()
        waitFor("Pago de Papá")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Mandar resumen")
        runBlocking { repository.receiveFrom("Papá", repository.getAllCards().first().single().id, repository.getAllTransactions().first().single().id, 80.0, System.currentTimeMillis()) }
        waitFor("Están a mano")
    }

    /** Tocar dos veces el mismo aviso no apila pantallas, y con la app bloqueada su destino espera aunque se gire el teléfono. */
    @Test fun reminderLinksOpenOnceAndWaitForTheLock() {
        addCard()
        val (card, tacos) = runBlocking {
            val card = repository.getAllCards().first().single().id
            card to repository.insertTransaction(Transaction(cardId = card, description = "Tacos", amount = 80.0, split = "|1;Papá|1"))
        }
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        fun open(link: com.example.solanceapp.navigation.AppLink, person: String = "") = compose.activityRule.scenario.onActivity {
            // El que lleva la pantalla en la prueba la reconoce por el intent con que se abrió.
            val original = it.intent
            instrumentation.callActivityOnNewIntent(it, com.example.solanceapp.navigation.AppLink.intent(it, link, tacos, card, person))
            it.intent = original
        }
        repeat(2) {
            open(com.example.solanceapp.navigation.AppLink.PAY_PURCHASE, "Papá")
            waitFor("Pago de Papá"); compose.waitForIdle()
        }
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Tarjeta prueba")

        runBlocking { preferences.setHideAmounts(true) }
        repeat(2) {
            open(com.example.solanceapp.navigation.AppLink.SEND_REMINDER)
            var sent: android.content.Intent? = null
            compose.waitUntil(10_000) {
                compose.activityRule.scenario.onActivity { activity -> sent = org.robolectric.Shadows.shadowOf(activity).nextStartedActivity ?: sent }
                sent != null
            }
            @Suppress("DEPRECATION") val text = sent!!.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!.getStringExtra(android.content.Intent.EXTRA_TEXT)!!
            assertEquals("Con los montos ocultos el mensaje no los lleva", false, '$' in text)
        }
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("Tarjeta prueba")

        runBlocking { preferences.setHideAmounts(false); preferences.setBiometricEnabled(true) }
        compose.waitForIdle()
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        waitGone("Tarjeta prueba")
        open(com.example.solanceapp.navigation.AppLink.PAY_PURCHASE, "Papá")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("Pago de Papá").fetchSemanticsNodes().size)
        runBlocking { preferences.setBiometricEnabled(false) }
        waitFor("Pago de Papá")
    }
}
