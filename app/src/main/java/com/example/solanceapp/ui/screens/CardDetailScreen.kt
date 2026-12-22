package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.formatPercent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCardOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.ChipGroup
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.ui.components.Donut
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.StatBlock
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.cardAccent
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.rememberDeviceTilt
import com.example.solanceapp.ui.theme.sharedCard
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.CardDetailUiState
import com.example.solanceapp.viewmodel.CardDetailViewModel
import com.example.solanceapp.viewmodel.CardWithStats
import com.example.solanceapp.viewmodel.PaymentStatusFilter
import com.example.solanceapp.viewmodel.TransactionFilters
import com.example.solanceapp.viewmodel.TransactionSortOption
import com.example.solanceapp.viewmodel.TransactionWithPayments

@Composable
fun CardDetailScreen(
    viewModel: CardDetailViewModel,
    onNavigateBack: () -> Unit,
    onAddTransaction: (Long) -> Unit,
    onAddPayment: (Long) -> Unit,
    onViewPayments: (Long, Long, Long) -> Unit,
    onEditCard: (Long) -> Unit = {},
    onViewTransactionDetail: (Long, Long) -> Unit = { _, _ -> },
) {
    val state by viewModel.uiState.collectAsState()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    // Se sale solo cuando la tarjeta ya se eliminó; si falla, la pantalla sigue y explica por qué.
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onNavigateBack() }

    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).statusBarsPadding()) {
        val card = state.card
        when {
            card != null -> {
                SolTopBar(card.cardNickname, onNavigateBack,
                    subtitle = "${card.bankType.getDisplayName()} · ${card.lastFourDigits}") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconBtn(Icons.Outlined.Edit, "Editar tarjeta", { onEditCard(card.id) })
                        IconBtn(Icons.Outlined.Delete, "Eliminar tarjeta", { confirmDelete = true })
                    }
                }
                CardDetailContent(card, state, viewModel::updateFilters, { showFilters = true },
                    onAddTransaction, onAddPayment, onViewPayments, onViewTransactionDetail)
            }
            state.isLoading || state.isDeleting || state.isDeleted -> LoadingIndicator()
            else -> {
                SolTopBar("Tarjeta", onNavigateBack)
                MessageState("No encontramos esta tarjeta", state.error ?: "Es posible que la hayas eliminado.",
                    icon = Icons.Default.CreditCardOff, actionLabel = "Volver al inicio", onAction = onNavigateBack)
            }
        }
    }

    if (confirmDelete) ConfirmDialog(
        title = "¿Eliminar esta tarjeta?",
        message = "También se borrarán sus compras, pagos y recordatorios. No se puede deshacer.",
        confirmLabel = "Eliminar",
        destructive = true,
        onConfirm = { confirmDelete = false; state.card?.let(viewModel::deleteCard) },
        onDismiss = { confirmDelete = false },
    )
    if (state.card != null) state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
    if (showFilters) CardFilterSheet(state, { viewModel.updateFilters(it); showFilters = false }, { showFilters = false })
}

