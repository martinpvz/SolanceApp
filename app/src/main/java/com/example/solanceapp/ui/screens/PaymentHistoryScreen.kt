package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.EmptyState
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.PaymentListItem
import com.example.solanceapp.ui.components.SolanceDropdown
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.PaymentHistoryViewModel
import com.example.solanceapp.viewmodel.PaymentWithContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentHistoryScreen(
    viewModel: PaymentHistoryViewModel,
    onNavigateBack: () -> Unit,
    onEditPayment: (Long, Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var paymentToDelete by remember { mutableStateOf<PaymentWithContext?>(null) }

    Scaffold(
        containerColor = com.example.solanceapp.ui.theme.SolanceDesign.bg,
        topBar = {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.example.solanceapp.ui.components.IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    onClick = onNavigateBack,
                )
                Spacer(Modifier.padding(start = 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    com.example.solanceapp.ui.components.Eyebrow(text = "HISTORIAL")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Pagos",
                        color = com.example.solanceapp.ui.theme.SolanceDesign.text,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
                val totalPaid = MoneyMath.sumMajor(uiState.filteredPayments.map { it.payment.amount })
                Column(horizontalAlignment = Alignment.End) {
                    com.example.solanceapp.ui.components.Eyebrow(
                        text = "TOTAL",
                        color = com.example.solanceapp.ui.theme.SolanceDesign.textFaint,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$" + FormatUtils.formatCurrency(totalPaid).removePrefix("$"),
                        color = LocalAccent.current,
                        fontFamily = com.example.solanceapp.ui.theme.SolMono,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                        fontSize = 18.sp,
                    )
                }
            }
        }
    ) { paddingValues ->
        when {
            uiState.isLoading -> LoadingIndicator(modifier = Modifier.padding(paddingValues))
            uiState.error != null && uiState.card == null -> EmptyState(
                message = uiState.error!!,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            )
            uiState.card == null -> EmptyState(
                message = "No se encontró la tarjeta",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            )
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    PeriodSelector(
                        periods = uiState.availablePeriods,
                        selected = uiState.selectedPeriod,
                        onSelect = viewModel::selectPeriod
                    )

                    if (uiState.filteredPayments.isEmpty()) {
                        EmptyState(
                            message = "No hay pagos para el período seleccionado",
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.filteredPayments) { detail ->
                                PaymentListItem(
                                    detail = detail,
                                    onEdit = {
                                        uiState.card?.let { card ->
                                            onEditPayment(card.id, detail.payment.id)
                                        }
                                    },
                                    onDelete = { paymentToDelete = detail },
                                    showDivider = false
                                )
                            }

                            item { Spacer(modifier = Modifier.height(32.dp)) }
                        }
                    }
                }
            }
        }
    }

    paymentToDelete?.let { detail ->
        AlertDialog(
            onDismissRequest = {
                paymentToDelete = null
                viewModel.clearError()
            },
            title = { Text("Eliminar pago") },
            text = {
                Text("¿Deseas eliminar el pago de ${FormatUtils.formatCurrency(detail.payment.amount)}?")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePayment(detail.payment)
                    paymentToDelete = null
                }) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (uiState.error != null && uiState.card != null) {
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("No se completó la operación") },
            text = { Text(uiState.error!!) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Entendido") }
            },
        )
    }
}

@Composable
private fun PeriodSelector(
    periods: List<BillingPeriod>,
    selected: BillingPeriod?,
    onSelect: (BillingPeriod) -> Unit
) {
    if (periods.isEmpty()) return

    val currentSelection = selected ?: periods.first()
    SolanceDropdown(
        value = currentSelection,
        onValueChange = onSelect,
        label = "Período",
        items = periods,
        itemLabel = { period ->
            val start = BillingPeriodUtils.formatShortDate(period.startDate)
            val end = BillingPeriodUtils.formatShortDate(period.endDate)
            "${period.periodName} ($start - $end)"
        }
    )
}
