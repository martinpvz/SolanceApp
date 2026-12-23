package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.theme.AmountStyle
import com.example.solanceapp.ui.theme.onAction
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.components.fieldAndSheet
import com.example.solanceapp.ui.components.cardTone
import com.example.solanceapp.ui.components.SlabShape
import com.example.solanceapp.ui.components.CardTone
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.ExpenseSwipe
import com.example.solanceapp.ui.components.FlippableCreditCard
import com.example.solanceapp.ui.components.ProgressBar
import com.example.solanceapp.ui.components.SolIcons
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.solanceapp.ui.components.cardDot
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.FeeWaiver
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.CardDetailUiState
import com.example.solanceapp.viewmodel.CardDetailViewModel
import com.example.solanceapp.viewmodel.CardWithStats
import com.example.solanceapp.viewmodel.PaymentStatusFilter
import com.example.solanceapp.viewmodel.TransactionFilters
import com.example.solanceapp.viewmodel.TransactionSortOption
import com.example.solanceapp.viewmodel.TransactionWithPayments
import java.time.format.DateTimeFormatter

@Composable
fun CardDetailScreen(
    viewModel: CardDetailViewModel,
    onNavigateBack: () -> Unit,
    onAddTransaction: (Long) -> Unit,
    onAddPayment: (Long) -> Unit,
    onViewPayments: (Long, Long, Long) -> Unit,
    onEditCard: (Long) -> Unit = {},
    onViewTransactionDetail: (Long, Long) -> Unit = { _, _ -> },
    onReviewStatement: (Long) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    // Se sale solo cuando la tarjeta ya se eliminó; si falla, la pantalla sigue y explica por qué.
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onNavigateBack() }

    val tone = state.card?.let { cardTone(it) }
    if (tone != null) StatusBarOver(tone.fill)
    Column(Modifier.fillMaxSize().background(tone?.fill ?: SolanceDesign.bg).screenInsets()) {
        val card = state.card
        when {
            card != null && tone != null -> {
                SolTopBar(card.cardNickname, onNavigateBack, ink = tone.ink) {
                    Row {
                        IconBtn(SolIcons.Edit, "Editar tarjeta", { onEditCard(card.id) }, filled = false, tint = tone.ink)
                        IconBtn(SolIcons.Delete, "Eliminar tarjeta", { confirmDelete = true }, filled = false, tint = tone.ink)
                    }
                }
                CardDetailContent(card, tone, state, viewModel::updateFilters, { showFilters = true },
                    onAddTransaction, onAddPayment, onViewPayments, onViewTransactionDetail, onReviewStatement)
            }
            state.isLoading || state.isDeleting || state.isDeleted -> LoadingIndicator()
            else -> {
                SolTopBar("Tarjeta", onNavigateBack)
                MessageState("No encontramos esta tarjeta", state.error ?: "Es posible que la hayas eliminado.",
                    icon = SolIcons.Card, actionLabel = "Volver al inicio", onAction = onNavigateBack)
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
    tone: CardTone,
    state: CardDetailUiState,
    onFilters: (TransactionFilters) -> Unit,
    onOpenFilters: () -> Unit,
    onAddTransaction: (Long) -> Unit,
    onAddPayment: (Long) -> Unit,
    onViewPayments: (Long, Long, Long) -> Unit,
    onTxClick: (Long, Long) -> Unit,
    onReviewStatement: (Long) -> Unit,
) {
    val accent = cardDot(card)
    val gutter = Modifier.padding(horizontal = 20.dp)
    val list = rememberLazyListState()
    var seeAll by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().fieldAndSheet(list, 3, tone.fill, SolanceDesign.bg), list, contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)) {
        item(key = "card") {
            FlippableCreditCard(
                CardWithStats(card, state.outstandingBalance, state.availableCredit, state.usagePercentage,
                    state.creditBalance, state.overLimitAmount),
                // Sombra dura, del mismo color: la tarjeta flota sin gris encima del color.
                Modifier.padding(horizontal = 26.dp).drawBehind { drawRoundRect(tone.ink.copy(alpha = .14f), Offset(0f, 12.dp.toPx()), size, CornerRadius(30.dp.toPx())) },
            )
        }
        item(key = "balance") {
            val credit = state.creditBalance > 0
            Column(Modifier.padding(horizontal = 24.dp).padding(top = 34.dp)) {
                Text(if (credit) "Tienes a tu favor" else "Debes en esta tarjeta", color = tone.ink, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
                MoneyDisplay(if (credit) state.creditBalance else state.outstandingBalance, Modifier.padding(top = 4.dp), size = 156.sp, color = tone.ink)
            }
        }
        item(key = "actions") {
            Row(Modifier.padding(horizontal = 24.dp).padding(top = 14.dp, bottom = 26.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("Pagar", { onAddPayment(card.id) }, Modifier.weight(1f), color = tone.ink, ink = tone.fill)
                BigButton("Agregar compra", { onAddTransaction(card.id) }, Modifier.weight(1.15f), ink = tone.ink, outlined = true)
            }
        }
        item(key = "tx-header") {
            val onlyPending = state.filters.paymentStatus == PaymentStatusFilter.NOT_PAID
            val refined = state.filters.copy(paymentStatus = PaymentStatusFilter.ALL) != TransactionFilters()
            SheetTop(tone.fill) { SectionTitle("Lo que compraste", gutter.padding(top = 20.dp, bottom = 8.dp), oneLine = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SolChip("Pendientes", onlyPending, {
                        onFilters(state.filters.copy(
                            paymentStatus = if (onlyPending) PaymentStatusFilter.ALL else PaymentStatusFilter.NOT_PAID))
                    })
                    IconBtn(SolIcons.Filter, "Filtros", onOpenFilters, active = refined)
                }
            } }
        }
        val found = state.filteredTransactionDetails
        val transactions = if (seeAll || found.size <= PREVIEW + 1) found else found.take(PREVIEW)
        if (transactions.isEmpty()) item(key = "tx-empty") {
            Text(
                if (state.transactionDetails.isEmpty()) "Aún no hay compras en esta tarjeta."
                else "Ninguna compra coincide con estos filtros.",
                gutter.padding(vertical = 12.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium,
            )
        }
        itemsIndexed(transactions, key = { _, it -> it.transaction.id }) { index, detail ->
            Box(
                Modifier.animateItem().then(gutter).clip(groupShape(index == 0, index == transactions.lastIndex))
                    .background(SolanceDesign.surface),
            ) {
                ExpenseSwipe(detail.transaction, detail.remainingAmount) { actions ->
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        TransactionItem(detail, card, accent, detail.transaction.id in state.duplicates, actions) { onTxClick(card.id, detail.transaction.id) }
                    }
                }
                if (index > 0) SolDivider(Modifier.padding(start = 74.dp, end = 16.dp))
            }
        }
        if (transactions.size < found.size) item(key = "tx-more") {
            TextLink("Ver las ${found.size} compras", { seeAll = true }, Modifier.animateItem().then(gutter))
        }
        item(key = "statement") { StatementPanel(state, gutter.appear(1, list).padding(top = 16.dp)) { onReviewStatement(card.id) } }
        item(key = "dates") {
            Row(gutter.appear(2, list).padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DateTile("Próximo corte", card.cutoffDay, state.nextCutoffDate, Modifier.weight(1f).fillMaxHeight())
                DateTile("Fecha de pago", card.paymentDueDay, state.nextPaymentDate, Modifier.weight(1f).fillMaxHeight(), warn = state.currentPeriodBalance > 0)
            }
        }
        item(key = "credit") { CreditPanel(card, state, gutter.appear(3, list).padding(top = 12.dp)) }
        if (card.annualFee > 0 || state.waiver != null) item(key = "fee") { FeePanel(card, state, gutter.appear(4, list).padding(top = 12.dp)) }
        item(key = "cycle") {
            SolSurface(gutter.appear(4, list).padding(top = 12.dp).fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Ciclo abierto", color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall)
                    Row {
                        StatBlock("Cargos", money(state.currentPeriodPurchases), Modifier.weight(1f))
                        StatBlock("Pagos", money(state.currentPeriodPayments), Modifier.weight(1f))
                    }
                    if (state.currentPeriodRefunds > 0) MetricLine("Devoluciones y bonificaciones", money(state.currentPeriodRefunds), valueColor = SolanceDesign.positive)
                    state.openCyclePeriod?.let { period ->
                        TextLink("Ver historial de pagos", { onViewPayments(card.id, period.startDate, period.endDate) },
                            Modifier.align(Alignment.End))
                    }
                }
            }
        }
        item { Box(Modifier.navigationBarsPadding()) }
    }
}

