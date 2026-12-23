package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.theme.onAction
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.AmountStyle
import com.example.solanceapp.ui.components.emptyField
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.ui.components.cardTone
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.StillAmount
import com.example.solanceapp.ui.components.EmptyScreen
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.imePadding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.ExpenseSwipe
import com.example.solanceapp.ui.components.RefundsNote
import com.example.solanceapp.viewmodel.PaymentWithContext
import com.example.solanceapp.viewmodel.MovementKind
import com.example.solanceapp.ui.components.PaymentListItem
import com.example.solanceapp.ui.components.SegmentedControl
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.SpendStrip
import com.example.solanceapp.ui.components.cardDot
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.AllTransactionFilters
import com.example.solanceapp.viewmodel.AllTransactionsUiState
import com.example.solanceapp.viewmodel.AllTransactionsViewModel
import com.example.solanceapp.viewmodel.DateFilterOption
import com.example.solanceapp.viewmodel.SortOption
import com.example.solanceapp.viewmodel.TransactionWithCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun AllTransactionsScreen(
    viewModel: AllTransactionsViewModel,
    onNavigateBack: () -> Unit,
    onViewTransactionDetail: (Long, Long) -> Unit = { _, _ -> },
    autoFocusSearch: Boolean = false,
    onEditPayment: (Long, Long) -> Unit = { _, _ -> },
    /** Abierta como pantalla propia y no como pestaña. */
    showBack: Boolean = autoFocusSearch,
    onAddPurchase: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val payments = state.kind == MovementKind.PAYMENTS
    var searching by rememberSaveable { mutableStateOf(autoFocusSearch) }
    // Nada registrado todavía: la pantalla entera es del sol.
    val empty = !payments && !state.isLoading && state.error == null && state.allTransactions.isEmpty() && state.allPayments.isEmpty()
    if (empty) StatusBarOver(emptyField)

    Column(
        Modifier.fillMaxSize().background(if (empty) emptyField else SolanceDesign.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding(),
    ) {
        if (empty) {
            SolTopBar("Movimientos", onBack = if (showBack) onNavigateBack else null, ink = if (SolanceDesign.isDark) SolLilac else SolInk)
            EmptyScreen("Nada", "por aquí", "Tu próxima compra aparece aquí en cuanto la agregues.", if (onAddPurchase != null) "Agregar compra" else null, { onAddPurchase?.invoke() })
            return@Column
        }
        SolTopBar("Movimientos", onBack = if (showBack) onNavigateBack else null) {
            Row {
                IconBtn(SolIcons.Search, if (searching) "Cerrar búsqueda" else "Buscar", {
                    searching = !searching
                    if (!searching && state.filters.searchQuery.isNotEmpty()) viewModel.updateFilters(state.filters.copy(searchQuery = ""))
                }, filled = false, active = searching)
                val sheetFilters = state.filters.copy(dateFilter = DateFilterOption.ALL, searchQuery = "",
                    selectedCategory = state.filters.selectedCategory.takeIf { !payments },
                    selectedTag = state.filters.selectedTag.takeIf { !payments }, receivable = state.filters.receivable && !payments) != AllTransactionFilters()
                IconBtn(SolIcons.Filter, "Filtros", { showFilters = true }, filled = false, active = sheetFilters)
            }
        }
        // Una búsqueda que llegó desde otra pantalla también debe verse y poder borrarse.
        AnimatedVisibility(searching || state.filters.searchQuery.isNotEmpty()) {
            SearchField(
                state.filters.searchQuery,
                { viewModel.updateFilters(state.filters.copy(searchQuery = it)) },
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp), autoFocus = searching,
            )
        }
        SegmentedControl(MovementKind.entries, state.kind, viewModel::selectKind, { it.label }, Modifier.padding(horizontal = 20.dp))
        LazyRow(
            Modifier.padding(vertical = 10.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(DateFilterOption.entries, key = { it.name }) { option ->
                SolChip(labelFor(option), state.filters.dateFilter == option,
                    { viewModel.updateFilters(state.filters.copy(dateFilter = option)) })
            }
        }
        when {
            state.isLoading -> LoadingIndicator()
            state.error != null -> MessageState("No pudimos cargar tus movimientos", state.error.orEmpty(),
                icon = SolIcons.Offline, actionLabel = "Reintentar", onAction = viewModel::refresh)
            (if (payments) state.filteredPayments.isEmpty() else state.filteredTransactions.isEmpty()) && state.hasActiveFilters -> MessageState(
                "Sin resultados", if (payments) "Ningún pago coincide con lo que buscas." else "Ninguna compra coincide con lo que buscas.",
                icon = SolIcons.NoResults, actionLabel = "Limpiar filtros", onAction = viewModel::clearFilters)
            payments && state.filteredPayments.isEmpty() -> MessageState(
                "Aún no hay pagos", "Los abonos a todas tus tarjetas aparecerán aquí.", icon = SolIcons.Payment)
            payments -> PaymentList(state, onEditPayment)
            state.filteredTransactions.isEmpty() -> MessageState(
                "Aún no hay movimientos", "Tus compras aparecerán aquí cuando las registres.",
                icon = SolIcons.Movements)
            else -> TransactionList(state, onViewTransactionDetail) { viewModel.updateFilters(state.filters.copy(selectedCardId = it)) }
        }
    }

    if (showFilters) FilterBottomSheet(
        currentFilters = state.filters,
        availableCards = state.availableCards,
        availableCategories = if (payments) emptyList() else state.availableCategories,
        availableTags = if (payments) emptyList() else state.availableTags,
        hasReceivables = state.hasReceivables && !payments,
        onDismiss = { showFilters = false },
        onApply = { viewModel.updateFilters(it); showFilters = false },
    )
}

private class DayGroup<T>(val date: LocalDate?, val items: List<T>, val total: Double)

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

/** Al ordenar por monto no hay días que agrupar: la lista va completa y cada fila muestra su fecha. */
private fun <T> group(items: List<T>, sort: SortOption, date: (T) -> Long, amount: (T) -> Double): List<DayGroup<T>> {
    if (sort == SortOption.AMOUNT_ASC || sort == SortOption.AMOUNT_DESC) return listOf(DayGroup(null, items, 0.0))
    return items.groupBy { date(it).toLocalDate() }
        .map { (day, list) -> DayGroup(day, list, MoneyMath.sumMajor(list.map(amount))) }
}

/** Reparte el gasto en tramos iguales entre la primera y la última compra visibles. */
private fun spendBuckets(items: List<TransactionWithCard>, count: Int = 24): List<Double> {
    if (items.size < 2) return emptyList()
    val first = items.minOf { it.transaction.date }
    val span = (items.maxOf { it.transaction.date } - first).coerceAtLeast(1)
    val totals = DoubleArray(count)
    items.forEach { totals[((it.transaction.date - first) * count / span).toInt().coerceIn(0, count - 1)] += it.transaction.amount }
    return totals.toList()
}

private fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Hoy"
    today.minusDays(1) -> "Ayer"
    else -> {
        val millis = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val text = FormatUtils.formatWeekdayDate(millis).replaceFirstChar(Char::titlecase)
        if (date.year == today.year) text else "$text de ${date.year}"
    }
}

