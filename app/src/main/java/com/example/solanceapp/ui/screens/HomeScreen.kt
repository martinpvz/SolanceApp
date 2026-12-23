package com.example.solanceapp.ui.screens

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.BigTitle
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.ProgressBar
import com.example.solanceapp.ui.components.SlabShape
import com.example.solanceapp.ui.components.StillAmount
import com.example.solanceapp.ui.components.tick
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.fieldTrack
import com.example.solanceapp.ui.theme.solBrand
import kotlinx.coroutines.delay
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import com.example.solanceapp.ui.components.SunFace
import com.example.solanceapp.ui.components.SunMood
import com.example.solanceapp.ui.components.fieldAndSheet
import com.example.solanceapp.ui.components.rememberCardFills
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.fieldColor
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.onAction
import com.example.solanceapp.ui.components.expenseUndoShown
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.RowGroup
import com.example.solanceapp.ui.components.UndoBar
import com.example.solanceapp.viewmodel.HomeAlert
import com.example.solanceapp.viewmodel.UndoAction
import com.example.solanceapp.viewmodel.PendingPurchase
import com.example.solanceapp.viewmodel.PlanningUiState
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.formatPercent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.data.preferences.CardSortOption
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SelectSheet
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.DashboardCard
import com.example.solanceapp.utils.DashboardSummary
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.CardWithStats
import com.example.solanceapp.viewmodel.CardsUiState
import com.example.solanceapp.viewmodel.CardsViewModel
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HomeScreen(
    viewModel: CardsViewModel,
    onCardClick: (Long) -> Unit,
    onAddCardClick: () -> Unit,
    onAddTransactionClick: () -> Unit = {},
    onAddPaymentClick: (Long) -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToAllTransactions: (autoFocusSearch: Boolean) -> Unit = {},
    onViewTransactionDetail: (cardId: Long, txId: Long) -> Unit = { _, _ -> },
    /** Sin destino de navegación, el análisis se abre como ventana. */
    onOpenAnalysis: (() -> Unit)? = null,
    plan: PlanningUiState = PlanningUiState(isLoading = false),
    planActions: HomePlanActions = HomePlanActions(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        when {
            state.isLoading && state.cards.isEmpty() -> LoadingIndicator()
            state.error != null && state.cards.isEmpty() -> Box(
                Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center,
            ) {
                MessageState(
                    title = "No pudimos cargar tus tarjetas",
                    message = state.error.orEmpty(),
                    icon = SolIcons.Offline,
                    actionLabel = "Reintentar",
                    onAction = viewModel::refresh,
                )
            }
            state.cards.isEmpty() -> EmptyHome(onAddCardClick, onNavigateToSettings)
            else -> HomeContent(
                state = state,
                onToggleAmounts = viewModel::toggleHideAmounts,
                onSortChange = viewModel::setSortOption,
                onCardClick = onCardClick,
                onAddCardClick = onAddCardClick,
                onAddTransactionClick = onAddTransactionClick,
                onAddPaymentClick = onAddPaymentClick,
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToAllTransactions = onNavigateToAllTransactions,
                onViewTransactionDetail = onViewTransactionDetail,
                onOpenAnalysis = onOpenAnalysis,
                plan = plan,
                planActions = planActions,
            )
        }
        UndoBar(plan.undo?.message, planActions.onUndo, { plan.undo?.let(planActions.onUndoTimeout) },
            // Si también se acaba de pagar una compra, este aviso se pone encima del otro.
            Modifier.align(Alignment.BottomCenter).padding(bottom = if (expenseUndoShown()) 148.dp else 80.dp), id = plan.undo)
    }
}

/** Lo que Inicio puede hacer con compras detectadas, suscripciones y presupuestos. */
class HomePlanActions(
    val onOpenInbox: () -> Unit = {},
    val onReview: (PendingPurchase) -> Unit = {},
    val onSave: (PendingPurchase) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onUndoTimeout: (UndoAction) -> Unit = {},
    val onOpenSubscriptions: () -> Unit = {},
    val onOpenBudgets: () -> Unit = {},
    val onOpenFuture: () -> Unit = {},
    val onOpenActiveExpenses: () -> Unit = {},
    val onBuyWith: (Long) -> Unit = {},
    val onAlert: (HomeAlert) -> Unit = {},
    val onDismissAlert: (HomeAlert) -> Unit = {},
)

