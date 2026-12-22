package com.example.solanceapp.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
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
) {
    val state by viewModel.uiState.collectAsState()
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
                        icon = Icons.Default.CloudOff,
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
                )
            }
        }
    }
}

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
) {
    val cards = state.cards
    var showAnalysis by rememberSaveable { mutableStateOf(false) }
    var showPaymentPicker by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState { cards.size }

    if (showAnalysis) ConsumptionSheet(
        summary = state.dashboard,
        onDismiss = { showAnalysis = false },
        onMovements = { showAnalysis = false; onNavigateToAllTransactions(false) },
        onCardClick = { showAnalysis = false; onCardClick(it) },
    )
    if (showPaymentPicker) SelectSheet(
        title = "¿Qué tarjeta vas a pagar?",
        items = cards,
        selectedItem = null,
        onItemSelected = { onAddPaymentClick(it.card.id) },
        onDismiss = { showPaymentPicker = false },
        itemLabel = { it.card.cardNickname },
        itemDetail = { "${it.card.bankType.getDisplayName()} · ${it.card.lastFourDigits}" },
        leading = { CardThumb(it.card.customGradientId) },
    )

    // El resplandor toma el color de la tarjeta que está al frente.
    val front = cards.getOrNull(pagerState.currentPage.coerceIn(0, cards.lastIndex))
    val glow by animateColorAsState(
        resolveCardGradient(front?.card?.customGradientId).first(), tween(600), label = "glow",
    )
    val glowAlpha = if (SolanceDesign.isDark) 0.20f else 0.16f
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    LazyColumn(
        modifier = Modifier.fillMaxSize().drawBehind {
            drawRect(
                Brush.radialGradient(
                    0f to glow.copy(alpha = glowAlpha),
                    1f to Color.Transparent,
                    center = Offset(size.width * 0.5f, 0f),
                    radius = size.width * 1.05f,
                ),
                size = Size(size.width, size.width * 1.05f),
            )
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
        item(key = "cards") { CardPager(cards, state.sortOption, onSortChange, pagerState, onCardClick, Modifier.appear(1)) }
        item(key = "actions") {
            Row(
                Modifier.appear(2).fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickAction("Compra", Icons.Default.Add, onAddTransactionClick, Modifier.weight(1f), solid = true)
                QuickAction(
                    "Pago", Icons.Default.Payments,
                    onClick = {
                        cards.singleOrNull()?.let { onAddPaymentClick(it.card.id) } ?: run { showPaymentPicker = true }
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickAction("Tarjeta", Icons.Default.AddCard, onAddCardClick, Modifier.weight(1f))
            }
        }
        val upcoming = state.dashboard.upcomingPayments()
        if (upcoming.isNotEmpty()) item(key = "upcoming") {
            UpcomingPayments(upcoming, state.today, onAddPaymentClick, Modifier.appear(3))
        }
        item(key = "active") {
            Box(Modifier.appear(4)) { ActiveExpensesSection(state.dashboard, cards, onViewTransactionDetail) }
        }
        if (state.recentTransactions.isNotEmpty()) item(key = "recent") {
            RecentActivity(state.recentTransactions, Modifier.appear(5),
                onSeeAll = { onNavigateToAllTransactions(false) }, onTxClick = onViewTransactionDetail)
        }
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
                if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                if (hidden) "Mostrar montos" else "Ocultar montos", onToggleAmounts, filled = false,
            )
            IconBtn(Icons.Default.Search, "Buscar movimientos", onSearch, filled = false)
        }
    }
}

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
        Text(
            "Saldo total · ${cards.size} ${if (cards.size == 1) "tarjeta" else "tarjetas"}",
            color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall,
        )
        MoneyDisplay(used, Modifier.padding(vertical = 4.dp))
        if (limit > 0) {
            UsageBar(cards, limit, Modifier.padding(top = 12.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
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
    val scale = 1f / segments.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(1f)
    val track = SolanceDesign.surfaceAlt
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val gap = 2.dp.toPx()
        var x = 0f
        segments.forEach { (color, share) ->
            val w = (size.width * share * scale * progress.value).coerceAtLeast(size.height)
            drawRoundRect(color, Offset(x, 0f), Size(w - gap, size.height), r)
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
            key = { cards[it].card.id },
        ) { page ->
            val card = cards[page]
            fun offset() = (pager.currentPage - page) + pager.currentPageOffsetFraction
            Box(
                Modifier.graphicsLayer {
                    val distance = abs(offset()).coerceAtMost(1f)
                    val scale = 1f - distance * 0.07f
                    scaleX = scale; scaleY = scale
                    alpha = 1f - distance * 0.25f
                }
            ) {
                CreditCardView(
                    card,
                    Modifier.sharedCard(card.card.id),
                    tilt = { Offset(offset().coerceIn(-1f, 1f), 0f) },
                    onClick = { onCardClick(card.card.id) },
                )
            }
        }
        if (cards.size > 1) Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageDots(cards.size, pager.currentPage)
            Spacer(Modifier.weight(1f))
            IconBtn(Icons.AutoMirrored.Filled.Sort, "Ordenar tarjetas", { showSort = true }, filled = false,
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
private fun UpcomingPayments(
    payments: List<DashboardCard>,
    today: LocalDate,
    onPay: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 20.dp).padding(top = 24.dp)) {
        SectionTitle("Próximos pagos")
        SolSurface(padded = false, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                payments.forEachIndexed { index, entry ->
                    if (index > 0) SolDivider(Modifier.padding(start = 60.dp))
                    UpcomingPaymentRow(entry, today) { onPay(entry.card.id) }
                }
            }
        }
    }
}

@Composable
private fun UpcomingPaymentRow(entry: DashboardCard, today: LocalDate, onPay: () -> Unit) {
    val statement = entry.financials.nextStatement
    val days = FormatUtils.daysUntil(statement.period.paymentDueDate, today)
    val urgent = days <= 3
    Row(
        Modifier.fillMaxWidth().springTap(onClickLabel = "Registrar pago", onClick = onPay)
            .heightIn(min = 76.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CardThumb(entry.card.customGradientId)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(entry.card.cardNickname, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (urgent) Icon(Icons.Default.Warning, null, Modifier.size(14.dp), tint = SolanceDesign.warning)
                Text(
                    "${FormatUtils.relativeDays(days).replaceFirstChar(Char::titlecase)} · ${FormatUtils.formatDayMonth(statement.period.paymentDueDate)}",
                    color = if (urgent) SolanceDesign.warning else SolanceDesign.textDim,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(money(statement.amountToAvoidInterest), color = SolanceDesign.text,
                style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(if (statement.isClosed) "Corte cerrado" else "Estimado", color = SolanceDesign.textDim,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun RecentActivity(
    recent: List<RecentTx>,
    modifier: Modifier = Modifier,
    onSeeAll: () -> Unit,
    onTxClick: (Long, Long) -> Unit,
) {
    Column(modifier.padding(horizontal = 20.dp).padding(top = 24.dp)) {
        SectionTitle("Actividad reciente", trailing = { TextLink("Ver todo", onSeeAll) })
        SolSurface(padded = false, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                recent.forEachIndexed { index, item ->
                    if (index > 0) SolDivider(Modifier.padding(start = 58.dp))
                    val tx = item.transaction
                    SolanceTxRow(
                        description = tx.description,
                        category = tx.category,
                        dateMillis = tx.date,
                        amount = tx.amount,
                        cardAccent = cardAccent(item.card.customGradientId),
                        cardLast4 = item.card.lastFourDigits,
                        remainingAmount = item.allocation.remainingAmount,
                        isMsi = tx.isInstallment,
                        msiPaid = InstallmentManager.fullyPaidMonths(tx, item.allocation.totalPaid),
                        msiMonths = tx.installmentMonths,
                        isPaid = item.allocation.remainingAmount <= 0.0,
                        isReserved = tx.markedAsPaid && item.allocation.remainingAmount > 0.0,
                        onClick = { onTxClick(item.card.id, tx.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHome(onAddCardClick: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 28.dp).padding(bottom = SolanceDesign.tabBarSpace),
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
        BigButton("Agregar tarjeta", onAddCardClick, Modifier.appear(3).fillMaxWidth(), icon = Icons.Default.Add)
        TextButton(onClick = onOpenSettings, modifier = Modifier.appear(4).padding(top = 8.dp).heightIn(min = 48.dp)) {
            Text("Importar datos desde respaldo", color = accentInk, style = MaterialTheme.typography.labelLarge)
        }
    }
}
