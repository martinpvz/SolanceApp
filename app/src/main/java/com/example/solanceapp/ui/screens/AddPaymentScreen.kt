package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.DateField
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.AddPaymentViewModel
import com.example.solanceapp.viewmodel.PaymentMode

@Composable
fun AddPaymentScreen(
    viewModel: AddPaymentViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val isEdit = viewModel.isEdit
    val accent = LocalAccent.current

    LaunchedEffect(uiState.isSaved) { if (uiState.isSaved) onNavigateBack() }

    Scaffold(containerColor = SolanceDesign.bg, contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Top bar
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    onClick = onNavigateBack,
                )
                Spacer(Modifier.padding(start = 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Eyebrow(
                        text = when {
                            isEdit && uiState.isTransactionPayment -> "EDITAR PAGO PARCIAL"
                            isEdit -> "EDITAR PAGO"
                            uiState.isTransactionPayment -> "PAGO PARCIAL"
                            else -> "NUEVO PAGO"
                        }
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (uiState.isTransactionPayment) "Transacción" else "Pago",
                        color = SolanceDesign.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Hero amount ───────────────────────────────────────
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Eyebrow(text = "PAGO MXN")
                    Spacer(Modifier.height(10.dp))
                    com.example.solanceapp.ui.components.HeavyAmount(
                        text = "$" + (uiState.amount.ifBlank { "0" }),
                        color = accent,
                        fontSize = 56.sp,
                        letterSpacing = (-2.4).sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    val refAmount = if (uiState.isTransactionPayment)
                        uiState.transactionRemaining else uiState.cardOutstandingBalance
                    Text(
                        text = "de ${FormatUtils.formatCurrency(refAmount)} pendiente",
                        color = SolanceDesign.textDim,
                        fontFamily = SolMono,
                        fontSize = 12.sp,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Quick percentages ─────────────────────────────────
            val refForQuick = if (uiState.isTransactionPayment)
                uiState.transactionRemaining else uiState.cardOutstandingBalance
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.25 to "25%", 0.5 to "50%", 1.0 to "Total").forEach { (pct, label) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SolanceDesign.surface)
                            .border(1.dp, SolanceDesign.line, RoundedCornerShape(12.dp))
                            .springTap {
                                val cents = MoneyMath.toMinor(refForQuick)
                                val fraction = when (pct) {
                                    0.25 -> cents / 4L
                                    0.5 -> cents / 2L
                                    else -> cents
                                }
                                viewModel.updateAmount(MoneyMath.formatInput(MoneyMath.fromMinor(fraction)))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = accent,
                            fontFamily = SolMono,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // ── MSI mode chips (only when applicable) ─────────────
            if (uiState.isInstallmentTransaction) {
                Spacer(Modifier.height(16.dp))
                Eyebrow(text = "MODO DE PAGO MSI")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SolChip(
                        label = "Mes actual",
                        selected = uiState.paymentMode == PaymentMode.CURRENT_MONTH,
                        onClick = { viewModel.setPaymentMode(PaymentMode.CURRENT_MONTH) },
                        activeColor = accent,
                    )
                    SolChip(
                        label = "Prepago",
                        selected = uiState.paymentMode == PaymentMode.PREPAY_MONTHS,
                        onClick = { viewModel.setPaymentMode(PaymentMode.PREPAY_MONTHS, 1) },
                        activeColor = accent,
                    )
                    SolChip(
                        label = "Personalizado",
                        selected = uiState.paymentMode == PaymentMode.CUSTOM_AMOUNT,
                        onClick = { viewModel.setPaymentMode(PaymentMode.CUSTOM_AMOUNT) },
                        activeColor = accent,
                    )
                }
                if (uiState.paymentMode == PaymentMode.PREPAY_MONTHS &&
                    uiState.installmentRemainingMonths > 0
                ) {
                    Spacer(Modifier.height(10.dp))
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.installmentRemainingMonths) { index ->
                            val months = index + 1
                            SolChip(
                                label = if (months == 1) "1 mes" else "$months meses",
                                selected = uiState.prepayMonths == months,
                                onClick = { viewModel.updatePrepayMonths(months) },
                                activeColor = accent,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            DateField(
                value = uiState.paymentDate,
                onValueChange = viewModel::updatePaymentDate,
                label = "Fecha del pago",
            )

            Spacer(Modifier.height(12.dp))
            SolTextInput(
                value = uiState.notes,
                onValueChange = viewModel::updateNotes,
                placeholder = "Notas (opcional)",
            )

            Spacer(Modifier.height(20.dp))

            // ── Numeric keypad ────────────────────────────────────
            NumericKeypad(
                onPress = { key -> handleKeypad(key, uiState.amount, viewModel::updateAmount) },
            )

            Spacer(Modifier.height(20.dp))
            BigButton(
                text = if (isEdit) "Guardar cambios" else "Confirmar pago",
                onClick = viewModel::savePayment,
                color = accent,
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    // Excess payment dialog
    if (uiState.showExcessPaymentDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissExcessDialog,
            containerColor = SolanceDesign.surface,
            titleContentColor = SolanceDesign.text,
            textContentColor = SolanceDesign.textDim,
            title = { Text("Pago en exceso") },
            text = {
                Text(
                    "El monto excede el saldo pendiente por " +
                            FormatUtils.formatCurrency(uiState.excessAmount) +
                            ". El excedente quedará como saldo a favor de la tarjeta. ¿Continuar?"
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmSavePayment) {
                    Text("Continuar", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissExcessDialog) {
                    Text("Cancelar", color = SolanceDesign.textDim)
                }
            },
        )
    }

    uiState.error?.let { err ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            containerColor = SolanceDesign.surface,
            titleContentColor = SolanceDesign.text,
            textContentColor = SolanceDesign.textDim,
            title = { Text("Error") },
            text = { Text(err) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) {
                    Text("Entendido", color = accent)
                }
            },
        )
    }
}