@Composable
private fun HomeContent(
    state: CardsUiState,
    onToggleAmounts: () -> Unit,
    onSortChange: (CardSortOption) -> Unit,
    onCardClick: (Long) -> Unit,
    onAddCardClick: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onAddPaymentClick: (Long) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAllTransactions: (Boolean) -> Unit,
    onViewTransactionDetail: (Long, Long) -> Unit,
    onOpenAnalysis: (() -> Unit)?,
    plan: PlanningUiState,
    planActions: HomePlanActions,
) {
    val cards = state.cards
    var showAnalysis by rememberSaveable { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }

    if (showAnalysis) ConsumptionSheet(
        summary = state.dashboard,
        onDismiss = { showAnalysis = false },
        onMovements = { showAnalysis = false; onNavigateToAllTransactions(false) },
        onCardClick = { showAnalysis = false; onCardClick(it) },
    )
    if (showSort) SortSheet(state.sortOption, onSortChange) { showSort = false }

    val list = rememberLazyListState()
    val cardById = remember(cards) { cards.associate { it.card.id to it.card } }
    val upcoming = remember(state.dashboard) { state.dashboard.upcomingPayments() }
    var weekDay by rememberSaveable { mutableStateOf<Long?>(null) }

    val field = fieldColor
    val sheet = SolanceDesign.bg
    val fills = rememberCardFills(remember(cards) { cards.map { it.card } })
    val slabs = remember(cards, state.dashboard, fills, field, SolanceDesign.isDark) { homeSlabs(cards, upcoming, fills, field) }
    // Encabezado y total, después una placa por tarjeta y al final la hoja con lo demás.
    val sheetStart = 2 + slabs.size
    val statusBar = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val statusBarPx = with(LocalDensity.current) { statusBar.toPx() }
    // Arriba siempre hay un solo color, el de la placa que va pasando: así la hora se lee y nada se le encima.
    val topColor by remember(slabs, field, sheet, statusBarPx) {
        derivedStateOf {
            val index = list.layoutInfo.visibleItemsInfo.firstOrNull { it.offset + it.size - list.layoutInfo.viewportStartOffset > statusBarPx * .6f }?.index ?: 0
            if (index < 2) field else slabs.getOrNull(index - 2)?.tone?.fill ?: sheet
        }
    }
    StatusBarOver(topColor)

    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().fieldAndSheet(list, sheetStart, field, sheet),
        contentPadding = PaddingValues(bottom = navigationBarInset() + SolanceDesign.tabBarSpace),
    ) {
        item(key = "top") {
            HomeTopBar(state.userName, state.today, LocalHideAmounts.current, onToggleAmounts,
                onSearch = { onNavigateToAllTransactions(true) }, onProfile = onNavigateToSettings, Modifier.padding(top = statusBar))
        }
        item(key = "total") {
            // Se queda atrás mientras las placas suben y la cubren.
            TotalBalance(cards, Modifier.graphicsLayer {
                val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 1 }
                translationY = if (item != null && item.offset < 0) -item.offset * .45f else 0f
            }) { onOpenAnalysis?.invoke() ?: run { showAnalysis = true } }
        }
        itemsIndexed(slabs, key = { _, it -> "card-${it.card.card.id}" }, contentType = { _, it -> if (it.due != null) "due" else "card" }) { index, slab ->
            CardSlab(slab, slabs.getOrNull(index - 1)?.tone?.fill ?: field, state.today, Modifier.rise(index),
                onOpen = { onCardClick(slab.card.card.id) }, onPay = { onAddPaymentClick(slab.card.card.id) })
        }
        item(key = "shortcuts") {
            Box(Modifier.background(slabs.lastOrNull()?.tone?.fill ?: field).clip(SlabShape).background(sheet)) {
                Shortcuts(
                    Modifier.padding(top = 22.dp), canSort = cards.size > 1, onSort = { showSort = true }, onAddCard = onAddCardClick, planActions,
                )
            }
        }
        if (plan.pending.isNotEmpty()) item(key = "review") {
            ReviewSection(plan.pending, Modifier.animateItem(), planActions.onOpenInbox, planActions.onReview, planActions.onSave)
        }
        if (plan.alerts.isNotEmpty()) item(key = "alerts") {
            AlertSection(plan.alerts, Modifier.animateItem(), "Vale la pena revisar", 20.dp, planActions.onAlert, planActions.onDismissAlert)
        }
        if (plan.advice.size > 1) item(key = "advice") {
            AdviceCard(plan.advice, Modifier.padding(horizontal = 20.dp).padding(top = 20.dp), planActions.onBuyWith)
        }
        // El más próximo ya está arriba, en grande.
        if (upcoming.size > 1) item(key = "upcoming") {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 24.dp)) {
                SectionTitle("Próximos pagos", trailing = { TextLink("Ver meses", planActions.onOpenFuture) })
                RowGroup(upcoming.drop(1), dividerStart = 60) { entry ->
                    PaymentDueRow(entry, state.today, { onCardClick(entry.card.id) }, { onAddPaymentClick(entry.card.id) })
                }
            }
        }
        activeExpenses(state.dashboard, cardById, list, onSeeAll = planActions.onOpenActiveExpenses, onTxClick = onViewTransactionDetail)
        if (state.recentTransactions.isNotEmpty()) weekSection(
            state.week, state.recentTransactions, state.today, weekDay, list, onSelect = { weekDay = it },
            onSeeAll = { onNavigateToAllTransactions(false) }, onTxClick = onViewTransactionDetail,
        )
    }
    Box(Modifier.fillMaxWidth().height(statusBar).drawBehind { drawRect(topColor) })
}

