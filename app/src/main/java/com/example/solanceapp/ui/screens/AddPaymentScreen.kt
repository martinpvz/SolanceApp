package com.example.solanceapp.ui.screens

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.ui.components.CategoryField
import com.example.solanceapp.ui.components.FormFooter
import com.example.solanceapp.ui.components.CardChips
import com.example.solanceapp.ui.components.SegmentedControl
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.components.AmountEntry
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.DateField
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.NumericKeypad
import com.example.solanceapp.ui.components.SavedOverlay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.handleKeypad
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.AddPaymentViewModel
import com.example.solanceapp.viewmodel.PaymentMode

@Composable
fun AddPaymentScreen(viewModel: AddPaymentViewModel, onNavigateBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isEdit = viewModel.isEdit
    val refund = state.isRefund
    val pending = when {
        refund -> if (state.isTransactionPayment) state.refundable else 0.0
        state.isTransactionPayment -> state.transactionRemaining
        else -> state.cardOutstandingBalance
    }
    // Se decide antes de guardar: después el saldo ya bajó.
    val celebrate = remember { arrayOf<String?>(null) }
    val paying = MoneyMath.toMinor(state.amount.toDoubleOrNull() ?: 0.0)
    if (!state.isSaved) celebrate[0] = when {
        isEdit || refund || pending <= 0 || paying < MoneyMath.toMinor(pending) -> null
        state.isTransactionPayment -> "¡Compra liquidada!"
        else -> "¡Tarjeta en ceros!"
    }
    val gutter = Modifier.padding(horizontal = 20.dp)
    val chips = PaddingValues(horizontal = 20.dp)

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        Column(Modifier.fillMaxSize().screenInsets()) {
            SolTopBar(
                when {
                    state.kind == PaymentKind.PAYMENT -> if (isEdit) "Editar pago" else "Nuevo pago"
                    isEdit -> "Editar ${state.kind.label.lowercase()}"
                    else -> "Nueva ${state.kind.label.lowercase()}"
                }, onNavigateBack,
                subtitle = if (state.isTransactionPayment) state.transactionDescription else if (refund) "Sin contarla como pago" else "A toda la tarjeta",
            )
            AmountEntry(state.amount, when {
                state.availableCards.isNotEmpty() && state.selectedCardId == null -> if (refund) "Elige a qué tarjeta llegó" else "Elige la tarjeta que pagaste"
                refund && state.isTransactionPayment -> if (pending > 0) "Te pueden devolver hasta ${money(pending)}" else "Ya se devolvió completa"
                refund -> "Baja lo que debes y lo que gastaste"
                pending > 0 -> "Debes ${money(pending)}"
                else -> "Sin saldo pendiente"
            }, Modifier.padding(vertical = 8.dp))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SegmentedControl(PaymentKind.entries, state.kind, viewModel::selectKind, { it.label }, gutter)
                if (state.availableCards.isNotEmpty()) CardChips(state.availableCards, state.selectedCardId, viewModel::selectCard)
                if (pending > 0) LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4L to "25%", 2L to "50%", 1L to "Todo").forEach { (divisor, label) ->
                        item {
                            // Se comparan centavos: "500" y "500.00" son lo mismo.
                            val value = MoneyMath.toMinor(pending) / divisor
                            SolChip(label, paying > 0 && paying == value, { viewModel.updateAmount(MoneyMath.formatEditable(MoneyMath.fromMinor(value))) })
                        }
                    }
                }
                if (state.isInstallmentTransaction && !refund) {
                    Eyebrow("Qué estás pagando", gutter)
                    LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { SolChip("Este mes", state.paymentMode == PaymentMode.CURRENT_MONTH, { viewModel.setPaymentMode(PaymentMode.CURRENT_MONTH) }) }
                        item { SolChip("Adelantar meses", state.paymentMode == PaymentMode.PREPAY_MONTHS, { viewModel.setPaymentMode(PaymentMode.PREPAY_MONTHS, 1) }) }
                        item { SolChip("Otro monto", state.paymentMode == PaymentMode.CUSTOM_AMOUNT, { viewModel.setPaymentMode(PaymentMode.CUSTOM_AMOUNT) }) }
                    }
                    AnimatedVisibility(state.paymentMode == PaymentMode.PREPAY_MONTHS && state.installmentRemainingMonths > 0) {
                        LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.installmentRemainingMonths) { index ->
                                val months = index + 1
                                SolChip(if (months == 1) "1 mes" else "$months meses", state.prepayMonths == months, { viewModel.updatePrepayMonths(months) })
                            }
                        }
                    }
                }
                DateField(state.paymentDate, viewModel::updatePaymentDate, gutter, label = if (refund) "Fecha" else "Fecha del pago")
                if (refund && !state.isTransactionPayment) CategoryField(state.category, viewModel::updateCategory, gutter)
                SolField(state.notes, viewModel::updateNotes, "Notas (opcional)", gutter,
                    icon = SolIcons.Note, imeAction = ImeAction.Done)
            }
            FormFooter {
                NumericKeypad({ handleKeypad(it, state.amount, viewModel::updateAmount) })
                BigButton(if (isEdit) "Guardar cambios" else "Registrar ${state.kind.label.lowercase()}", viewModel::savePayment,
                    Modifier.fillMaxWidth(), enabled = !state.isLoading && !state.isSaved)
            }
        }
        SavedOverlay(state.isSaved, onNavigateBack, celebrate[0])
    }

    if (state.showExcessPaymentDialog) ConfirmDialog(
        title = "Pagas más de lo que debes",
        message = "Hay ${money(state.excessAmount)} de más. Quedarán como saldo a favor de la tarjeta.",
        confirmLabel = "Registrar así",
        onConfirm = viewModel::confirmSavePayment,
        onDismiss = viewModel::dismissExcessDialog,
    )
    state.error?.let { MessageDialog(if (refund) "Revisa los datos" else "Revisa el pago", it, viewModel::clearError) }
}
