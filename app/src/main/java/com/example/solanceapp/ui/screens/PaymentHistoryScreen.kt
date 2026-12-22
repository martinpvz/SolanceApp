package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCardOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.PaymentListItem
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.PaymentHistoryViewModel
import com.example.solanceapp.viewmodel.PaymentWithContext

@Composable
fun PaymentHistoryScreen(
    viewModel: PaymentHistoryViewModel,
    onNavigateBack: () -> Unit,
    onEditPayment: (Long, Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    var toDelete by remember { mutableStateOf<PaymentWithContext?>(null) }
    val card = state.card

    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).safeDrawingPadding()) {
        SolTopBar("Historial de pagos", onNavigateBack, subtitle = card?.let { "${it.cardNickname} · ${it.lastFourDigits}" })
        when {
            state.isLoading -> LoadingIndicator()
            card == null -> MessageState("No encontramos esta tarjeta", state.error ?: "Es posible que la hayas eliminado.",
                icon = Icons.Default.CreditCardOff, actionLabel = "Volver", onAction = onNavigateBack)
            else -> {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { SolChip("Todos", state.selectedPeriod == null, { viewModel.selectPeriod(null) }) }
                    items(state.availablePeriods, key = { it.endDate }) { period ->
                        SolChip(period.periodName, state.selectedPeriod?.endDate == period.endDate, { viewModel.selectPeriod(period) })
                    }
                }
                val payments = state.filteredPayments
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
                    item(key = "total") {
                        Column(Modifier.padding(vertical = 18.dp)) {
                            Text(
                                state.selectedPeriod?.let {
                                    "Pagado del ${FormatUtils.formatDayMonth(it.startDate)} al ${FormatUtils.formatDayMonthYear(it.endDate)}"
                                } ?: "Pagado en total",
                                color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall,
                            )
                            MoneyDisplay(MoneyMath.sumMajor(payments.map { it.payment.amount }), integerSize = 40.sp, decimalSize = 20.sp)
                        }
                    }
                    if (payments.isEmpty()) item(key = "empty") {
                        MessageState("Sin pagos", "No registraste pagos en este período.", icon = Icons.Default.Payments)
                    }
                    itemsIndexed(payments, key = { _, it -> it.payment.id }) { index, detail ->
                        Box(
                            Modifier.animateItem().clip(groupShape(index == 0, index == payments.lastIndex))
                                .background(SolanceDesign.surface).padding(start = 16.dp, end = 6.dp),
                        ) {
                            if (index > 0) SolDivider(Modifier.padding(start = 58.dp))
                            PaymentListItem(detail, onEdit = { onEditPayment(card.id, detail.payment.id) }, onDelete = { toDelete = detail })
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { detail ->
        ConfirmDialog(
            title = "¿Eliminar este pago?",
            message = "El saldo de la tarjeta subirá ${FormatUtils.formatCurrency(detail.payment.amount)}.",
            confirmLabel = "Eliminar", destructive = true,
            onConfirm = { viewModel.deletePayment(detail.payment); toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
    if (card != null) state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}
