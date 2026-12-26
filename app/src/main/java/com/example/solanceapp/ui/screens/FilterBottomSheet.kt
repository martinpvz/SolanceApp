package com.example.solanceapp.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.ChipGroup
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.viewmodel.AllTransactionFilters
import com.example.solanceapp.viewmodel.DateFilterOption
import com.example.solanceapp.viewmodel.SortOption

@Composable
fun FilterBottomSheet(
    currentFilters: AllTransactionFilters,
    availableCards: List<CreditCard>,
    availableCategories: List<String>,
    onDismiss: () -> Unit,
    onApply: (AllTransactionFilters) -> Unit = {},
    availableTags: List<String> = emptyList(),
    hasReceivables: Boolean = false,
) {
    var draft by rememberSaveable { mutableStateOf(currentFilters) }

    SolSheet(title = "Filtrar movimientos", onDismiss = onDismiss) {
        ChipGroup("Período") {
            DateFilterOption.entries.forEach { option ->
                SolChip(labelFor(option), draft.dateFilter == option, { draft = draft.copy(dateFilter = option) })
            }
        }
        if (availableCards.isNotEmpty()) ChipGroup("Tarjeta") {
            SolChip("Todas", draft.selectedCardId == null, { draft = draft.copy(selectedCardId = null) })
            availableCards.forEach { card ->
                SolChip(
                    label = "${card.cardNickname} · ${card.lastFourDigits}",
                    selected = draft.selectedCardId == card.id,
                    onClick = { draft = draft.copy(selectedCardId = card.id) },
                    dot = cardFill(card),
                )
            }
        }
        if (availableCategories.isNotEmpty()) ChipGroup("Categoría") {
            SolChip("Todas", draft.selectedCategory == null, { draft = draft.copy(selectedCategory = null) })
            availableCategories.forEach { category ->
                SolChip(
                    label = category,
                    selected = draft.selectedCategory == category,
                    onClick = { draft = draft.copy(selectedCategory = category) },
                    icon = categoryIcon(category),
                )
            }
        }
        if (availableTags.isNotEmpty()) ChipGroup("Etiqueta") {
            SolChip("Todas", draft.selectedTag == null, { draft = draft.copy(selectedTag = null) })
            availableTags.take(20).forEach { tag -> SolChip("#$tag", draft.selectedTag == tag, { draft = draft.copy(selectedTag = tag) }) }
        }
        if (hasReceivables || draft.receivable) ChipGroup("De otras personas") {
            SolChip("Todas", !draft.receivable, { draft = draft.copy(receivable = false) })
            SolChip("Por cobrar", draft.receivable, { draft = draft.copy(receivable = true) })
        }
        ChipGroup("Ordenar por") {
            SortOption.entries.forEach { option ->
                SolChip(sortLabel(option), draft.sortBy == option, { draft = draft.copy(sortBy = option) })
            }
        }
        BigButton("Aplicar filtros", onClick = { onApply(draft) }, modifier = Modifier.fillMaxWidth())
    }
}

internal fun labelFor(option: DateFilterOption) = when (option) {
    DateFilterOption.ALL -> "Todo"
    DateFilterOption.LAST_7_DAYS -> "7 días"
    DateFilterOption.LAST_30_DAYS -> "30 días"
    DateFilterOption.LAST_3_MONTHS -> "3 meses"
    DateFilterOption.THIS_MONTH -> "Este mes"
    DateFilterOption.LAST_MONTH -> "Mes anterior"
}

private fun sortLabel(option: SortOption) = when (option) {
    SortOption.DATE_DESC -> "Más recientes"
    SortOption.DATE_ASC -> "Más antiguas"
    SortOption.AMOUNT_DESC -> "Monto mayor"
    SortOption.AMOUNT_ASC -> "Monto menor"
}