private const val PREVIEW = 4

/** Primer renglón de la hoja: su esquina redonda deja ver el color de la tarjeta. */
@Composable
private fun SheetTop(behind: Color, content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().background(behind).clip(SlabShape).background(SolanceDesign.bg)) { content() }

@Composable
private fun TransactionItem(
    detail: TransactionWithPayments,
    card: CreditCard,
    accent: androidx.compose.ui.graphics.Color,
    duplicate: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val tx = detail.transaction
    val paid = detail.remainingAmount <= 0.0
    SolanceTxRow(
        description = tx.description, category = tx.category, dateMillis = tx.date, amount = tx.amount,
        cardAccent = accent, cardLast4 = card.lastFourDigits,
        remainingAmount = detail.remainingAmount,
        isMsi = tx.isInstallment, msiPaid = detail.paidInstallments, msiMonths = tx.installmentMonths,
        isPaid = paid, isReserved = tx.markedAsPaid && !paid, showCard = false, duplicate = duplicate,
        modifier = modifier, onClick = onClick,
    )
    if (tx.notes.isNotBlank()) Text(
        tx.notes, Modifier.padding(start = 58.dp, bottom = 12.dp), color = SolanceDesign.textDim,
        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun StatementPanel(state: CardDetailUiState, modifier: Modifier, onReview: () -> Unit) {
    val period = state.currentPeriod
    SolSurface(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (state.statementIsClosed) "Para no generar intereses" else "Pago estimado de este corte",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
            MoneyDisplay(state.currentPeriodBalance, size = 72.sp)
            if (period != null) {
                SolDivider(Modifier.padding(vertical = 4.dp))
                MetricLine(if (state.statementIsClosed) "Cerró el" else "Cierra el", FormatUtils.formatDayMonthYear(period.endDate))
                MetricLine("Paga antes del", FormatUtils.formatDayMonthYear(period.paymentDueDate))
            }
            if (state.statementIsClosed && state.statementPaymentsAfterClose > 0.0) {
                MetricLine("Saldo al corte", money(state.statementClosingBalance))
                MetricLine("Abonado después del corte", money(state.statementPaymentsAfterClose), valueColor = SolanceDesign.positive)
            }
            TextLink("Comparar con mi estado de cuenta", onReview, Modifier.align(Alignment.End))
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
                if (urgent) Icon(SolIcons.Warning, null, Modifier.size(18.dp), tint = SolanceDesign.warning)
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

/** Lo que cobra la tarjeta por tenerla y cuánto falta gastar para evitarlo. */
@Composable
private fun FeePanel(card: CreditCard, state: CardDetailUiState, modifier: Modifier) {
    val waiver = state.waiver
    val monthly = card.annualFeeMonth == null
    val warn = waiver != null && FeeWaiver.shouldWarn(waiver)
    SolSurface(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (monthly) "Comisión mensual" else "Anualidad", Modifier.weight(1f), color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall)
                Text(money(card.annualFee), color = SolanceDesign.text, style = AmountStyle)
            }
            state.nextFee?.let { MetricLine("Se cobra en", it.format(DateTimeFormatter.ofPattern("MMMM yyyy", FormatUtils.mexicanLocale))) }
            if (waiver != null) {
                ProgressBar((waiver.spent / waiver.goal).toFloat().coerceIn(0f, 1f), Modifier.fillMaxWidth(),
                    color = if (waiver.missing <= 0) SolanceDesign.positive else if (warn) SolanceDesign.warning else accentInk)
                Text(
                    if (waiver.missing <= 0) "Ya gastaste lo necesario: no deberían cobrártela."
                    else "Gasta ${money(waiver.missing)} más antes del ${waiver.deadline.format(DateTimeFormatter.ofPattern("d 'de' MMMM", FormatUtils.mexicanLocale))} para no pagarla.",
                    color = if (warn) SolanceDesign.warning else SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium,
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
