package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.*
import com.example.solanceapp.ui.theme.*
import com.example.solanceapp.utils.*
import com.example.solanceapp.viewmodel.CardWithStats

private data class ExpenseGroup(val id: Long, val card: CreditCard?, val expenses: List<ActiveExpense>) {
    val title get() = card?.cardNickname ?: "Tarjeta"
    val total get() = MoneyMath.sumMajor(expenses.map { it.remaining })
}

@Composable
internal fun ActiveExpensesSection(
    summary: DashboardSummary,
    cards: List<CardWithStats>,
    onTxClick: (Long, Long) -> Unit,
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    var selectedCard by rememberSaveable { mutableStateOf<Long?>(null) }
    val byCard = summary.active.groupBy { it.transaction.cardId }
    val order = cards.map { it.card.id } + byCard.keys.filter { id -> cards.none { it.card.id == id } }
    val groups = order.mapNotNull { id ->
        byCard[id]?.let { ExpenseGroup(id, cards.find { it.card.id == id }?.card, it) }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow("Gastos activos")
                Spacer(Modifier.height(4.dp))
                Text("Compras con saldo pendiente", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
            }
            if (groups.isNotEmpty()) {
                OutlinedButton(
                    onClick = { selectedCard = null; showAll = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalAccent.current),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LocalAccent.current.copy(alpha = .3f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("Ver todos", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp))
                }
            }
        }
        if (groups.isEmpty()) {
            Text("No tienes compras pendientes.", Modifier.padding(horizontal = 20.dp), color = SolanceDesign.textDim)
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                .testTag("active-expenses-preview")
                .clip(RoundedCornerShape(20.dp))
                .background(SolanceDesign.surface)
                .border(1.dp, SolanceDesign.line, RoundedCornerShape(20.dp))) {
                summary.active.take(3).forEachIndexed { index, expense ->
                    if (index > 0) HorizontalDivider(
                        Modifier.padding(horizontal = 16.dp), color = SolanceDesign.line)
                    ActiveExpensePreviewRow(expense, cards.find { it.card.id == expense.transaction.cardId }?.card, onTxClick)
                }
            }
        }
    }
    if (showAll) {
        ActiveExpensesPage(groups, selectedCard, { selectedCard = it }, { showAll = false }) { card, tx ->
            showAll = false
            onTxClick(card, tx)
        }
    }
}

@Composable
private fun ActiveExpensePreviewRow(expense: ActiveExpense, card: CreditCard?, onClick: (Long, Long) -> Unit) {
    val tx = expense.transaction
    Row(
        Modifier.fillMaxWidth().height(84.dp).testTag("active-preview-${tx.id}")
            .clickable { onClick(tx.cardId, tx.id) }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
            .background(categoryAccent(tx.category).copy(alpha = .12f)), contentAlignment = Alignment.Center) {
            Icon(categoryIcon(tx.category), null, Modifier.size(18.dp), tint = categoryAccent(tx.category))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tx.description, color = SolanceDesign.text, style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp))
                    .background(resolveCardGradient(card?.customGradientId).first()))
                Text(listOfNotNull(card?.cardNickname ?: "Tarjeta", card?.lastFourDigits?.let { "•• $it" }).joinToString(" · "),
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(FormatUtils.formatCurrency(expense.remaining), color = SolanceDesign.text,
                fontFamily = SolMono, fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(if (tx.isInstallment) "${tx.installmentMonths} MSI" else "Pendiente",
                color = SolanceDesign.textFaint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun GroupHeader(group: ExpenseGroup, onClick: (() -> Unit)? = null) {
    val gradient = resolveCardGradient(group.card?.customGradientId)
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(gradient.first().copy(alpha = .16f), SolanceDesign.surface)))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(width = 48.dp, height = 34.dp).clip(RoundedCornerShape(9.dp))
            .background(Brush.linearGradient(gradient)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.CreditCard, null, Modifier.size(22.dp), tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(group.title, color = SolanceDesign.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(listOfNotNull(group.card?.bankType?.getDisplayName(), group.card?.lastFourDigits?.let { "•• $it" }).joinToString(" · "),
                color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
            Text(if (group.expenses.size == 1) "1 compra pendiente" else "${group.expenses.size} compras pendientes", color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(FormatUtils.formatCurrency(group.total), color = SolanceDesign.text,
                fontFamily = SolMono, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text("Pendiente", color = SolanceDesign.textFaint, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ExpenseRow(expense: ActiveExpense, card: CreditCard?, onClick: (Long, Long) -> Unit) {
    val tx = expense.transaction
    SolanceTxRow(
        description = tx.description, category = tx.category, dateMillis = tx.date,
        amount = tx.amount, remainingAmount = expense.remaining,
        cardAccent = resolveCardGradient(card?.customGradientId).first(),
        cardLast4 = card?.lastFourDigits.orEmpty(),
        categoryAccent = categoryAccent(tx.category), categoryIcon = categoryIcon(tx.category),
        isMsi = tx.isInstallment,
        msiPaid = InstallmentManager.fullyPaidMonths(tx, (tx.amount - expense.remaining).coerceAtLeast(0.0)),
        msiMonths = tx.installmentMonths, showCard = false,
        onClick = { onClick(tx.cardId, tx.id) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveExpensesPage(
    groups: List<ExpenseGroup>,
    selectedCard: Long?,
    onSelect: (Long?) -> Unit,
    onBack: () -> Unit,
    onTxClick: (Long, Long) -> Unit,
) {
    val visible = groups.filter { selectedCard == null || it.id == selectedCard }
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = SolanceDesign.bg,
            topBar = {
                TopAppBar(
                    title = { Text("Compras pendientes", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver a inicio") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SolanceDesign.bg, titleContentColor = SolanceDesign.text, navigationIconContentColor = SolanceDesign.text),
                )
            },
        ) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("active-expenses-list"), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { FilterChip(selected = selectedCard == null, onClick = { onSelect(null) }, label = { Text("Todas") }) }
                        items(groups, key = { it.id }) { group ->
                            FilterChip(selected = selectedCard == group.id, onClick = { onSelect(group.id) },
                                label = { Text(group.title + (group.card?.lastFourDigits?.let { " · $it" } ?: "")) },
                                leadingIcon = { Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(resolveCardGradient(group.card?.customGradientId).first())) })
                        }
                    }
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Eyebrow("Pendiente en compras")
                        Text(FormatUtils.formatCurrency(MoneyMath.sumMajor(visible.map { it.total })),
                            color = SolanceDesign.text, fontFamily = SolMono, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        Text("Saldo restante de tus compras, incluidos los pagos aplicados.", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                    }
                }
                visible.forEach { group ->
                    item(key = "card-${group.id}") {
                        Box(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))) { GroupHeader(group) }
                    }
                    itemsIndexed(group.expenses, key = { _, expense -> "tx-${expense.transaction.id}" }) { index, expense ->
                        Box(Modifier.padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(bottomStart = if (index == group.expenses.lastIndex) 20.dp else 0.dp, bottomEnd = if (index == group.expenses.lastIndex) 20.dp else 0.dp))
                            .background(SolanceDesign.surface).padding(horizontal = 12.dp)) { ExpenseRow(expense, group.card, onTxClick) }
                    }
                    item(key = "end-${group.id}") { Spacer(Modifier.height(18.dp)) }
                }
                if (visible.isEmpty()) item { Text("No hay compras pendientes en esta tarjeta.", Modifier.padding(20.dp), color = SolanceDesign.textDim) }
            }
        }
    }
}
