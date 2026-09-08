package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.categoryAccent
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.viewmodel.AllTransactionFilters
import com.example.solanceapp.viewmodel.DateFilterOption
import com.example.solanceapp.viewmodel.SortOption

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    currentFilters: AllTransactionFilters,
    availableCards: List<CreditCard>,
    availableCategories: List<String>,
    onDismiss: () -> Unit,
    onApply: (AllTransactionFilters) -> Unit = {},
) {
    var dateFilter by remember { mutableStateOf(currentFilters.dateFilter) }
    var selectedCardId by remember { mutableStateOf(currentFilters.selectedCardId) }
    var selectedCategory by remember { mutableStateOf(currentFilters.selectedCategory) }
    var sortBy by remember { mutableStateOf(currentFilters.sortBy) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SolanceDesign.surface,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // Drag handle is provided by ModalBottomSheet by default
            Eyebrow(text = "FILTROS")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Refinar lista",
                color = SolanceDesign.text,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
            )

            Spacer(Modifier.height(20.dp))

            // Period
            Eyebrow(text = "PERÍODO")
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DateFilterOption.values()) { opt ->
                    SolChip(
                        label = labelFor(opt),
                        selected = dateFilter == opt,
                        onClick = { dateFilter = opt },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Categories
            if (availableCategories.isNotEmpty()) {
                Eyebrow(text = "CATEGORÍA")
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SolChip(
                        label = "Todas",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                    )
                    availableCategories.forEach { c ->
                        SolChip(
                            label = c,
                            selected = selectedCategory == c,
                            onClick = { selectedCategory = c },
                            activeColor = categoryAccent(c),
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            // Cards
            if (availableCards.isNotEmpty()) {
                Eyebrow(text = "TARJETAS")
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SolChip(
                        label = "Todas",
                        selected = selectedCardId == null,
                        onClick = { selectedCardId = null },
                    )
                    availableCards.forEach { card ->
                        SolChip(
                            label = "${card.bankType.getDisplayName()} · ${card.lastFourDigits}",
                            selected = selectedCardId == card.id,
                            onClick = { selectedCardId = card.id },
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            // Sort
            Eyebrow(text = "ORDEN")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SortOption.values().forEach { s ->
                    SolChip(
                        label = sortLabel(s),
                        selected = sortBy == s,
                        onClick = { sortBy = s },
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            BigButton(
                text = "Aplicar filtros",
                onClick = {
                    val applied = currentFilters.copy(
                        dateFilter = dateFilter,
                        selectedCardId = selectedCardId,
                        selectedCategory = selectedCategory,
                        sortBy = sortBy,
                    )
                    onApply(applied)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun labelFor(opt: DateFilterOption) = when (opt) {
    DateFilterOption.ALL -> "Todo"
    DateFilterOption.LAST_7_DAYS -> "7 días"
    DateFilterOption.LAST_30_DAYS -> "30 días"
    DateFilterOption.LAST_3_MONTHS -> "3 meses"
    DateFilterOption.THIS_MONTH -> "Este mes"
    DateFilterOption.LAST_MONTH -> "Mes ant."
}

private fun sortLabel(s: SortOption) = when (s) {
    SortOption.DATE_DESC -> "Fecha ↓"
    SortOption.DATE_ASC -> "Fecha ↑"
    SortOption.AMOUNT_DESC -> "Monto ↓"
    SortOption.AMOUNT_ASC -> "Monto ↑"
}
