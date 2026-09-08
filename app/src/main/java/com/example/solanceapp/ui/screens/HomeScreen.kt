package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.QuickAction
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolancePrimaryButton
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.data.preferences.CardSortOption
import com.example.solanceapp.viewmodel.CardWithStats
import com.example.solanceapp.viewmodel.CardsViewModel
import com.example.solanceapp.viewmodel.RecentTx
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreHoriz
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = SolanceDesign.bg,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                uiState.isLoading && uiState.cards.isEmpty() -> LoadingIndicator()
                uiState.error != null && uiState.cards.isEmpty() -> ErrorState(
                    message = uiState.error ?: "Error",
                    onRetry = { viewModel.refresh() },
                )
                uiState.cards.isEmpty() -> EmptyState(onAddCardClick = onAddCardClick, onOpenSettings = onNavigateToSettings)
                else -> HomeContent(
                    cards = uiState.cards,
                    recent = uiState.recentTransactions,
                    dashboard = uiState.dashboard,
                    sortOption = uiState.sortOption,
                    onSortChange = viewModel::setSortOption,
                    onCardClick = onCardClick,
                    onAddCardClick = onAddCardClick,
                    onAddTransactionClick = onAddTransactionClick,
                    onAddPaymentClick = onAddPaymentClick,
                    onNavigateToSettings = onNavigateToSettings,
                    onNavigateToAllTransactions = onNavigateToAllTransactions,
                    onViewTransactionDetail = onViewTransactionDetail,
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    cards: List<CardWithStats>,
    recent: List<RecentTx>,
    dashboard: com.example.solanceapp.utils.DashboardSummary,
    sortOption: CardSortOption,
    onSortChange: (CardSortOption) -> Unit,
    onCardClick: (Long) -> Unit,
    onAddCardClick: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onAddPaymentClick: (Long) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAllTransactions: (autoFocusSearch: Boolean) -> Unit,
    onViewTransactionDetail: (Long, Long) -> Unit,
) {
    var showConsumption by remember { mutableStateOf(false) }
    var showPaymentPicker by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize()) {
        if (showConsumption) {
            ConsumptionSheet(
                summary = dashboard,
                onDismiss = { showConsumption = false },
                onMovements = { showConsumption = false; onNavigateToAllTransactions(false) },
            )
        }
        if (showPaymentPicker) {
            CardPickerSheet(
                title = "¿Para qué tarjeta?",
                cards = cards,
                onDismiss = { showPaymentPicker = false },
                onPick = { id ->
                    showPaymentPicker = false
                    onAddPaymentClick(id)
                },
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp),
        ) {
            item { TopBar(onSearch = { onNavigateToAllTransactions(true) }, onSettings = onNavigateToSettings) }
            item { HeroBalance(cards = cards, onClick = { showConsumption = true }) }
            item {
                CardsCarousel(
                    cards = cards,
                    sortOption = sortOption,
                    onSortChange = onSortChange,
                    onCardClick = onCardClick,
                    onAddCardClick = onAddCardClick,
                )
            }
            item {
                QuickActionsRow(
                    onCompra = onAddTransactionClick,
                    onPago = {
                        if (cards.size == 1) {
                            onAddPaymentClick(cards.single().card.id)
                        } else {
                            showPaymentPicker = true
                        }
                    },
                    onAnalisis = { showConsumption = true },
                )
            }
            item {
                ActiveExpensesSection(dashboard, cards, onViewTransactionDetail)
            }
            if (recent.isNotEmpty()) {
                item {
                    RecentActivitySection(
                        recent = recent,
                        onSeeAll = { onNavigateToAllTransactions(false) },
                        onTxClick = onViewTransactionDetail,
                    )
                }
            }
        }

        // Bottom tab bar — glassy floating
        SolanceTabBar(
            active = "home",
            onChange = { tab ->
                when (tab) {
                    "tx" -> onNavigateToAllTransactions(false)
                    "settings" -> onNavigateToSettings()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 14.dp),
        )
    }
}

