package com.example.solanceapp.ui.screens

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.derivedStateOf
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.LocalTone
import com.example.solanceapp.ui.components.Slab
import com.example.solanceapp.ui.components.StillAmount
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.theme.solBrand
import com.example.solanceapp.ui.theme.fieldColor
import com.example.solanceapp.ui.theme.StatusBarOver
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import com.example.solanceapp.viewmodel.CardsViewModel
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.LoadingIndicator
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.remember
import com.example.solanceapp.ui.components.ExpenseSwipe
import com.example.solanceapp.ui.components.ExpenseSwipeHint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.utils.ActiveExpense
import com.example.solanceapp.utils.DashboardSummary
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.CardWithStats

private data class ExpenseGroup(val id: Long, val card: CreditCard?, val expenses: List<ActiveExpense>) {
    val title get() = card?.cardNickname ?: "Tarjeta"
    val total get() = MoneyMath.sumMajor(expenses.map { it.remaining })
}

/** Lo que falta por pagar, para Inicio. Cada compra es un elemento de [list]: se crean de una en una al bajar. */
internal fun LazyListScope.activeExpenses(
    summary: DashboardSummary,
    cardById: Map<Long, CreditCard>,
    list: LazyListState,
    onSeeAll: () -> Unit,
    onTxClick: (Long, Long) -> Unit,
) {
    item(key = "active") {
        SectionTitle("Gastos activos", Modifier.appear(4, list).padding(horizontal = 24.dp).padding(top = 28.dp), trailing = {
            if (summary.active.isNotEmpty()) TextLink("Ver todos", onSeeAll)
        })
    }
    val preview = summary.active.take(3)
    if (preview.isEmpty()) item(key = "active-empty") {
        Text("No tienes compras pendientes.", Modifier.padding(horizontal = 24.dp), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
    }
    itemsIndexed(preview, key = { _, it -> "active-${it.transaction.id}" }, contentType = { _, _ -> "active" }) { index, expense ->
        val card = cardById[expense.transaction.cardId]
        Box(Modifier.animateItem().appear(4, list).padding(horizontal = 24.dp).then(if (index == 0) Modifier.testTag("active-expenses-preview") else Modifier)) {
            ExpenseSwipe(expense.transaction, expense.remaining, Modifier.fillMaxWidth()) { actions ->
                ExpenseRow(expense, card, actions.testTag("active-preview-${expense.transaction.id}"), onTxClick, showCard = true)
            }
        }
    }
    if (preview.isNotEmpty()) item(key = "active-hint") { ExpenseSwipeHint(Modifier.padding(horizontal = 24.dp).padding(top = 6.dp)) }
}

/** Todos los gastos activos, agrupados por tarjeta. Es una pantalla: al volver de una compra se regresa aquí. */
@Composable
fun ActiveExpensesScreen(viewModel: CardsViewModel, onNavigateBack: () -> Unit, onTxClick: (Long, Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    ActiveExpensesContent(state.dashboard, state.cards, onNavigateBack, onTxClick, isLoading = state.isLoading && state.cards.isEmpty())
}

@Composable
private fun ExpenseRow(expense: ActiveExpense, card: CreditCard?, modifier: Modifier, onClick: (Long, Long) -> Unit, showCard: Boolean = false) {
    val tx = expense.transaction
    SolanceTxRow(
        description = tx.description, category = tx.category, dateMillis = tx.date,
        amount = tx.amount, remainingAmount = expense.remaining,
        card = card,
        isMsi = tx.isInstallment,
        msiPaid = InstallmentManager.fullyPaidMonths(tx, (tx.amount - expense.remaining).coerceAtLeast(0.0), expense.refunded),
        msiMonths = tx.installmentMonths, showCard = showCard, isReserved = tx.markedAsPaid, split = tx.split,
        modifier = modifier, onClick = { onClick(tx.cardId, tx.id) },
    )
}

@Composable
internal fun ActiveExpensesContent(
    summary: DashboardSummary, cards: List<CardWithStats>, onBack: () -> Unit, onTxClick: (Long, Long) -> Unit, isLoading: Boolean = false,
) {
    var chosenCard by rememberSaveable { mutableStateOf<Long?>(null) }
    val groups = remember(summary.active, cards) {
        val cardById = cards.associate { it.card.id to it.card }
        val byCard = summary.active.groupBy { it.transaction.cardId }
        val order = cards.map { it.card.id } + byCard.keys.filter { it !in cardById }
        order.mapNotNull { id -> byCard[id]?.let { ExpenseGroup(id, cardById[id], it) } }
    }
    // Al pagar la última compra de una tarjeta, su filtro desaparece: se vuelve a ver todo.
    val selectedCard = chosenCard?.takeIf { id -> groups.any { it.id == id } }
    val visible = groups.filter { selectedCard == null || it.id == selectedCard }
    val list = rememberLazyListState()
    val field = fieldColor
    val pop = solBrand.pop
    // Detrás de los botones de Android está la placa que en ese momento llega hasta abajo.
    val fills = visible.associate { it.id to screenTone(cardFill(it.card)).fill }
    val currentFills by rememberUpdatedState(fills)
    val bottomCard by remember(list) {
        derivedStateOf {
            val info = list.layoutInfo
            info.visibleItemsInfo.lastOrNull()?.takeIf { it.offset + it.size >= info.viewportEndOffset }?.contentType as? Long
        }
    }
    StatusBarOver(field, currentFills[bottomCard] ?: field)
    CompositionLocalProvider(LocalTone provides CardTone(field, Color.White)) {
        Column(Modifier.fillMaxSize().background(field).screenInsets()) {
            SolTopBar("Todos tus gastos activos", onBack)
            if (isLoading) LoadingIndicator()
            else if (groups.isEmpty()) MessageState("Estás al día", "No tienes compras pendientes de pago.")
            else LazyColumn(Modifier.fillMaxSize().testTag("active-expenses-list"), list,
                // Lugar para la barra de Android y para el aviso de deshacer.
                contentPadding = PaddingValues(bottom = navigationBarInset() + 88.dp)) {
                item {
                    Column(Modifier.padding(horizontal = 24.dp).padding(top = 4.dp, bottom = 18.dp)) {
                        MoneyDisplay(MoneyMath.sumMajor(visible.map { it.total }), size = 170.sp, color = pop)
                        Text("Falta por pagar, ya sin los pagos que registraste.", Modifier.padding(top = 8.dp), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { SolChip("Todas", selectedCard == null, { chosenCard = null }) }
                        items(groups, key = { it.id }) { group ->
                            SolChip(
                                label = group.title + (group.card?.lastFourDigits?.let { " · $it" } ?: ""),
                                selected = selectedCard == group.id,
                                onClick = { chosenCard = group.id },
                                dot = cardFill(group.card),
                            )
                        }
                    }
                    ExpenseSwipeHint(Modifier.padding(horizontal = 24.dp).padding(top = 14.dp))
                    Spacer(Modifier.height(22.dp))
                }
                // Una placa por tarjeta, con sus compras encima: la siguiente cubre el pie de la anterior.
                visible.forEachIndexed { order, group ->
                    val last = order == visible.lastIndex
                    item(key = "card-${group.id}", contentType = group.id) {
                        val tone = screenTone(cardFill(group.card))
                        val under = if (order == 0) field else screenTone(cardFill(visible[order - 1].card)).fill
                        Slab(tone, under, Modifier.animateItem(), padding = PaddingValues(start = 26.dp, end = 26.dp, top = 24.dp, bottom = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(group.title, Modifier.weight(1f), color = tone.ink, style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                StillAmount(group.total, 38.sp, tone.ink)
                            }
                        }
                    }
                    itemsIndexed(group.expenses, key = { _, expense -> "tx-${expense.transaction.id}" }, contentType = { _, _ -> group.id }) { index, expense ->
                        val tone = screenTone(cardFill(group.card))
                        val end = index == group.expenses.lastIndex
                        CompositionLocalProvider(LocalTone provides tone) {
                            Box(Modifier.animateItem().background(tone.fill).padding(start = 26.dp, end = 26.dp, bottom = if (end) (if (last) 40.dp else 18.dp) else 0.dp)) {
                                ExpenseSwipe(expense.transaction, expense.remaining, Modifier.fillMaxWidth()) { actions -> ExpenseRow(expense, group.card, actions, onTxClick) }
                            }
                        }
                    }
                }
            }
        }
    }
}
