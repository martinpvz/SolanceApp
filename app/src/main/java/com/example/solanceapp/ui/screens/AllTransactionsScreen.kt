package com.example.solanceapp.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tune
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
import com.example.solanceapp.ui.components.cardAccent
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
) {
    val state by viewModel.uiState.collectAsState()
    var showFilters by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(SolanceDesign.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        SolTopBar("Movimientos", onBack = if (autoFocusSearch) onNavigateBack else null)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SearchField(
                state.filters.searchQuery,
                { viewModel.updateFilters(state.filters.copy(searchQuery = it)) },
                Modifier.weight(1f), autoFocusSearch,
            )
            val sheetFilters = state.filters.copy(dateFilter = DateFilterOption.ALL, searchQuery = "") != AllTransactionFilters()
            IconBtn(Icons.Default.Tune, "Filtros", { showFilters = true }, active = sheetFilters)
        }
        LazyRow(
            Modifier.padding(vertical = 14.dp),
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
                icon = Icons.Default.CloudOff, actionLabel = "Reintentar", onAction = viewModel::refresh)
            state.filteredTransactions.isEmpty() && state.hasActiveFilters -> MessageState(
                "Sin resultados", "Ningún movimiento coincide con lo que buscas.",
                icon = Icons.Default.SearchOff, actionLabel = "Limpiar filtros", onAction = viewModel::clearFilters)
            state.filteredTransactions.isEmpty() -> MessageState(
                "Aún no hay movimientos", "Tus compras aparecerán aquí cuando las registres.",
                icon = Icons.AutoMirrored.Filled.ReceiptLong)
            else -> TransactionList(state, onViewTransactionDetail)
        }
    }

    if (showFilters) FilterBottomSheet(
        currentFilters = state.filters,
        availableCards = state.availableCards,
        availableCategories = state.availableCategories,
        onDismiss = { showFilters = false },
        onApply = { viewModel.updateFilters(it); showFilters = false },
    )
}

private class DayGroup(val date: LocalDate?, val items: List<TransactionWithCard>, val total: Double)

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

/** Al ordenar por monto no hay días que agrupar: la lista va completa y cada fila muestra su fecha. */
private fun group(items: List<TransactionWithCard>, sort: SortOption): List<DayGroup> {
    if (sort == SortOption.AMOUNT_ASC || sort == SortOption.AMOUNT_DESC) return listOf(DayGroup(null, items, 0.0))
    return items.groupBy { it.transaction.date.toLocalDate() }
        .map { (date, list) -> DayGroup(date, list, MoneyMath.sumMajor(list.map { it.transaction.amount })) }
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
private fun TransactionList(state: AllTransactionsUiState, onClick: (Long, Long) -> Unit) {
    val items = state.filteredTransactions
    val groups = remember(items) { group(items, state.filters.sortBy) }
    val buckets = remember(items) { spendBuckets(items) }
    val today = LocalDate.now()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            bottom = SolanceDesign.tabBarSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        ),
    ) {
        item(key = "summary") {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
                Text(if (items.size == 1) "Total de 1 compra" else "Total de ${items.size} compras",
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                MoneyDisplay(state.totalAmount, integerSize = 40.sp, decimalSize = 20.sp)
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
                Row(
                    Modifier.animateItem().fillMaxWidth().padding(horizontal = 24.dp).padding(top = 18.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(group.date?.let { dayLabel(it, today) } ?: "Por monto",
                        Modifier.weight(1f).semantics { heading() }, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
                    if (group.date != null && group.items.size > 1) Text(money(group.total), color = SolanceDesign.textDim,
                        style = MaterialTheme.typography.titleSmall)
                }
            }
            itemsIndexed(group.items, key = { _, it -> it.transaction.id }) { index, item ->
                Box(
                    Modifier.animateItem().padding(horizontal = 20.dp)
                        .clip(groupShape(index == 0, index == group.items.lastIndex))
                        .background(SolanceDesign.surface).padding(horizontal = 16.dp),
                ) {
                    if (index > 0) SolDivider(Modifier.padding(start = 58.dp))
                    val tx = item.transaction
                    SolanceTxRow(
                        description = tx.description, category = tx.category, dateMillis = tx.date, amount = tx.amount,
                        cardAccent = cardAccent(item.card.customGradientId), cardLast4 = item.card.lastFourDigits,
                        remainingAmount = item.allocation.remainingAmount,
                        isMsi = tx.isInstallment,
                        msiPaid = InstallmentManager.fullyPaidMonths(tx, item.allocation.totalPaid),
                        msiMonths = tx.installmentMonths,
                        isPaid = item.allocation.remainingAmount <= 0.0,
                        isReserved = tx.markedAsPaid && item.allocation.remainingAmount > 0.0,
                        showDate = group.date == null,
                        onClick = { onClick(item.card.id, tx.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier, autoFocus: Boolean) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    if (autoFocus) LaunchedEffect(Unit) { focus.requestFocus() }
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
            Icon(Icons.Default.Search, null, Modifier.size(20.dp), tint = SolanceDesign.textDim)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Comercio, categoría o tarjeta", color = SolanceDesign.textDim,
                    style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                field()
            }
            if (query.isNotEmpty()) IconBtn(Icons.Default.Close, "Borrar búsqueda", { onChange("") }, filled = false)
        }
    }
}