@Composable
private fun CardDetailContent(
    card: CreditCard,
    state: CardDetailUiState,
    onFilters: (TransactionFilters) -> Unit,
    onOpenFilters: () -> Unit,
    onAddTransaction: (Long) -> Unit,
    onAddPayment: (Long) -> Unit,
    onViewPayments: (Long, Long, Long) -> Unit,
    onTxClick: (Long, Long) -> Unit,
) {
    val tilt = rememberDeviceTilt()
    val accent = cardAccent(card.customGradientId)
    val gutter = Modifier.padding(horizontal = 20.dp)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp)) {
        item(key = "card") {
            CreditCardView(
                CardWithStats(card, state.outstandingBalance, state.availableCredit, state.usagePercentage,
                    state.creditBalance, state.overLimitAmount),
                gutter.sharedCard(card.id),
                tilt = { tilt.value },
            )
        }
        item(key = "actions") {
            Row(gutter.appear(0).padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("Compra", { onAddTransaction(card.id) }, Modifier.weight(1f), icon = Icons.Default.Add)
                BigButton("Pago", { onAddPayment(card.id) }, Modifier.weight(1f), icon = Icons.Default.Payments, outlined = true)
            }
        }
        item(key = "statement") { StatementPanel(state, gutter.appear(1).padding(top = 16.dp)) }
        item(key = "dates") {
            Row(gutter.appear(2).padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DateTile("Próximo corte", card.cutoffDay, state.nextCutoffDate, Modifier.weight(1f).fillMaxHeight())
                DateTile("Fecha de pago", card.paymentDueDay, state.nextPaymentDate, Modifier.weight(1f).fillMaxHeight(), warn = state.currentPeriodBalance > 0)
            }
        }
        item(key = "credit") { CreditPanel(card, state, gutter.appear(3).padding(top = 12.dp)) }
        item(key = "cycle") {
            SolSurface(gutter.appear(4).padding(top = 12.dp).fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Ciclo abierto", color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
                    Row {
                        StatBlock("Cargos", money(state.currentPeriodPurchases), Modifier.weight(1f))
                        StatBlock("Pagos", money(state.currentPeriodPayments), Modifier.weight(1f))
                    }
                    state.openCyclePeriod?.let { period ->
                        TextLink("Ver historial de pagos", { onViewPayments(card.id, period.startDate, period.endDate) },
                            Modifier.align(Alignment.End))
                    }
                }
            }
        }
        item(key = "tx-header") {
            val onlyPending = state.filters.paymentStatus == PaymentStatusFilter.NOT_PAID
            val refined = state.filters.copy(paymentStatus = PaymentStatusFilter.ALL) != TransactionFilters()
            SectionTitle("Compras · ${state.filteredTransactionDetails.size}", gutter.padding(top = 24.dp, bottom = 8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SolChip("Pendientes", onlyPending, {
                        onFilters(state.filters.copy(
                            paymentStatus = if (onlyPending) PaymentStatusFilter.ALL else PaymentStatusFilter.NOT_PAID))
                    })
                    IconBtn(Icons.Default.Tune, "Filtros", onOpenFilters, active = refined)
                }
            }
        }
        val transactions = state.filteredTransactionDetails
        if (transactions.isEmpty()) item(key = "tx-empty") {
            Text(
                if (state.transactionDetails.isEmpty()) "Aún no hay compras en esta tarjeta."
                else "Ninguna compra coincide con estos filtros.",
                gutter.padding(vertical = 12.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium,
            )
        }
        itemsIndexed(transactions, key = { _, it -> it.transaction.id }) { index, detail ->
            Column(
                Modifier.animateItem().then(gutter).clip(groupShape(index == 0, index == transactions.lastIndex))
                    .background(SolanceDesign.surface).padding(horizontal = 16.dp),
            ) {
                if (index > 0) SolDivider(Modifier.padding(start = 58.dp))
                TransactionItem(detail, card, accent) { onTxClick(card.id, detail.transaction.id) }
            }
        }
        item { Box(Modifier.navigationBarsPadding()) }
    }
}