@Composable
private fun TransactionList(state: AllTransactionsUiState, onClick: (Long, Long) -> Unit, onCard: (Long?) -> Unit) {
    val items = state.filteredTransactions
    val groups = remember(items, state.filters.sortBy) { group(items, state.filters.sortBy, { it.transaction.date }, { it.transaction.amount }) }
    val buckets = remember(items) { spendBuckets(items) }
    val today = LocalDate.now()
    // El mosaico cuenta la semana completa: con una búsqueda o un filtro diría otra cosa.
    val plain = state.filters.copy(selectedCardId = null) == AllTransactionFilters()
    val week = remember(items, plain, today) { if (plain) items.filter { it.transaction.date.toLocalDate() in today.minusDays(6)..today }.sortedByDescending { it.transaction.amount } else emptyList() }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            bottom = SolanceDesign.tabBarSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        ),
    ) {
        if (plain && state.availableCards.size > 1) item(key = "cards") {
            LazyRow(Modifier.padding(bottom = 6.dp), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { SolChip("Todas", state.filters.selectedCardId == null, { onCard(null) }) }
                items(state.availableCards, key = { it.id }) { card ->
                    SolChip(card.cardNickname, state.filters.selectedCardId == card.id, { onCard(card.id) }, dot = cardFill(card))
                }
            }
        }
        if (week.isNotEmpty()) item(key = "week") { WeekMosaic(week, onClick) }
        item(key = "summary") {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = if (week.isEmpty()) 8.dp else 26.dp, bottom = 8.dp)) {
                Text(if (items.size == 1) "Total de 1 compra" else "Total de ${items.size} compras",
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                MoneyDisplay(state.totalAmount, Modifier.padding(top = 2.dp), size = if (week.isEmpty()) 108.sp else 64.sp)
                RefundsNote(state.refundedTotal, "De ahí te devolvieron %s")
                if (buckets.isNotEmpty()) {
                    SpendStrip(buckets, Modifier.padding(top = 10.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        val dates = items.map { it.transaction.date }
                        listOf(dates.min(), dates.max()).forEach {
                            Text(FormatUtils.formatDayMonthYear(it), color = SolanceDesign.textFaint, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        groups.forEach { group ->
            val id = group.date?.toString() ?: "all"
            item(key = "day-$id") {
                DayHeader(group, today, Modifier.animateItem())
            }
            itemsIndexed(group.items, key = { _, it -> it.transaction.id }) { index, item ->
                Box(
                    Modifier.animateItem().padding(horizontal = 20.dp)
                        .clip(groupShape(index == 0, index == group.items.lastIndex))
                        .background(SolanceDesign.surface),
                ) {
                    val tx = item.transaction
                    ExpenseSwipe(tx, item.allocation.remainingAmount) { actions -> Box(Modifier.padding(horizontal = 16.dp)) { SolanceTxRow(
                        description = tx.description, category = tx.category, dateMillis = tx.date, amount = tx.amount,
                        cardAccent = cardDot(item.card), cardLast4 = item.card.lastFourDigits,
                        remainingAmount = item.allocation.remainingAmount,
                        isMsi = tx.isInstallment,
                        msiPaid = InstallmentManager.fullyPaidMonths(tx, item.allocation.totalPaid, item.allocation.refunded),
                        msiMonths = tx.installmentMonths,
                        isPaid = item.allocation.remainingAmount <= 0.0,
                        isReserved = tx.markedAsPaid && item.allocation.remainingAmount > 0.0,
                        showDate = group.date == null,
                        duplicate = tx.id in state.duplicates,
                        modifier = actions,
                        onClick = { onClick(item.card.id, tx.id) },
                    ) }
                        // Dentro de la fila: así se desliza con ella.
                        if (index > 0) SolDivider(Modifier.padding(start = 74.dp, end = 16.dp))
                    }
                }
            }
        }
    }
}

/** Los últimos siete días: cada compra ocupa según lo que costó y lleva el color de su tarjeta. */
@Composable
private fun WeekMosaic(week: List<TransactionWithCard>, onClick: (Long, Long) -> Unit) {
    val total = MoneyMath.sumMajor(week.map { it.transaction.amount })
    val top = week.first().transaction
    Column(Modifier.padding(top = 10.dp)) {
        Column(Modifier.padding(horizontal = 22.dp)) {
            Text("Tu semana", Modifier.semantics { heading() }, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
            MoneyDisplay(total, Modifier.padding(top = 2.dp, bottom = 2.dp), size = 124.sp)
            Text(
                when {
                    week.size == 1 -> "Una sola compra en 7 días"
                    top.amount > total / 2 -> "${top.description} se llevó más de la mitad"
                    else -> "${week.size} compras en 7 días"
                },
                color = SolanceDesign.textDim, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        val rows = when (week.size) {
            1 -> listOf(1); 2 -> listOf(1, 1); 3 -> listOf(1, 2); 4 -> listOf(2, 2); 5 -> listOf(1, 2, 2); else -> listOf(1, 2, 3)
        }
        // Dos compras de la misma tarjeta se distinguen por el tono.
        val shown = week.take(6)
        val turn = shown.mapIndexed { index, item -> shown.take(index).count { it.card.id == item.card.id } }
        Column(Modifier.padding(horizontal = 10.dp).padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            var start = 0
            rows.forEachIndexed { line, count ->
                val from = start
                start += count
                val height = when { count == 3 -> 104.dp; line == 0 && count == 1 -> 188.dp; else -> 148.dp }
                Row(Modifier.fillMaxWidth().heightIn(min = height).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val part = shown.subList(from, from + count)
                    val sum = part.sumOf { it.transaction.amount }.coerceAtLeast(.01)
                    part.forEachIndexed { index, item ->
                        // El ancho sigue al monto, sin dejar a ninguna sin lugar para su nombre.
                        val share = (item.transaction.amount / sum).toFloat().coerceIn(.62f / count, 1f)
                        Tile(item, turn[from + index], count, Modifier.weight(share).fillMaxHeight()) { onClick(item.card.id, item.transaction.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(item: TransactionWithCard, turn: Int, perRow: Int, modifier: Modifier, onClick: () -> Unit) {
    val base = cardTone(item.card)
    val fill = remember(base, turn) { base.pale(floatArrayOf(0f, .28f, .48f, .14f, .38f, .56f)[turn % 6]) }
    val tx = item.transaction
    val small = perRow == 3
    Column(
        modifier.springTap(onClickLabel = "Ver compra", onClick = onClick).clip(RoundedCornerShape(if (small) 28.dp else 36.dp)).background(fill)
            .padding(horizontal = if (small) 14.dp else 20.dp, vertical = if (small) 14.dp else 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tx.description, Modifier.weight(1f), color = base.ink, style = if (small) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                maxLines = if (small) 1 else 2, overflow = TextOverflow.Ellipsis)
            if (!small) Icon(categoryIcon(tx.category), null, Modifier.size(if (perRow == 1) 36.dp else 27.dp), tint = base.ink)
        }
        StillAmount(tx.amount, when (perRow) { 1 -> 92.sp; 2 -> 54.sp; else -> 32.sp }, base.ink, Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun DayHeader(group: DayGroup<*>, today: LocalDate, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(group.date?.let { dayLabel(it, today) } ?: "Por monto",
            Modifier.weight(1f).semantics { heading() }, color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall)
        if (group.date != null && group.items.size > 1 && group.total > 0) Text(money(group.total), color = SolanceDesign.textDim,
            style = AmountStyle)
    }
}

/** Los pagos de todas las tarjetas, agrupados igual que las compras. */
@Composable
private fun PaymentList(state: AllTransactionsUiState, onEdit: (Long, Long) -> Unit) {
    val items = state.filteredPayments
    val groups = remember(items, state.filters.sortBy) { group(items, state.filters.sortBy, { it.payment.date }, { if (it.payment.isPayment) it.payment.amount else 0.0 }) }
    val today = LocalDate.now()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            bottom = SolanceDesign.tabBarSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        ),
    ) {
        item(key = "summary") {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
                Text(if (state.paymentCount == 1) "Total de 1 pago" else "Total de ${state.paymentCount} pagos",
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                MoneyDisplay(state.paymentsTotal, Modifier.padding(top = 2.dp), size = 108.sp)
                RefundsNote(state.creditsTotal)
            }
        }
        groups.forEach { group ->
            item(key = "day-${group.date ?: "all"}") { DayHeader(group, today, Modifier.animateItem()) }
            itemsIndexed(group.items, key = { _, it -> it.payment.id }) { index, item ->
                Box(
                    Modifier.animateItem().padding(horizontal = 20.dp)
                        .clip(groupShape(index == 0, index == group.items.lastIndex))
                        .background(SolanceDesign.surface).padding(horizontal = 16.dp),
                ) {
                    if (index > 0) SolDivider(Modifier.padding(start = 58.dp))
                    PaymentListItem(PaymentWithContext(item.payment, item.purchase), onEdit = { onEdit(item.card.id, item.payment.id) },
                        card = item.card, showDate = group.date == null)
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier, autoFocus: Boolean) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // Solo al entrar: al volver de un detalle no se vuelve a abrir el teclado.
    var focused by rememberSaveable { mutableStateOf(false) }
    if (autoFocus && !focused) LaunchedEffect(Unit) { focused = true; focus.requestFocus() }
    BasicTextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.focusRequester(focus).semantics { contentDescription = "Buscar movimientos" },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = SolanceDesign.text),
        cursorBrush = SolidColor(accentInk),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
    ) { field ->
        Row(
            Modifier.heightIn(min = 48.dp).clip(CircleShape).background(SolanceDesign.surfaceAlt).padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(SolIcons.Search, null, Modifier.size(20.dp), tint = SolanceDesign.textDim)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Comercio, tarjeta o #etiqueta", color = SolanceDesign.textDim,
                    style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                field()
            }
            if (query.isNotEmpty()) IconBtn(SolIcons.Close, "Borrar búsqueda", { onChange("") }, filled = false)
        }
    }
}