/** Una tarjeta en Inicio. [due] solo lo lleva la que toca pagar primero: es la única desplegada. */
private class HomeSlab(val card: CardWithStats, val tone: CardTone, val due: DashboardCard?, val entry: DashboardCard?)

private fun homeSlabs(cards: List<CardWithStats>, upcoming: List<DashboardCard>, fills: Map<Long, Color>, field: Color): List<HomeSlab> {
    val next = upcoming.firstOrNull()
    val byId = upcoming.associateBy { it.card.id }
    return cards.sortedByDescending { it.card.id == next?.card?.id }.map { card ->
        val fill = fills.getValue(card.card.id)
        val first = card.card.id == next?.card?.id
        // En oscuro solo se enciende la que hay que atender.
        HomeSlab(card, if (SolanceDesign.isDark && !first) CardTone.dimmed(fill, field) else CardTone.of(fill), next.takeIf { first }, byId[card.card.id])
    }
}

/** Las placas suben una tras otra la primera vez que se abre Inicio. */
private fun Modifier.rise(index: Int): Modifier = composed {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) { shown = true; if (progress.value < 1f) { delay(index.coerceAtMost(6) * 55L); progress.animateTo(1f, spring(.74f, 240f)) } }
    graphicsLayer { translationY = (1f - progress.value) * 180.dp.toPx() }
}

