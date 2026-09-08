package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.AllTransactionsViewModel
import com.example.solanceapp.viewmodel.TransactionWithCard
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun AllTransactionsScreen(
    viewModel: AllTransactionsViewModel,
    onNavigateBack: () -> Unit,
    onViewTransactionDetail: (Long, Long) -> Unit = { _, _ -> },
    autoFocusSearch: Boolean = false,
) {
    val uiState by viewModel.uiState.collectAsState()
    var showFilterSheet by remember { mutableStateOf(false) }

    Scaffold(containerColor = SolanceDesign.bg, contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    onClick = onNavigateBack,
                )
                Spacer(Modifier.padding(start = 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Eyebrow(text = "MOVIMIENTOS")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Todas",
                        color = SolanceDesign.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    )
                }
                IconBtn(
                    icon = Icons.Default.FilterList,
                    contentDescription = "Filtrar",
                    onClick = { showFilterSheet = true },
                    active = uiState.hasActiveFilters,
                )
            }

            // Search bar
            SearchBar(
                query = uiState.filters.searchQuery,
                onQueryChange = { q ->
                    viewModel.updateFilters(uiState.filters.copy(searchQuery = q))
                },
                autoFocus = autoFocusSearch,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            )

            when {
                uiState.isLoading -> Box(modifier = Modifier.fillMaxSize()) { LoadingIndicator() }
                uiState.error != null -> ErrorStateBlock(
                    message = uiState.error ?: "No se pudieron cargar los movimientos",
                    onRetry = viewModel::refresh,
                )
                uiState.filteredTransactions.isEmpty() -> EmptyStateBlock(
                    hasFilters = uiState.hasActiveFilters,
                    onClear = { viewModel.clearFilters() },
                )
                else -> {
                    val groups = remember(uiState.filteredTransactions) {
                        groupByDay(uiState.filteredTransactions)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        item {
                            // Summary card
                            SolSurface(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Eyebrow(text = "${uiState.filteredTransactions.size} TRANSACCIONES")
                                        Spacer(Modifier.height(6.dp))
                                        MoneyDisplay(
                                            amount = uiState.totalAmount,
                                            integerSize = 28.sp,
                                            decimalSize = 14.sp,
                                        )
                                    }
                                    // Sparkline placeholder
                                    Sparkline(
                                        modifier = Modifier
                                            .height(36.dp)
                                            .padding(start = 12.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                        groups.forEach { (label, items) ->
                            item {
                                Spacer(Modifier.height(8.dp))
                                Eyebrow(
                                    text = label.uppercase(),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            items(items, key = { it.transaction.id }) { tx ->
                                TxRow(
                                    tx = tx,
                                    onClick = { onViewTransactionDetail(tx.card.id, tx.transaction.id) },
                                )
                            }
                            item {
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                        item { Spacer(Modifier.height(40.dp)) }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            availableCards = uiState.availableCards,
            availableCategories = uiState.availableCategories,
            currentFilters = uiState.filters,
            onApply = { viewModel.updateFilters(it); showFilterSheet = false },
            onDismiss = { showFilterSheet = false },
        )
    }
}

@Composable
private fun ErrorStateBlock(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Eyebrow(text = "ERROR", color = SolanceDesign.danger)
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            color = SolanceDesign.textDim,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        BigButton(text = "Reintentar", onClick = onRetry)
    }
}

@Composable
private fun TxRow(tx: TransactionWithCard, onClick: () -> Unit) {
    val cardAccent = accentForCardId(tx.card.id, tx.card.customGradientId)
    com.example.solanceapp.ui.components.SolanceTxRow(
        description = tx.transaction.description,
        category = tx.transaction.category,
        dateMillis = tx.transaction.date,
        amount = tx.transaction.amount,
        cardAccent = cardAccent,
        cardLast4 = tx.card.lastFourDigits,
        categoryAccent = com.example.solanceapp.ui.components.categoryAccent(tx.transaction.category),
        categoryIcon = com.example.solanceapp.ui.components.categoryIcon(tx.transaction.category),
        remainingAmount = tx.allocation.remainingAmount,
        isMsi = tx.transaction.isInstallment,
        msiPaid = com.example.solanceapp.utils.InstallmentManager.fullyPaidMonths(
            tx.transaction,
            tx.allocation.totalPaid,
        ),
        msiMonths = tx.transaction.installmentMonths,
        isPaid = tx.allocation.remainingAmount <= 0.0,
        isReserved = tx.transaction.markedAsPaid && tx.allocation.remainingAmount > 0.0,
        onClick = onClick,
    )
}

private fun accentForCardId(id: Long, gradientId: String?): Color {
    val palette = listOf(
        SolanceDesign.lime, SolanceDesign.magenta, SolanceDesign.cyan,
        SolanceDesign.amber, SolanceDesign.emerald,
    )
    val idx = gradientId?.hashCode()?.let { kotlin.math.abs(it) % palette.size }
        ?: ((id % palette.size).toInt())
    return palette[idx]
}

@Composable
private fun Sparkline(modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    androidx.compose.foundation.Canvas(
        modifier = modifier.then(Modifier.size(width = 60.dp, height = 36.dp)),
    ) {
        val pts = listOf(
            0f to 28f, 0.16f to 18f, 0.33f to 22f, 0.5f to 8f,
            0.66f to 16f, 0.83f to 6f, 1f to 12f,
        )
        val path = androidx.compose.ui.graphics.Path()
        pts.forEachIndexed { i, (x, y) ->
            val ox = x * size.width
            val oy = (y / 36f) * size.height
            if (i == 0) path.moveTo(ox, oy) else path.lineTo(ox, oy)
        }
        drawPath(
            path,
            color = accent,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
        )
    }
}

@Composable
private fun EmptyStateBlock(hasFilters: Boolean, onClear: () -> Unit) {
    val accent = LocalAccent.current
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Eyebrow(text = if (hasFilters) "SIN RESULTADOS" else "VACÍO")
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (hasFilters) "Ningún movimiento coincide con los filtros."
            else "Aún no tienes transacciones registradas.",
            color = SolanceDesign.textDim,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (hasFilters) {
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, SolanceDesign.line, RoundedCornerShape(14.dp))
                    .springTap(onClick = onClear)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Limpiar filtros",
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun groupByDay(items: List<TransactionWithCard>): List<Pair<String, List<TransactionWithCard>>> {
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    val df = SimpleDateFormat("EEEE d 'de' MMMM", Locale.forLanguageTag("es-MX"))
    return items
        .groupBy { tx ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = tx.transaction.date
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            when {
                cal.timeInMillis == today.timeInMillis -> "Hoy"
                cal.timeInMillis == yesterday.timeInMillis -> "Ayer"
                else -> df.format(Date(cal.timeInMillis))
            }
        }
        .toList()
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
) {
    val accent = LocalAccent.current
    val focusRequester = remember { FocusRequester() }

    if (autoFocus) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.focusRequester(focusRequester),
        singleLine = true,
        placeholder = {
            Text(
                "Buscar en transacciones",
                color = SolanceDesign.textFaint,
                fontSize = 14.sp,
            )
        },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = SolanceDesign.textDim,
                modifier = Modifier.size(18.dp),
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Limpiar",
                        tint = SolanceDesign.textDim,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent.copy(alpha = 0.6f),
            unfocusedBorderColor = SolanceDesign.line,
            focusedContainerColor = SolanceDesign.surface,
            unfocusedContainerColor = SolanceDesign.surface,
            focusedTextColor = SolanceDesign.text,
            unfocusedTextColor = SolanceDesign.text,
            cursorColor = accent,
        ),
    )
}