@Composable
internal fun ActiveExpensesSection(
    summary: com.example.solanceapp.utils.DashboardSummary,
    cards: List<CardWithStats>,
    onTxClick: (Long, Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        SectionTitle(text = "Gastos activos")
        Text("Compras con saldo pendiente · " + summary.active.size,
            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        if (summary.active.isEmpty()) {
            Text("No tienes compras pendientes.", color = SolanceDesign.textDim)
        } else {
            SolanceCardSurface {
                (if (expanded) summary.active else summary.active.take(4)).forEach { expense ->
                    val card = cards.firstOrNull { it.card.id == expense.transaction.cardId }?.card
                    Column(Modifier.fillMaxWidth()
                        .clickable { onTxClick(expense.transaction.cardId, expense.transaction.id) }
                        .padding(vertical = 12.dp)) {
                        Text(expense.transaction.description, color = SolanceDesign.text,
                            fontWeight = FontWeight.SemiBold)
                        Text(FormatUtils.formatCurrency(expense.remaining), color = LocalAccent.current,
                            fontFamily = SolMono, style = MaterialTheme.typography.titleLarge)
                        Text(listOfNotNull(card?.cardNickname,
                            if (expense.transaction.isInstallment) "Pendiente total · " + expense.transaction.installmentMonths + " MSI" else "Saldo pendiente").joinToString(" · "),
                            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (summary.active.size > 4) {
            Text(if (expanded) "Mostrar menos" else "Ver todos los gastos activos",
                color = LocalAccent.current,
                modifier = Modifier.clickable { expanded = !expanded }.padding(vertical = 12.dp))
        }
    }
}

@Composable
private fun RecentActivitySection(
    recent: List<RecentTx>,
    onSeeAll: () -> Unit,
    onTxClick: (cardId: Long, txId: Long) -> Unit,
) {
    val accent = LocalAccent.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow(text = "ACTIVIDAD RECIENTE")
            Spacer(Modifier.weight(1f))
            Text(
                text = "Ver todo →",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .springTap(onClick = onSeeAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        SolanceCardSurface {
            recent.forEachIndexed { i, r ->
                RecentTxRow(r = r, onClick = { onTxClick(r.card.id, r.transaction.id) })
                if (i < recent.size - 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(SolanceDesign.line),
                    )
                }
            }
        }
    }
}

@Composable
private fun SolanceCardSurface(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SolanceDesign.surface)
            .border(1.dp, SolanceDesign.line, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) { Column { content() } }
}

@Composable
private fun RecentTxRow(r: RecentTx, onClick: () -> Unit) {
    val accent = accentForCard(CardWithStats(r.card, 0.0, 0.0, 0f))
    com.example.solanceapp.ui.components.SolanceTxRow(
        description = r.transaction.description,
        category = r.transaction.category,
        dateMillis = r.transaction.date,
        amount = r.transaction.amount,
        cardAccent = accent,
        cardLast4 = r.card.lastFourDigits,
        categoryAccent = com.example.solanceapp.ui.components.categoryAccent(r.transaction.category),
        categoryIcon = com.example.solanceapp.ui.components.categoryIcon(r.transaction.category),
        remainingAmount = r.allocation.remainingAmount,
        isMsi = r.transaction.isInstallment,
        msiPaid = com.example.solanceapp.utils.InstallmentManager.fullyPaidMonths(
            r.transaction,
            r.allocation.totalPaid,
        ),
        msiMonths = r.transaction.installmentMonths,
        isPaid = r.allocation.remainingAmount <= 0.0,
        isReserved = r.transaction.markedAsPaid && r.allocation.remainingAmount > 0.0,
        onClick = onClick,
    )
}

@Composable
private fun SolanceTabBar(
    active: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    val tabs = listOf(
        Quad("home", "Tarjetas", Icons.Default.AddCard),
        Quad("tx", "Movimientos", Icons.Default.History),
        Quad("settings", "Más", Icons.Default.MoreHoriz),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(SolanceDesign.surface.copy(alpha = 0.92f))
            .border(1.dp, SolanceDesign.line, RoundedCornerShape(26.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEach { t ->
            val isActive = active == t.id
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isActive) accent else Color.Transparent)
                    .springTap { onChange(t.id) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = t.icon,
                    contentDescription = t.label,
                    tint = if (isActive) SolanceDesign.onAccent else SolanceDesign.textDim,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = t.label,
                    color = if (isActive) SolanceDesign.onAccent else SolanceDesign.textDim,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                )
            }
        }
    }
}

private data class Quad(val id: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
private fun TopBar(onSearch: () -> Unit, onSettings: () -> Unit) {
    val today = remember {
        SimpleDateFormat("EEE · dd MMM", Locale.forLanguageTag("es-MX"))
            .format(Date())
            .uppercase(Locale.forLanguageTag("es-MX"))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Eyebrow(text = today)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Hola",
                color = SolanceDesign.text,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
            )
        }
        IconBtn(icon = Icons.Default.Search, contentDescription = "Buscar", onClick = onSearch)
        Spacer(Modifier.width(8.dp))
        IconBtn(icon = Icons.Default.Settings, contentDescription = "Configuración", onClick = onSettings)
    }
}

@Composable
private fun HeroBalance(cards: List<CardWithStats>, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val totalUsed = MoneyMath.sumMajor(cards.map { it.outstandingBalance })
    val totalLimit = MoneyMath.sumMajor(cards.map { it.card.creditLimit })
    val totalAvail = MoneyMath.sumMajor(cards.map { it.availableCredit })
    val usagePct = if (totalLimit > 0) ((totalUsed / totalLimit) * 100).toInt() else 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClickLabel = "Ver estadísticas de consumo", onClick = onClick)
            .background(brush = SolanceDesign.heroBrush())
            .border(1.dp, SolanceDesign.line, RoundedCornerShape(28.dp))
            .padding(horizontal = 22.dp, vertical = 22.dp),
    ) {
        Column {
            Eyebrow(
                text = "SALDO TOTAL · ${cards.size} TARJETA${if (cards.size != 1) "S" else ""}",
                color = SolanceDesign.textDim,
            )
            Spacer(Modifier.height(10.dp))
            MoneyDisplay(amount = totalUsed)
            Spacer(Modifier.height(14.dp))

            // Stacked bar by card accent
            StackedBar(cards = cards)

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Eyebrow(text = "USADO", color = SolanceDesign.textFaint)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$usagePct%",
                        color = SolanceDesign.text,
                        fontFamily = SolMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Eyebrow(text = "DISPONIBLE", color = SolanceDesign.textFaint)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$" + formatCompact(totalAvail),
                        color = accent,
                        fontFamily = SolMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun StackedBar(cards: List<CardWithStats>) {
    val total = MoneyMath.sumMajor(cards.map { it.outstandingBalance })
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(Color.White.copy(alpha = 0.05f)),
    ) {
        cards.forEachIndexed { i, c ->
            val frac = if (total > 0) (c.outstandingBalance / total).toFloat() else 1f / cards.size
            if (frac <= 0f) return@forEachIndexed
            val accent = accentForCard(c)
            Box(
                modifier = Modifier
                    .weight(frac)
                    .height(8.dp)
                    .background(accent),
            )
            if (i < cards.size - 1) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(8.dp)
                        .background(SolanceDesign.bg),
                )
            }
        }
    }
}

@Composable
private fun CardsCarousel(
    cards: List<CardWithStats>,
    sortOption: CardSortOption,
    onSortChange: (CardSortOption) -> Unit,
    onCardClick: (Long) -> Unit,
    onAddCardClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
        SectionTitle(
            text = "TARJETAS",
            modifier = Modifier.padding(horizontal = 20.dp),
            trailing = { SortChip(current = sortOption, onChange = onSortChange) },
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = cards, key = { it.card.id }) { c ->
                Box(modifier = Modifier.width(320.dp)) {
                    CreditCardView(
                        cardWithStats = c,
                        onClick = { onCardClick(c.card.id) },
                    )
                }
            }
            item {
                AddCardTile(onClick = onAddCardClick)
            }
        }
    }
}