@Composable
private fun CardSlab(slab: HomeSlab, behind: Color, today: LocalDate, modifier: Modifier, onOpen: () -> Unit, onPay: () -> Unit) {
    val card = slab.card
    val tone = slab.tone
    Box(modifier.fillMaxWidth().background(behind)) {
        Column(
            Modifier.fillMaxWidth().clip(SlabShape).background(tone.fill).clickable(onClickLabel = "Ver tarjeta", role = Role.Button, onClick = onOpen)
                .padding(start = 26.dp, end = 22.dp, top = 22.dp, bottom = 24.dp),
        ) {
            val due = slab.due
            if (due == null) {
                val credit = card.creditBalance > 0
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(card.card.cardNickname, Modifier.weight(1f), color = tone.ink, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    StillAmount(if (credit) card.creditBalance else card.outstandingBalance, 36.sp, tone.ink)
                }
                val note = when {
                    credit -> "A tu favor"
                    slab.entry != null -> "Paga ${money(slab.entry.financials.nextStatement.amountToAvoidInterest)} antes del ${FormatUtils.formatDayMonth(slab.entry.financials.nextStatement.period.paymentDueDate)}"
                    else -> null
                }
                if (note != null) Text(note, Modifier.padding(top = 2.dp), color = tone.ink, style = MaterialTheme.typography.titleSmall)
            } else {
                val statement = due.financials.nextStatement
                val days = FormatUtils.daysUntil(statement.period.paymentDueDate, today)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(card.card.cardNickname, Modifier.weight(1f), color = tone.ink, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("•• ${card.card.lastFourDigits}", color = tone.ink, style = MaterialTheme.typography.titleMedium)
                }
                MoneyDisplay(statement.amountToAvoidInterest, Modifier.padding(top = 6.dp, bottom = 6.dp), size = 128.sp, color = tone.ink, countUp = false)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (days <= 3) Icon(SolIcons.Warning, null, Modifier.size(22.dp), tint = tone.ink)
                    Text(
                        when {
                            days < 0 -> "Venció el ${FormatUtils.formatDayMonth(statement.period.paymentDueDate)}"
                            days == 0 -> "Vence hoy"
                            days == 1 -> "Vence mañana"
                            !statement.isClosed -> "Estimado, se paga el ${FormatUtils.formatDayMonth(statement.period.paymentDueDate)}"
                            else -> "Págalos antes del ${FormatUtils.formatDayMonth(statement.period.paymentDueDate)}"
                        },
                        Modifier.weight(1f), color = tone.ink, style = MaterialTheme.typography.titleMedium,
                    )
                    val haptics = LocalHapticFeedback.current
                    Row(
                        Modifier.springTap { haptics.tick(); onPay() }.heightIn(min = 54.dp).clip(CircleShape).background(tone.ink).padding(start = 24.dp, end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Pagar", color = tone.fill, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
                        Icon(SolIcons.ArrowRight, null, Modifier.size(20.dp), tint = tone.fill)
                    }
                }
            }
        }
    }
}