@Composable
private fun TransactionItem(
    detail: TransactionWithPayments,
    card: CreditCard,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    val tx = detail.transaction
    val paid = detail.remainingAmount <= 0.0
    SolanceTxRow(
        description = tx.description, category = tx.category, dateMillis = tx.date, amount = tx.amount,
        cardAccent = accent, cardLast4 = card.lastFourDigits,
        remainingAmount = detail.remainingAmount,
        isMsi = tx.isInstallment, msiPaid = detail.paidInstallments, msiMonths = tx.installmentMonths,
        isPaid = paid, isReserved = tx.markedAsPaid && !paid, showCard = false,
        onClick = onClick,
    )
    if (tx.notes.isNotBlank()) Text(
        tx.notes, Modifier.padding(start = 58.dp, bottom = 12.dp), color = SolanceDesign.textDim,
        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun StatementPanel(state: CardDetailUiState, modifier: Modifier) {
    val period = state.currentPeriod
    SolSurface(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (state.statementIsClosed) "Para no generar intereses" else "Pago estimado de este corte",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
            MoneyDisplay(state.currentPeriodBalance, integerSize = 38.sp, decimalSize = 19.sp)
            if (period != null) {
                SolDivider(Modifier.padding(vertical = 4.dp))
                MetricLine(if (state.statementIsClosed) "Cerró el" else "Cierra el", FormatUtils.formatDayMonthYear(period.endDate))
                MetricLine("Paga antes del", FormatUtils.formatDayMonthYear(period.paymentDueDate))
            }
            if (state.statementIsClosed && state.statementPaymentsAfterClose > 0.0) {
                MetricLine("Saldo al corte", money(state.statementClosingBalance))
                MetricLine("Pagado después del corte", money(state.statementPaymentsAfterClose), valueColor = SolanceDesign.positive)
            }
        }
    }
}

@Composable
private fun DateTile(label: String, day: Int, next: Long?, modifier: Modifier, warn: Boolean = false) {
    val days = next?.let { FormatUtils.daysUntil(it) }
    val urgent = warn && days != null && days <= 3
    SolSurface(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = SolanceDesign.textDim, style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (urgent) Icon(Icons.Default.Warning, null, Modifier.size(18.dp), tint = SolanceDesign.warning)
                Text(
                    days?.let { FormatUtils.relativeDays(it).replaceFirstChar(Char::titlecase) } ?: "Día $day",
                    color = if (urgent) SolanceDesign.warning else SolanceDesign.text,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Text(next?.let(FormatUtils::formatDayMonth) ?: "de cada mes", color = SolanceDesign.textDim,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CreditPanel(card: CreditCard, state: CardDetailUiState, modifier: Modifier) {
    val hasLimit = card.creditLimit > 0
    val usage = state.usagePercentage
    SolSurface(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Donut(
                if (hasLimit) usage / 100f else 0f, Modifier.size(96.dp),
                color = when {
                    usage > 70f -> SolanceDesign.danger
                    usage > 30f -> SolanceDesign.warning
                    else -> accentInk
                },
            ) {
                Text(if (hasLimit) formatPercent(usage.toDouble()) else "—", color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasLimit) {
                    Text("Crédito disponible", color = SolanceDesign.textDim, style = MaterialTheme.typography.labelMedium)
                    Text(money(state.availableCredit), color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    when {
                        !hasLimit -> "Registra el límite de tu tarjeta para ver cuánto crédito te queda."
                        state.overLimitAmount > 0.0 -> "Te pasaste del límite por ${money(state.overLimitAmount)}."
                        state.creditBalance > 0.0 -> "Tienes ${money(state.creditBalance)} a favor."
                        usage > 70f -> "Uso alto. Pagar antes del corte ayuda a bajarlo."
                        usage > 30f -> "Uso moderado. Lo ideal es quedar debajo del 30%."
                        else -> "Vas bien: usas menos del 30% de tu límite."
                    },
                    color = if (state.overLimitAmount > 0.0) SolanceDesign.danger else SolanceDesign.textDim,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun CardFilterSheet(state: CardDetailUiState, onApply: (TransactionFilters) -> Unit, onDismiss: () -> Unit) {
    var draft by remember { mutableStateOf(state.filters) }
    SolSheet("Filtrar compras", onDismiss) {
        ChipGroup("Estado") {
            listOf(
                PaymentStatusFilter.ALL to "Todas",
                PaymentStatusFilter.NOT_PAID to "Pendientes",
                PaymentStatusFilter.FULLY_PAID to "Pagadas",
                PaymentStatusFilter.MARKED_AS_PAID to "Apartadas",
            ).forEach { (status, label) ->
                SolChip(label, draft.paymentStatus == status, { draft = draft.copy(paymentStatus = status) })
            }
        }
        if (state.availableCategories.isNotEmpty()) ChipGroup("Categoría") {
            SolChip("Todas", draft.selectedCategory == null, { draft = draft.copy(selectedCategory = null) })
            state.availableCategories.forEach { category ->
                SolChip(category, draft.selectedCategory == category, { draft = draft.copy(selectedCategory = category) },
                    icon = categoryIcon(category))
            }
        }
        if (state.availablePeriods.isNotEmpty()) ChipGroup("Período") {
            SolChip("Todos", draft.selectedPeriod == null, { draft = draft.copy(selectedPeriod = null) })
            state.availablePeriods.take(6).forEach { period: BillingPeriod ->
                SolChip(period.periodName, draft.selectedPeriod?.startDate == period.startDate,
                    { draft = draft.copy(selectedPeriod = period) })
            }
        }
        ChipGroup("Ordenar por") {
            listOf(
                TransactionSortOption.DATE_DESC to "Más recientes",
                TransactionSortOption.DATE_ASC to "Más antiguas",
                TransactionSortOption.AMOUNT_DESC to "Monto mayor",
                TransactionSortOption.AMOUNT_ASC to "Monto menor",
                TransactionSortOption.ALPHA_ASC to "A-Z",
                TransactionSortOption.ALPHA_DESC to "Z-A",
            ).forEach { (option, label) ->
                SolChip(label, draft.sortOption == option, { draft = draft.copy(sortOption = option) })
            }
        }
        BigButton("Aplicar filtros", { onApply(draft) }, Modifier.fillMaxWidth())
    }
}
