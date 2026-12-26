package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.PersonMark
import com.example.solanceapp.ui.components.NetworkMark
import androidx.compose.ui.semantics.Role
import com.example.solanceapp.ui.components.merchantIcon
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Split
import androidx.compose.foundation.selection.selectable
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import java.time.YearMonth
import com.example.solanceapp.ui.theme.onAction
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.AmountStyle
import com.example.solanceapp.ui.components.emptyField
import com.example.solanceapp.ui.components.cardTone
import com.example.solanceapp.ui.components.cardFill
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
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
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
    if (empty) StatusBarOver(emptyField, emptyField)

    Column(
        Modifier.fillMaxSize().background(if (empty) emptyField else SolanceDesign.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding(),
    ) {
        if (empty) {
            SolTopBar("Movimientos", onBack = if (showBack) onNavigateBack else null, ink = if (SolanceDesign.isDark) SolLilac else SolInk)
            EmptyScreen("Nada", "por aquí", "Tu próxima compra aparece aquí en cuanto la agregues.", if (onAddPurchase != null) "Agregar compra" else null, { onAddPurchase?.invoke() })
            return@Column
        }
        Row(Modifier.fillMaxWidth().padding(start = if (showBack) 12.dp else 26.dp, end = 12.dp, top = 4.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showBack) IconBtn(SolIcons.Back, "Volver", onNavigateBack, filled = false)
            // Compras y pagos son dos títulos: el activo va encendido.
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                MovementKind.entries.forEach { kind ->
                    val active = kind == state.kind
                    val ink by animateColorAsState(if (active) SolanceDesign.text else SolanceDesign.textFaint, tween(SolMotion.MEDIUM), label = "kind")
                    Box(Modifier.heightIn(min = 48.dp).selectable(active, interactionSource = null, indication = null, role = Role.Tab) { viewModel.selectKind(kind) }, contentAlignment = Alignment.Center) {
                        Text(kind.label, color = ink, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), maxLines = 1)
                    }
                }
            }
            IconBtn(SolIcons.Search, if (searching) "Cerrar búsqueda" else "Buscar", {
                searching = !searching
                if (!searching && state.filters.searchQuery.isNotEmpty()) viewModel.updateFilters(state.filters.copy(searchQuery = ""))
            }, filled = false, active = searching)
            val sheetFilters = state.filters.copy(selectedCardId = null, searchQuery = "",
                selectedCategory = state.filters.selectedCategory.takeIf { !payments },
                selectedTag = state.filters.selectedTag.takeIf { !payments }, receivable = state.filters.receivable && !payments) != AllTransactionFilters()
            IconBtn(SolIcons.Filter, "Filtros", { showFilters = true }, filled = false, active = sheetFilters)
        }
        // Una búsqueda que llegó desde otra pantalla también debe verse y poder borrarse.
        AnimatedVisibility(searching || state.filters.searchQuery.isNotEmpty()) {
            SearchField(
                state.filters.searchQuery,
                { viewModel.updateFilters(state.filters.copy(searchQuery = it)) },
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp), autoFocus = searching,
            )
        }
        when {
            state.isLoading -> LoadingIndicator()
            state.error != null -> MessageState("No pudimos cargar tus movimientos", state.error.orEmpty(),
                icon = SolIcons.Warning, actionLabel = "Reintentar", onAction = viewModel::refresh)
            (if (payments) state.filteredPayments.isEmpty() else state.filteredTransactions.isEmpty()) && state.hasActiveFilters -> MessageState(
                "Sin resultados", if (payments) "Ningún pago coincide con lo que buscas." else "Ninguna compra coincide con lo que buscas.",
                icon = SolIcons.NoResults, actionLabel = "Limpiar filtros", onAction = viewModel::clearFilters)
            payments && state.filteredPayments.isEmpty() -> MessageState(
                "Aún no hay pagos", "Los abonos a todas tus tarjetas aparecerán aquí.", icon = SolIcons.Payment)
            payments -> PaymentList(state, !showBack, onEditPayment, viewModel::updateFilters)
            state.filteredTransactions.isEmpty() -> MessageState(
                "Aún no hay movimientos", "Tus compras aparecerán aquí cuando las registres.",
                icon = SolIcons.Movements)
            else -> TransactionList(state, !showBack, onViewTransactionDetail, viewModel::updateFilters)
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

/** Compras o pagos de un mes. Al ordenar por monto no hay meses que separar y [month] es nulo. */
private class MonthGroup<T>(val month: YearMonth?, val items: List<T>, val total: Double)

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

private fun <T> group(items: List<T>, sort: SortOption, date: (T) -> Long, amount: (T) -> Double): List<MonthGroup<T>> {
    if (sort == SortOption.AMOUNT_ASC || sort == SortOption.AMOUNT_DESC) return listOf(MonthGroup(null, items, 0.0))
    return items.groupBy { YearMonth.from(date(it).toLocalDate()) }
        .map { (month, list) -> MonthGroup(month, list, MoneyMath.sumMajor(list.map(amount))) }
}

@Composable
private fun movementsPadding(tab: Boolean) = PaddingValues(bottom = (if (tab) SolanceDesign.tabBarSpace else 28.dp) + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())

@Composable
private fun TransactionList(state: AllTransactionsUiState, tab: Boolean, onClick: (Long, Long) -> Unit, onFilters: (AllTransactionFilters) -> Unit) {
    val items = state.filteredTransactions
    val today = LocalDate.now()
    // El mosaico cuenta la semana completa: con una búsqueda o un filtro diría otra cosa.
    val plain = state.filters.copy(selectedCardId = null) == AllTransactionFilters()
    val week = remember(items, plain, today) { if (plain) items.filter { it.transaction.date.toLocalDate() in today.minusDays(6)..today }.sortedByDescending { it.transaction.amount } else emptyList() }
    // Lo que ya se ve en el mosaico no se repite abajo; el total de cada mes sí lo cuenta.
    val tiled = remember(week) { week.take(MOSAIC).mapTo(HashSet()) { it.transaction.id } }
    val groups = remember(items, state.filters.sortBy) { group(items, state.filters.sortBy, { it.transaction.date }, { it.transaction.amount }) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = movementsPadding(tab)) {
        item(key = "hero") {
            val total = "Total de " + if (items.size == 1) "1 compra" else "${items.size} compras"
            if (week.isEmpty()) MovementsHero(null, state.totalAmount, total, state.refundedTotal)
            else MovementsHero("Tu semana", MoneyMath.sumMajor(week.map { it.transaction.amount }), weekPhrase(week), 0.0)
        }
        item(key = "chips") { FilterRow(state, state.availableCards, onFilters) }
        if (week.isNotEmpty()) item(key = "week") { WeekMosaic(week.take(MOSAIC), onClick) }
        groups.forEach { group ->
            val rest = group.items.filter { it.transaction.id !in tiled }
            if (rest.isEmpty()) return@forEach
            item(key = "month-${group.month ?: "all"}") { MonthHeader(group.month, group.total, today, Modifier.animateItem()) }
            items(rest, key = { it.transaction.id }) { item ->
                val tx = item.transaction
                Box(Modifier.animateItem().padding(horizontal = 24.dp)) {
                    ExpenseSwipe(tx, item.allocation.remainingAmount, Modifier.fillMaxWidth()) { actions ->
                        SolanceTxRow(
                            description = tx.description, category = tx.category, dateMillis = tx.date, amount = tx.amount,
                            card = item.card,
                            remainingAmount = item.allocation.remainingAmount,
                            isMsi = tx.isInstallment,
                            msiPaid = InstallmentManager.fullyPaidMonths(tx, item.allocation.totalPaid, item.allocation.refunded),
                            msiMonths = tx.installmentMonths,
                            isPaid = item.allocation.remainingAmount <= 0.0,
                            isReserved = tx.markedAsPaid && item.allocation.remainingAmount > 0.0,
                            duplicate = tx.id in state.duplicates,
                            split = tx.split, owed = item.allocation.owedByOthers,
                            modifier = actions,
                            onClick = { onClick(item.card.id, tx.id) },
                        )
                    }
                }
            }
        }
        if (week.isNotEmpty() && items.size > tiled.size) item(key = "summary") {
            Text((if (items.size == 1) "Total de 1 compra" else "Total de ${items.size} compras") + ": ${money(state.totalAmount)}",
                Modifier.padding(horizontal = 24.dp).padding(top = 22.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
        }
    }
}

private const val MOSAIC = 6

private fun weekPhrase(week: List<TransactionWithCard>): String {
    val top = week.first().transaction
    val total = MoneyMath.sumMajor(week.map { it.transaction.amount })
    return when {
        week.size == 1 -> "Una sola compra en 7 días"
        top.amount > total / 2 -> "${top.description} se llevó más de la mitad"
        else -> "${week.size} compras en 7 días"
    }
}

/** La cifra que resume lo que se ve, y una frase que la explica. */
@Composable
private fun MovementsHero(label: String?, amount: Double, phrase: String, refunded: Double) {
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
        if (label != null) Text(label, Modifier.semantics { heading() }, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
        MoneyDisplay(amount, Modifier.padding(top = 8.dp, bottom = 10.dp), size = 168.sp)
        Text(phrase, color = SolanceDesign.textDim, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        RefundsNote(refunded, "De ahí te devolvieron %s")
    }
}

/** Una sola fila: lo que está filtrado, para quitarlo de un toque, y las tarjetas. */
@Composable
private fun FilterRow(state: AllTransactionsUiState, cards: List<CreditCard>, onChange: (AllTransactionFilters) -> Unit) {
    val filters = state.filters
    val purchases = state.kind == MovementKind.PURCHASES
    val active = buildList {
        if (filters.dateFilter != DateFilterOption.ALL) add(labelFor(filters.dateFilter) to filters.copy(dateFilter = DateFilterOption.ALL))
        if (purchases) filters.selectedCategory?.let { add(it to filters.copy(selectedCategory = null)) }
        if (purchases) filters.selectedTag?.let { add("#$it" to filters.copy(selectedTag = null)) }
        if (purchases && filters.receivable) add("Por cobrar" to filters.copy(receivable = false))
    }
    if (active.isEmpty() && cards.size < 2) return
    LazyRow(Modifier.padding(bottom = 10.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(active, key = { "f-${it.first}" }) { (label, without) -> SolChip(label, true, { onChange(without) }, icon = SolIcons.Close) }
        if (cards.size > 1) {
            item { SolChip("Todas", filters.selectedCardId == null, { onChange(filters.copy(selectedCardId = null)) }) }
            items(cards, key = { it.id }) { card ->
                SolChip(card.cardNickname, filters.selectedCardId == card.id, { onChange(filters.copy(selectedCardId = card.id)) }, dot = cardFill(card))
            }
        }
    }
}

/** Los últimos siete días: cada compra ocupa según lo que costó y lleva el color de su tarjeta. */
@Composable
private fun WeekMosaic(shown: List<TransactionWithCard>, onClick: (Long, Long) -> Unit) {
    val rows = when (shown.size) {
        1 -> listOf(1); 2 -> listOf(1, 1); 3 -> listOf(1, 2); 4 -> listOf(2, 2); 5 -> listOf(1, 2, 2); else -> listOf(1, 2, 3)
    }
    // Dos compras de la misma tarjeta se distinguen por el tono.
    val turn = shown.mapIndexed { index, item -> shown.take(index).count { it.card.id == item.card.id } }
    Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var start = 0
        rows.forEachIndexed { line, count ->
            val from = start
            start += count
            val height = when { count == 3 -> 108.dp; line == 0 && count == 1 -> 204.dp; else -> 180.dp }
            Row(Modifier.fillMaxWidth().heightIn(min = height).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val part = shown.subList(from, from + count)
                val sum = part.sumOf { it.transaction.amount }.coerceAtLeast(.01)
                part.forEachIndexed { index, item ->
                    // El ancho sigue al monto, sin dejar a ninguna sin lugar para su nombre.
                    val share = (item.transaction.amount / sum).toFloat().coerceIn(.8f / count, 1f)
                    ExpenseSwipe(item.transaction, item.allocation.remainingAmount, Modifier.weight(share).fillMaxHeight().clip(RoundedCornerShape(if (count == 3) 30.dp else 36.dp))) { actions ->
                        PurchaseTile(item, turn[from + index], count, actions) { onClick(item.card.id, item.transaction.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchaseTile(item: TransactionWithCard, turn: Int, perRow: Int, modifier: Modifier, onClick: () -> Unit) {
    val base = cardTone(item.card)
    val fill = remember(base, turn) { base.pale(floatArrayOf(0f, .28f, .48f, .14f, .38f, .56f)[turn % 6]) }
    val tx = item.transaction
    val small = perRow == 3
    Column(
        modifier.springTap(onClickLabel = "Ver compra", onClick = onClick).clip(RoundedCornerShape(if (small) 30.dp else 36.dp)).background(fill)
            .padding(horizontal = if (small) 16.dp else 20.dp, vertical = if (small) 14.dp else 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(tx.description, color = base.ink, style = MaterialTheme.typography.titleMedium.copy(fontSize = if (small) 14.sp else 17.sp),
                    maxLines = if (small) 1 else 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NetworkMark(item.card.cardType, if (small) 10.sp else 12.sp, base.ink)
                    val whose = remember(tx.split) { Split.label(tx.split) }
                    if (whose != null) {
                        PersonMark(tx.split, if (small) 16.dp else 18.dp, base.ink, fill, Modifier.semantics { if (small) contentDescription = whose })
                        if (!small) Text(whose, color = base.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (!small) Icon(merchantIcon(tx.description, tx.category), null, Modifier.size(if (perRow == 1) 34.dp else 28.dp), tint = base.ink)
        }
        val amount = money(tx.amount)
        Text(amount, Modifier.shrinkToFit(), color = base.ink, style = AmountStyle.copy(fontSize = when (perRow) { 1 -> 92.sp; 2 -> 52.sp; else -> 34.sp }, lineHeight = when (perRow) { 1 -> 88.sp; 2 -> 50.sp; else -> 34.sp }), maxLines = 1)
    }
}

@Composable
private fun MonthHeader(month: YearMonth?, total: Double, today: LocalDate, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(month?.let { if (it.year == today.year) monthTitle(it).substringBefore(' ') else monthTitle(it) } ?: "Por monto",
            Modifier.weight(1f).semantics { heading() }, color = SolanceDesign.text, style = MaterialTheme.typography.headlineLarge)
        if (month != null && total > 0) Text(money(total), color = SolanceDesign.text, style = AmountStyle)
    }
}

/** Los pagos de todas las tarjetas, agrupados igual que las compras. */
@Composable
private fun PaymentList(state: AllTransactionsUiState, tab: Boolean, onEdit: (Long, Long) -> Unit, onFilters: (AllTransactionFilters) -> Unit) {
    val items = state.filteredPayments
    val groups = remember(items, state.filters.sortBy) { group(items, state.filters.sortBy, { it.payment.date }, { if (it.payment.isPayment) it.payment.amount else 0.0 }) }
    val today = LocalDate.now()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = movementsPadding(tab)) {
        item(key = "hero") {
            MovementsHero(null, state.paymentsTotal, if (state.paymentCount == 1) "Total de 1 pago" else "Total de ${state.paymentCount} pagos", 0.0)
            Box(Modifier.padding(horizontal = 24.dp)) { RefundsNote(state.creditsTotal) }
        }
        item(key = "chips") { FilterRow(state, state.availableCards, onFilters) }
        groups.forEach { group ->
            item(key = "month-${group.month ?: "all"}") { MonthHeader(group.month, group.total, today, Modifier.animateItem()) }
            items(group.items, key = { it.payment.id }) { item ->
                Box(Modifier.animateItem().padding(horizontal = 24.dp)) {
                    PaymentListItem(PaymentWithContext(item.payment, item.purchase), onEdit = { onEdit(item.card.id, item.payment.id) }, card = item.card)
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
        textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, color = SolanceDesign.text),
        cursorBrush = SolidColor(accentInk),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
    ) { field ->
        Row(
            Modifier.heightIn(min = 56.dp).clip(CircleShape).background(SolanceDesign.surface).padding(start = 20.dp),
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