@Composable
private fun AddCardTile(onClick: () -> Unit) {
    val accent = LocalAccent.current
    Column(
        modifier = Modifier
            .width(320.dp)
            .aspectRatio(1.65f)
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.5.dp,
                color = SolanceDesign.lineStrong,
                shape = RoundedCornerShape(24.dp),
            )
            .springTap(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Add, null, tint = SolanceDesign.onAccent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Agregar tarjeta",
            color = SolanceDesign.textDim,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun QuickActionsRow(
    onCompra: () -> Unit,
    onPago: () -> Unit,
    onAnalisis: () -> Unit,
) {
    val accent = LocalAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickAction(
            label = "Compra",
            icon = Icons.Default.Add,
            color = accent,
            onClick = onCompra,
            modifier = Modifier.weight(1f),
            solid = true,
        )
        QuickAction(
            label = "Pago",
            icon = Icons.Default.AddCard,
            color = accent,
            onClick = onPago,
            modifier = Modifier.weight(1f),
        )
        QuickAction(
            label = "Análisis",
            icon = Icons.Default.PieChart,
            color = accent,
            onClick = onAnalisis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EmptyState(onAddCardClick: () -> Unit, onOpenSettings: () -> Unit) {
    val accent = LocalAccent.current
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(RoundedCornerShape(40.dp))
                .background(accent.copy(alpha = 0.1f))
                .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(40.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "S",
                color = accent,
                fontSize = 64.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3).sp,
            )
        }
        Spacer(Modifier.height(28.dp))
        Eyebrow(text = "BIENVENIDO")
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Solance",
            color = SolanceDesign.text,
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.sp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Agrega tu primera tarjeta para empezar.",
            color = SolanceDesign.textDim,
            fontSize = 15.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        BigButton(
            text = "Agregar tarjeta",
            onClick = onAddCardClick,
            icon = Icons.Default.Add,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        androidx.compose.material3.TextButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Importar datos desde respaldo",
                color = LocalAccent.current,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Eyebrow(text = "ERROR", color = SolanceDesign.danger)
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            color = SolanceDesign.textDim,
            fontSize = 14.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        BigButton(text = "Reintentar", onClick = onRetry)
    }
}

private fun accentForCard(c: CardWithStats): Color {
    val id = c.card.customGradientId
    val palette = listOf(
        SolanceDesign.lime,
        SolanceDesign.magenta,
        SolanceDesign.cyan,
        SolanceDesign.amber,
        SolanceDesign.emerald,
    )
    val idx = id?.hashCode()?.let { kotlin.math.abs(it) % palette.size } ?: ((c.card.id % palette.size).toInt())
    return palette[idx]
}

private fun formatCompact(n: Double): String {
    val abs = kotlin.math.abs(n)
    return when {
        abs >= 1_000_000 -> "%.1fM".format(abs / 1_000_000)
        abs >= 1_000 -> "%.1fk".format(abs / 1_000)
        else -> abs.toInt().toString()
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortChip(current: CardSortOption, onChange: (CardSortOption) -> Unit) {
    val accent = LocalAccent.current
    var open by remember { mutableStateOf(false) }
    val label = when (current) {
        CardSortOption.ADDED -> "Agregadas"
        CardSortOption.ALPHABETICAL -> "A-Z"
        CardSortOption.CUTOFF_DAY -> "Corte"
        CardSortOption.PAYMENT_DAY -> "Pago"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
            .springTap(onClick = { open = true })
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            Icons.Default.SortByAlpha,
            contentDescription = "Ordenar",
            tint = accent,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            color = accent,
            fontSize = 11.sp,
            fontFamily = SolMono,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
        )
    }
    if (open) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = sheetState,
            containerColor = SolanceDesign.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
            ) {
                Text(
                    text = "Ordenar tarjetas por",
                    color = SolanceDesign.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                listOf(
                    CardSortOption.ADDED to "Orden agregadas",
                    CardSortOption.ALPHABETICAL to "Alfabético (A-Z)",
                    CardSortOption.CUTOFF_DAY to "Día de corte",
                    CardSortOption.PAYMENT_DAY to "Día de pago",
                ).forEach { (opt, txt) ->
                    val isSel = opt == current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .springTap(onClick = {
                                open = false
                                onChange(opt)
                            })
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = txt,
                            color = if (isSel) accent else SolanceDesign.text,
                            fontSize = 15.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSel) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardPickerSheet(
    title: String,
    cards: List<CardWithStats>,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SolanceDesign.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = title,
                color = SolanceDesign.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
            ) {
                items(items = cards, key = { it.card.id }) { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .springTap(onClick = { onPick(c.card.id) })
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(brush = cardSwatchBrush(c.card.customGradientId)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = c.card.cardNickname,
                                color = SolanceDesign.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "•••• " + c.card.lastFourDigits,
                                color = SolanceDesign.textDim,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = com.example.solanceapp.utils.FormatUtils.formatCurrency(c.outstandingBalance),
                            color = SolanceDesign.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun cardSwatchBrush(customGradientId: String?): androidx.compose.ui.graphics.Brush {
    val g = customGradientId?.let { id ->
        com.example.solanceapp.data.model.CardColorPalette.gradients.firstOrNull { it.id == id }
    } ?: com.example.solanceapp.data.model.CardColorPalette.gradients.first()
    return androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(
            androidx.compose.ui.graphics.Color(g.primaryColor),
            androidx.compose.ui.graphics.Color(g.secondaryColor),
        )
    )
}