/** Accesos a lo que no cabe en la barra, cada uno de su color. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Shortcuts(modifier: Modifier, canSort: Boolean, onSort: () -> Unit, onAddCard: () -> Unit, actions: HomePlanActions) {
    val haptics = LocalHapticFeedback.current
    // En teléfonos angostos también caben de dos en dos.
    val compact = LocalConfiguration.current.screenWidthDp < 400
    @Composable
    fun shortcut(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) = Row(
        Modifier.springTap { haptics.tick(); onClick() }.heightIn(min = 50.dp).clip(CircleShape).background(color).padding(start = if (compact) 11.dp else 15.dp, end = if (compact) 14.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp),
    ) {
        Icon(icon, null, Modifier.size(if (compact) 18.dp else 21.dp), tint = SolInk)
        Text(label, color = SolInk, style = MaterialTheme.typography.labelLarge.copy(fontSize = if (compact) 14.sp else 15.sp), maxLines = 1)
    }
    FlowRow(modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shortcut("Suscripciones", SolIcons.Subscription, SolLilac, actions.onOpenSubscriptions)
        shortcut("Presupuestos", SolIcons.Budget, SolSun, actions.onOpenBudgets)
        shortcut("Próximos meses", SolIcons.Calendar, Color(0xFFFF9BD8), actions.onOpenFuture)
        shortcut("Agregar tarjeta", SolIcons.Card, Color(0xFFD8FF3E), onAddCard)
        if (canSort) shortcut("Ordenar tarjetas", SolIcons.Sort, if (SolanceDesign.isDark) Color(0xFF7FE3FF) else Color.White, onSort)
    }
}

@Composable
private fun SortSheet(sort: CardSortOption, onSortChange: (CardSortOption) -> Unit, onDismiss: () -> Unit) = SelectSheet(
    title = "Ordenar tarjetas",
    items = CardSortOption.entries,
    selectedItem = sort,
    onItemSelected = onSortChange,
    onDismiss = onDismiss,
    itemLabel = {
        when (it) {
            CardSortOption.ADDED -> "Como las agregaste"
            CardSortOption.ALPHABETICAL -> "Por nombre"
            CardSortOption.CUTOFF_DAY -> "Por día de corte"
            CardSortOption.PAYMENT_DAY -> "Por día de pago"
        }
    },
)

@Composable
private fun HomeTopBar(
    name: String,
    today: LocalDate,
    hidden: Boolean,
    onToggleAmounts: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    modifier: Modifier,
) {
    val firstName = name.substringBefore(' ')
    val date = remember(today) {
        FormatUtils.formatWeekdayDate(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
            .replaceFirstChar(Char::titlecase)
    }
    Row(modifier.fillMaxWidth().padding(start = 26.dp, end = 12.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).springTap(onClickLabel = "Abrir ajustes", onClick = onProfile)) {
            Text(if (firstName.isEmpty()) "Hola" else "Hola, $firstName", color = Color.White, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(date, color = Color.White.copy(alpha = .84f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        val pop = solBrand.pop
        IconBtn(if (hidden) SolIcons.EyeOff else SolIcons.Eye, if (hidden) "Mostrar montos" else "Ocultar montos", onToggleAmounts, filled = false, tint = pop)
        IconBtn(SolIcons.Search, "Buscar movimientos", onSearch, filled = false, tint = pop)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TotalBalance(cards: List<CardWithStats>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val used = MoneyMath.sumMajor(cards.map { it.outstandingBalance })
    val limit = MoneyMath.sumMajor(cards.map { it.card.creditLimit })
    val available = MoneyMath.sumMajor(cards.map { it.availableCredit })
    Column(
        modifier.fillMaxWidth().springTap(onClickLabel = "Ver análisis", onClick = onClick)
            .padding(horizontal = 24.dp).padding(top = 26.dp, bottom = 30.dp),
    ) {
        Text(if (cards.size == 1) "Debes en tu tarjeta" else "Debes en total", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
        MoneyDisplay(used, Modifier.padding(top = 4.dp, bottom = 12.dp), size = 200.sp, color = solBrand.pop)
        if (limit > 0) {
            ProgressBar((used / limit).toFloat(), color = solBrand.pop, track = fieldTrack, height = 16.dp)
            FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Usas ${formatPercent(used / limit * 100)}", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                Text("${money(available)} libres", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
            }
        }
    }
}

/** Tarjetas con algo por pagar, de la fecha más próxima a la más lejana. */
private fun DashboardSummary.upcomingPayments(): List<DashboardCard> = cards
    .filter { it.financials.nextStatement.amountToAvoidInterest > 0.0 }
    .sortedBy { it.financials.nextStatement.period.paymentDueDate }

@Composable
private fun EmptyHome(onAddCardClick: () -> Unit, onOpenSettings: () -> Unit) {
    val field = fieldColor
    val pop = solBrand.pop
    StatusBarOver(field)
    Column(
        Modifier.fillMaxSize().background(field).verticalScroll(rememberScrollState()).safeDrawingPadding().padding(horizontal = 24.dp).padding(top = 28.dp, bottom = SolanceDesign.tabBarSpace),
    ) {
        BigTitle("Todo", "empieza", "aquí", color = pop, size = 150)
        Text("Agrega tu primera tarjeta para empezar.", Modifier.padding(top = 16.dp, bottom = 24.dp), color = Color.White,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 25.sp))
        BigButton("Agregar tarjeta", onAddCardClick, Modifier.fillMaxWidth(), color = pop, ink = SolInk, icon = SolIcons.Add)
        TextLink("Importar datos desde respaldo", onOpenSettings, Modifier.padding(top = 6.dp).align(Alignment.CenterHorizontally).padding(end = 12.dp), color = Color.White)
        SunFace(SunMood.UP, Modifier.padding(top = 12.dp).align(Alignment.CenterHorizontally).size(210.dp))
    }
}
