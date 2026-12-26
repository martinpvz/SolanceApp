package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.cardTone
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.onAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.DeletePaymentDialog
import com.example.solanceapp.ui.components.RefundsNote
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.PaymentListItem
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.PaymentHistoryViewModel

@Composable
fun PaymentHistoryScreen(
    viewModel: PaymentHistoryViewModel,
    onNavigateBack: () -> Unit,
    onEditPayment: (Long, Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var toDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    val card = state.card

    ColorScreen("Historial de pagos", onNavigateBack, if (card != null) cardTone(card) else screenTone(SolLilac), subtitle = card?.let { "${it.cardNickname} · ${it.lastFourDigits}" }) {
        when {
            state.isLoading -> LoadingIndicator()
            card == null -> MessageState("No encontramos esta tarjeta", state.error ?: "Es posible que la hayas eliminado.",
                actionLabel = "Volver", onAction = onNavigateBack)
            else -> {
                val payments = state.filteredPayments
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp + navigationBarInset())) {
                    item(key = "total") {
                        Column(Modifier.padding(horizontal = 24.dp).padding(top = 4.dp, bottom = 18.dp)) {
                            MoneyDisplay(MoneyMath.sumMajor(payments.filter { it.payment.isPayment }.map { it.payment.amount }), size = 168.sp)
                            Text(
                                state.selectedPeriod?.let {
                                    "Pagado del ${FormatUtils.formatDayMonth(it.startDate)} al ${FormatUtils.formatDayMonthYear(it.endDate)}"
                                } ?: "Pagado en total",
                                Modifier.padding(top = 8.dp), color = toneInk, style = MaterialTheme.typography.titleMedium,
                            )
                            RefundsNote(MoneyMath.sumMajor(payments.filterNot { it.payment.isPayment }.map { it.payment.amount }))
                        }
                    }
                    item(key = "periods") {
                        LazyRow(Modifier.padding(bottom = 14.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { SolChip("Todos", state.selectedPeriod == null, { viewModel.selectPeriod(null) }) }
                            items(state.availablePeriods, key = { it.endDate }) { period ->
                                SolChip(period.periodName, state.selectedPeriod?.endDate == period.endDate, { viewModel.selectPeriod(period) })
                            }
                        }
                    }
                    if (payments.isEmpty()) item(key = "empty") { MessageState("Sin pagos", "No registraste pagos en este período.") }
                    items(payments, key = { it.payment.id }) { detail ->
                        Box(Modifier.animateItem().padding(start = 24.dp, end = 14.dp)) {
                            PaymentListItem(detail, onEdit = { onEditPayment(card.id, detail.payment.id) }, onDelete = { toDelete = detail.payment.id })
                        }
                    }
                }
            }
        }
    }

    state.filteredPayments.find { it.payment.id == toDelete }?.let { detail ->
        DeletePaymentDialog(detail.payment, { viewModel.deletePayment(detail.payment); toDelete = null }, { toDelete = null })
    }
    if (card != null) state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}
