package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.remember
import com.example.solanceapp.ui.components.DialogSystemBars
import com.example.solanceapp.ui.components.ExpenseSwipe
import com.example.solanceapp.ui.components.ExpenseSwipeHint
import com.example.solanceapp.ui.components.ExpenseUndoBar
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.CardThumb
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.cardAccent
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.springTap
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
        SectionTitle("Gastos activos", Modifier.appear(4, list).padding(horizontal = 20.dp).padding(top = 24.dp), trailing = {
            if (summary.active.isNotEmpty()) TextLink("Ver todos", onSeeAll)
        })
    }
    val preview = summary.active.take(3)
    if (preview.isEmpty()) item(key = "active-empty") {
        Text("No tienes compras pendientes.", Modifier.padding(horizontal = 20.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
    }
    itemsIndexed(preview, key = { _, it -> "active-${it.transaction.id}" }, contentType = { _, _ -> "active" }) { index, expense ->
        Box(
            Modifier.animateItem().appear(4, list).padding(horizontal = 20.dp).clip(groupShape(index == 0, index == preview.lastIndex))
                .background(SolanceDesign.surface).then(if (index == 0) Modifier.testTag("active-expenses-preview") else Modifier),
        ) {
            ExpenseSwipe(expense.transaction, expense.remaining) { actions ->
                ActiveExpensePreviewRow(expense, cardById[expense.transaction.cardId], actions, onTxClick)
                // Dentro de la fila: así se desliza con ella y no cruza por encima del color de la acción.
                if (index > 0) SolDivider(Modifier.padding(start = 74.dp, end = 16.dp))
            }
        }
    }
    if (preview.isNotEmpty()) item(key = "active-hint") { ExpenseSwipeHint(Modifier.padding(horizontal = 24.dp).padding(top = 10.dp)) }
}

/** Todos los gastos activos, agrupados por tarjeta. */
@Composable
internal fun ActiveExpensesDialog(summary: DashboardSummary, cards: List<CardWithStats>, onDismiss: () -> Unit, onTxClick: (Long, Long) -> Unit) {
    var selectedCard by rememberSaveable { mutableStateOf<Long?>(null) }
    val groups = remember(summary.active, cards) {
        val cardById = cards.associate { it.card.id to it.card }
        val byCard = summary.active.groupBy { it.transaction.cardId }
        val order = cards.map { it.card.id } + byCard.keys.filter { it !in cardById }
        order.mapNotNull { id -> byCard[id]?.let { ExpenseGroup(id, cardById[id], it) } }
    }
    ActiveExpensesPage(groups, selectedCard, { selectedCard = it }, onDismiss) { card, tx ->
        onDismiss()
        onTxClick(card, tx)
    }
}

@Composable
private fun ActiveExpensePreviewRow(expense: ActiveExpense, card: CreditCard?, modifier: Modifier, onClick: (Long, Long) -> Unit) {
    val tx = expense.transaction
    Row(
        modifier.fillMaxWidth().heightIn(min = 84.dp).testTag("active-preview-${tx.id}")
            .springTap { onClick(tx.cardId, tx.id) }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MerchantBadge(tx.description, tx.category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(tx.description, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(cardAccent(card?.customGradientId)))
                Text(card?.cardNickname ?: "Tarjeta",
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(money(expense.remaining), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                when {
                    tx.markedAsPaid -> "Apartada"
                    tx.isInstallment -> "a ${tx.installmentMonths} MSI"
                    else -> "Pendiente"
                },
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}

@Composable
private fun GroupHeader(group: ExpenseGroup) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CardThumb(group.card?.customGradientId)
        Column(Modifier.weight(1f)) {
            Text(group.title, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
            Text(if (group.expenses.size == 1) "1 compra pendiente" else "${group.expenses.size} compras pendientes",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
        Text(money(group.total), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ExpenseRow(expense: ActiveExpense, card: CreditCard?, modifier: Modifier, onClick: (Long, Long) -> Unit) {
    val tx = expense.transaction
    SolanceTxRow(
        description = tx.description, category = tx.category, dateMillis = tx.date,
        amount = tx.amount, remainingAmount = expense.remaining,
        cardAccent = cardAccent(card?.customGradientId), cardLast4 = card?.lastFourDigits.orEmpty(),
        isMsi = tx.isInstallment,
        msiPaid = InstallmentManager.fullyPaidMonths(tx, (tx.amount - expense.remaining).coerceAtLeast(0.0), expense.refunded),
        msiMonths = tx.installmentMonths, showCard = false, isReserved = tx.markedAsPaid,
        modifier = modifier, onClick = { onClick(tx.cardId, tx.id) },
    )
}

@Composable
private fun ActiveExpensesPage(
    groups: List<ExpenseGroup>,
    chosenCard: Long?,
    onSelect: (Long?) -> Unit,
    onBack: () -> Unit,
    onTxClick: (Long, Long) -> Unit,
) {
    // Al pagar la última compra de una tarjeta, su filtro desaparece: se vuelve a ver todo.
    val selectedCard = chosenCard?.takeIf { id -> groups.any { it.id == id } }
    val visible = groups.filter { selectedCard == null || it.id == selectedCard }
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogSystemBars()
        Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) { Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBtn(SolIcons.Back, "Volver a inicio", onBack)
                Text("Todos tus gastos activos", color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
            }
            LazyColumn(Modifier.fillMaxSize().testTag("active-expenses-list"), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { SolChip("Todas", selectedCard == null, { onSelect(null) }) }
                        items(groups, key = { it.id }) { group ->
                            SolChip(
                                label = group.title + (group.card?.lastFourDigits?.let { " · $it" } ?: ""),
                                selected = selectedCard == group.id,
                                onClick = { onSelect(group.id) },
                                dot = cardAccent(group.card?.customGradientId),
                            )
                        }
                    }
                    Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 16.dp)) {
                        Text("Falta por pagar", color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                        MoneyDisplay(MoneyMath.sumMajor(visible.map { it.total }), integerSize = 40.sp, decimalSize = 20.sp)
                        Text("Ya descuenta los pagos que registraste.", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                        ExpenseSwipeHint(Modifier.padding(top = 8.dp))
                    }
                }
                visible.forEach { group ->
                    item(key = "card-${group.id}") {
                        Box(Modifier.animateItem().padding(horizontal = 20.dp).clip(groupShape(first = true, last = false)).background(SolanceDesign.surface)) {
                            GroupHeader(group)
                        }
                    }
                    itemsIndexed(group.expenses, key = { _, expense -> "tx-${expense.transaction.id}" }) { index, expense ->
                        Box(
                            Modifier.animateItem().padding(horizontal = 20.dp)
                                .clip(groupShape(first = false, last = index == group.expenses.lastIndex))
                                .background(SolanceDesign.surface),
                        ) {
                            ExpenseSwipe(expense.transaction, expense.remaining) { actions ->
                                Box(Modifier.padding(horizontal = 16.dp)) { ExpenseRow(expense, group.card, actions, onTxClick) }
                                SolDivider(Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                    item(key = "end-${group.id}") { Spacer(Modifier.height(16.dp)) }
                }
                if (visible.isEmpty()) item {
                    Text("No hay compras pendientes en esta tarjeta.", Modifier.padding(20.dp), color = SolanceDesign.textDim)
                }
            }
        }
            // Esta ventana tapa el aviso general, así que muestra el suyo.
            ExpenseUndoBar(Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Esquinas de un grupo cuyas filas son elementos separados de una lista perezosa. */
internal fun groupShape(first: Boolean, last: Boolean): RoundedCornerShape {
    val r = SolanceDesign.radius
    return RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
    )
}
