package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.CompactText
import androidx.compose.foundation.layout.aspectRatio
import com.example.solanceapp.ui.components.aurora
import com.example.solanceapp.ui.components.RowGroup
import com.example.solanceapp.ui.components.UndoBar
import com.example.solanceapp.viewmodel.HomeAlert
import com.example.solanceapp.viewmodel.UndoAction
import com.example.solanceapp.viewmodel.PendingPurchase
import com.example.solanceapp.viewmodel.PlanningUiState
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.formatPercent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.data.preferences.CardSortOption
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CardThumb
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.QuickAction
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SelectSheet
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.cardAccent
import com.example.solanceapp.ui.components.cardBrush
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.components.resolveCardGradient
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.rememberChartProgress
import com.example.solanceapp.ui.theme.sharedCard
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.DashboardCard
import com.example.solanceapp.utils.DashboardSummary
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.CardWithStats
import com.example.solanceapp.viewmodel.CardsUiState
import com.example.solanceapp.viewmodel.CardsViewModel
import com.example.solanceapp.viewmodel.RecentTx
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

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

    CompositionLocalProvider(LocalHideAmounts provides state.hideAmounts) {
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
                Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp), id = plan.undo)
        }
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
    // La última página del carrusel es para agregar otra tarjeta.
    val pagerState = rememberPagerState { cards.size + 1 }

    if (showAnalysis) ConsumptionSheet(
        summary = state.dashboard,
        onDismiss = { showAnalysis = false },
        onMovements = { showAnalysis = false; onNavigateToAllTransactions(false) },
        onCardClick = { showAnalysis = false; onCardClick(it) },
    )
    // El resplandor toma el color de la tarjeta que está al frente.
    val front = cards.getOrNull(pagerState.currentPage.coerceIn(0, cards.lastIndex))
    val colors = resolveCardGradient(front?.card?.customGradientId)
    val glow by animateColorAsState(colors.first(), tween(700), label = "glow")
    val glowEnd by animateColorAsState(colors.last(), tween(900), label = "glowEnd")
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    val list = rememberLazyListState()
    val cardById = remember(cards) { cards.associate { it.card.id to it.card } }
    val upcoming = remember(state.dashboard) { state.dashboard.upcomingPayments() }
    var showActive by rememberSaveable { mutableStateOf(false) }
    var weekDay by rememberSaveable { mutableStateOf<Long?>(null) }
    if (showActive) ActiveExpensesDialog(state.dashboard, cards, { showActive = false }, onViewTransactionDetail)

    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().aurora({ glow }, { glowEnd }, if (SolanceDesign.isDark) .36f else .26f) {
            ((pagerState.currentPage + pagerState.currentPageOffsetFraction) % 2f).let { if (it > 1f) 2f - it else it }
        },
        contentPadding = PaddingValues(
            top = insets.calculateTopPadding() + 8.dp,
            bottom = insets.calculateBottomPadding() + SolanceDesign.tabBarSpace,
        ),
    ) {
        item(key = "top") {
            HomeTopBar(state.userName, state.today, state.hideAmounts, onToggleAmounts,
                onSearch = { onNavigateToAllTransactions(true) }, onProfile = onNavigateToSettings)
        }
        item(key = "total") {
            TotalBalance(cards, Modifier.appear(0)) { onOpenAnalysis?.invoke() ?: run { showAnalysis = true } }
        }
        item(key = "cards") { CardPager(cards, state.sortOption, onSortChange, pagerState, onCardClick, onAddCardClick, Modifier.appear(1)) }
        item(key = "actions") {
            CompactText {
                Row(Modifier.appear(2).fillMaxWidth().padding(horizontal = 12.dp).padding(top = 18.dp)) {
                    QuickAction("Compra", SolIcons.Purchase, onAddTransactionClick, Modifier.weight(1f), solid = true)
                    // Con una sola tarjeta no hay nada que elegir; con varias, se elige dentro del formulario.
                    QuickAction("Pago", SolIcons.Payment, { onAddPaymentClick(cards.singleOrNull()?.card?.id ?: 0L) }, Modifier.weight(1f))
                    QuickAction("Suscripciones", SolIcons.Subscription, planActions.onOpenSubscriptions, Modifier.weight(1f))
                    QuickAction("Presupuestos", SolIcons.Budget, planActions.onOpenBudgets, Modifier.weight(1f))
                }
            }
        }
        if (plan.pending.isNotEmpty()) item(key = "review") {
            ReviewSection(plan.pending, Modifier.animateItem(), planActions.onOpenInbox, planActions.onReview, planActions.onSave)
        }
        if (plan.alerts.isNotEmpty()) item(key = "alerts") {
            AlertSection(plan.alerts, Modifier.animateItem(), "Vale la pena revisar", 20.dp, planActions.onAlert, planActions.onDismissAlert)
        }
        if (plan.advice.size > 1) item(key = "advice") {
            AdviceCard(plan.advice, Modifier.appear(3, list).padding(horizontal = 20.dp).padding(top = 24.dp), planActions.onBuyWith)
        }
        if (upcoming.isNotEmpty()) item(key = "upcoming") {
            Column(Modifier.appear(3, list).padding(horizontal = 20.dp).padding(top = 24.dp)) {
                SectionTitle("Próximos pagos", trailing = { TextLink("Ver meses", planActions.onOpenFuture) })
                RowGroup(upcoming, dividerStart = 60) { entry ->
                    PaymentDueRow(entry, state.today, { onCardClick(entry.card.id) }, { onAddPaymentClick(entry.card.id) })
                }
            }
        }
        activeExpenses(state.dashboard, cardById, list, onSeeAll = { showActive = true }, onTxClick = onViewTransactionDetail)
        if (state.recentTransactions.isNotEmpty()) weekSection(
            state.week, state.recentTransactions, state.today, weekDay, list, onSelect = { weekDay = it },
            onSeeAll = { onNavigateToAllTransactions(false) }, onTxClick = onViewTransactionDetail,
        )
    }
}

@Composable
private fun HomeTopBar(
    name: String,
    today: LocalDate,
    hidden: Boolean,
    onToggleAmounts: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
) {
    val firstName = name.substringBefore(' ')
    val date = remember(today) {
        FormatUtils.formatWeekdayDate(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
            .replaceFirstChar(Char::titlecase)
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.weight(1f).springTap(onClickLabel = "Abrir ajustes", onClick = onProfile),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (firstName.isNotEmpty()) Box(
                Modifier.size(44.dp).clip(CircleShape).background(LocalAccent.current),
                contentAlignment = Alignment.Center,
            ) {
                Text(firstName.take(1).uppercase(), Modifier.clearAndSetSemantics { },
                    color = SolanceDesign.onAccent, style = MaterialTheme.typography.titleLarge)
            }
            Column {
                Text(
                    if (firstName.isEmpty()) "Hola" else "Hola, $firstName",
                    color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(date, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
        Row(Modifier.clip(CircleShape).background(SolanceDesign.surfaceAlt)) {
            IconBtn(
                if (hidden) SolIcons.EyeOff else SolIcons.Eye,
                if (hidden) "Mostrar montos" else "Ocultar montos", onToggleAmounts, filled = false,
            )
            IconBtn(SolIcons.Search, "Buscar movimientos", onSearch, filled = false)
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TotalBalance(cards: List<CardWithStats>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val used = MoneyMath.sumMajor(cards.map { it.outstandingBalance })
    val limit = MoneyMath.sumMajor(cards.map { it.card.creditLimit })
    val available = MoneyMath.sumMajor(cards.map { it.availableCredit })
    val percent = if (limit > 0) formatPercent(used / limit * 100) else null
    Column(
        modifier.fillMaxWidth()
            .springTap(onClickLabel = "Ver análisis", onClick = onClick)
            .padding(horizontal = 20.dp).padding(top = 28.dp, bottom = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Saldo total · ${cards.size} ${if (cards.size == 1) "tarjeta" else "tarjetas"}",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall,
            )
            Icon(SolIcons.Next, null, Modifier.size(14.dp), tint = SolanceDesign.textDim)
        }
        MoneyDisplay(used, Modifier.padding(vertical = 4.dp))
        if (limit > 0) {
            UsageBar(cards, limit, Modifier.padding(top = 12.dp))
            FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("$percent del límite", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
                Text("${money(available)} disponible", color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** Cada tramo es lo usado por una tarjeta; el largo total de la barra es el límite sumado. */
@Composable
private fun UsageBar(cards: List<CardWithStats>, limit: Double, modifier: Modifier = Modifier) {
    val progress = rememberChartProgress(Unit)
    val segments = cards.filter { it.outstandingBalance > 0 }
        .map { cardAccent(it.card.customGradientId) to (it.outstandingBalance / limit).toFloat() }
    val track = SolanceDesign.surfaceAlt
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val gap = 2.dp.toPx()
        // Cada tarjeta se ve aunque deba poco; si juntas no caben, se encogen todas por igual.
        val widths = segments.map { (_, share) -> (size.width * share).coerceAtLeast(size.height) }
        val fit = (size.width / widths.sum().coerceAtLeast(1f)).coerceAtMost(1f) * progress.value
        var x = 0f
        segments.forEachIndexed { index, (color, _) ->
            val w = widths[index] * fit
            if (w > gap) drawRoundRect(color, Offset(x, 0f), Size(w - gap, size.height), CornerRadius(minOf(size.height, w - gap) / 2))
            x += w
        }
    }
}

@Composable
private fun CardPager(
    cards: List<CardWithStats>,
    sort: CardSortOption,
    onSortChange: (CardSortOption) -> Unit,
    pager: PagerState,
    onCardClick: (Long) -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSort by remember { mutableStateOf(false) }
    if (showSort) SelectSheet(
        title = "Ordenar tarjetas",
        items = CardSortOption.entries,
        selectedItem = sort,
        onItemSelected = onSortChange,
        onDismiss = { showSort = false },
        itemLabel = {
            when (it) {
                CardSortOption.ADDED -> "Como las agregaste"
                CardSortOption.ALPHABETICAL -> "Por nombre"
                CardSortOption.CUTOFF_DAY -> "Por día de corte"
                CardSortOption.PAYMENT_DAY -> "Por día de pago"
            }
        },
    )
    Column(modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp,
            key = { cards.getOrNull(it)?.card?.id ?: "add" },
        ) { page ->
            val card = cards.getOrNull(page)
            fun offset() = (pager.currentPage - page) + pager.currentPageOffsetFraction
            Box(
                Modifier.graphicsLayer {
                    val distance = abs(offset()).coerceAtMost(1f)
                    val scale = 1f - distance * 0.07f
                    scaleX = scale; scaleY = scale
                    alpha = 1f - distance * 0.25f
                }
            ) {
                if (card == null) AddCardPage(Modifier.fillMaxWidth().aspectRatio(1.586f), onAddCard)
                else CreditCardView(
                    card,
                    Modifier.sharedCard(card.card.id),
                    tilt = { Offset(offset().coerceIn(-1f, 1f), 0f) },
                    onClick = { onCardClick(card.card.id) },
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageDots(cards.size + 1, pager.currentPage)
            Spacer(Modifier.weight(1f).height(48.dp))
            if (cards.size > 1) IconBtn(SolIcons.Sort, "Ordenar tarjetas", { showSort = true }, filled = false,
                tint = SolanceDesign.textDim)
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    Row(Modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            val width by animateDpAsState(if (index == current) 22.dp else 7.dp, tween(SolMotion.MEDIUM), label = "dot")
            Box(
                Modifier.size(width, 7.dp).clip(CircleShape)
                    .background(if (index == current) accentInk else SolanceDesign.lineStrong),
            )
        }
    }
}

/** Tarjetas con algo por pagar, de la fecha más próxima a la más lejana. */
private fun DashboardSummary.upcomingPayments(): List<DashboardCard> = cards
    .filter { it.financials.nextStatement.amountToAvoidInterest > 0.0 }
    .sortedBy { it.financials.nextStatement.period.paymentDueDate }

@Composable
private fun EmptyHome(onAddCardClick: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(horizontal = 28.dp).padding(bottom = SolanceDesign.tabBarSpace),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.appear(0).size(width = 280.dp, height = 210.dp), contentAlignment = Alignment.Center) {
            listOf("gradient_galaxy" to -14f, "gradient_candy" to -4f, null to 8f).forEachIndexed { index, (gradient, angle) ->
                Box(
                    Modifier.offset(y = (index * 14 - 14).dp).rotate(angle).size(width = 210.dp, height = 132.dp)
                        .clip(RoundedCornerShape(20.dp)).background(cardBrush(gradient)),
                )
            }
        }
        Text("Solance", Modifier.appear(1).padding(top = 20.dp), color = SolanceDesign.text,
            style = MaterialTheme.typography.displaySmall)
        Text(
            "Agrega tu primera tarjeta para empezar.",
            Modifier.appear(2).padding(top = 8.dp, bottom = 28.dp),
            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
        )
        BigButton("Agregar tarjeta", onAddCardClick, Modifier.appear(3).fillMaxWidth(), icon = SolIcons.Add)
        TextButton(onClick = onOpenSettings, modifier = Modifier.appear(4).padding(top = 8.dp).heightIn(min = 48.dp)) {
            Text("Importar datos desde respaldo", color = accentInk, style = MaterialTheme.typography.labelLarge)
        }
    }
}
