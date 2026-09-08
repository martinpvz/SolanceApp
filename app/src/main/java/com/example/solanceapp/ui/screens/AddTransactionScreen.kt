package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.model.TransactionCategories
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.DateField
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.categoryAccent
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolSans
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.viewmodel.AddTransactionViewModel

@Composable
fun AddTransactionScreen(
    viewModel: AddTransactionViewModel,
    onNavigateBack: () -> Unit,
    isEdit: Boolean = false,
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSaved) { if (uiState.isSaved) onNavigateBack() }

    val accent = LocalAccent.current

    Scaffold(containerColor = SolanceDesign.bg) { padding ->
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
                    Eyebrow(text = if (isEdit) "EDITAR COMPRA" else "NUEVA COMPRA")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isEdit) "Editar" else "Compra",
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
                    Eyebrow(text = "MONTO MXN")
                    Spacer(Modifier.height(10.dp))
                    com.example.solanceapp.ui.components.HeavyAmount(
                        text = "$" + (uiState.amount.ifBlank { "0" }),
                        color = accent,
                        fontSize = 56.sp,
                        letterSpacing = (-2.4).sp,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Card selector ─────────────────────────────────────
            if (uiState.availableCards.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.availableCards) { card ->
                        val isSel = uiState.selectedCardId == card.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSel) accent.copy(alpha = 0.13f)
                                    else SolanceDesign.surface
                                )
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) accent else SolanceDesign.line,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .springTap { viewModel.selectCard(card) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Spacer(Modifier.padding(start = 8.dp))
                            Text(
                                text = "${card.bankType.getDisplayName()} · ${card.lastFourDigits}",
                                color = SolanceDesign.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // ── Categories ────────────────────────────────────────
            Eyebrow(text = "CATEGORÍA")
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TransactionCategories.categories) { c ->
                    SolChip(
                        label = c,
                        selected = uiState.category == c,
                        onClick = { viewModel.updateCategory(c) },
                        activeColor = categoryAccent(c),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ── Description ───────────────────────────────────────
            SolTextInput(
                value = uiState.description,
                onValueChange = viewModel::updateDescription,
                placeholder = "¿Dónde compraste?",
            )

            Spacer(Modifier.height(16.dp))

            DateField(
                value = uiState.transactionDate,
                onValueChange = viewModel::updateTransactionDate,
                label = "Fecha de compra",
                enabled = !uiState.hasInstallmentPayments,
            )

            Spacer(Modifier.height(12.dp))
            SolTextInput(
                value = uiState.notes,
                onValueChange = viewModel::updateNotes,
                placeholder = "Notas (opcional)",
            )

            if (uiState.hasInstallmentPayments) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "El monto, la fecha y el plan MSI quedan protegidos porque esta compra ya tiene pagos. Puedes editar su descripción, categoría y notas.",
                    color = SolanceDesign.textDim,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }

            Spacer(Modifier.height(16.dp))

            // ── MSI toggle ────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolanceDesign.surface)
                    .border(1.dp, SolanceDesign.line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Meses sin intereses",
                        color = SolanceDesign.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (uiState.isInstallment) {
                        Text(
                            text = "${uiState.installmentMonths} meses · " +
                                    "$%.2f/mes".format(uiState.installmentMonthlyAmount),
                            color = accent,
                            fontFamily = SolMono,
                            fontSize = 11.sp,
                        )
                    }
                }
                Switch(
                    checked = uiState.isInstallment,
                    onCheckedChange = viewModel::toggleInstallment,
                    modifier = Modifier.semantics { contentDescription = "Meses sin intereses" },
                    enabled = !uiState.hasInstallmentPayments,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SolanceDesign.onAccent,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = SolanceDesign.textFaint,
                        uncheckedTrackColor = SolanceDesign.surfaceAlt,
                    ),
                )
            }

            if (uiState.isInstallment) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(3, 6, 9, 12, 18, 24)) { months ->
                        SolChip(
                            label = "${months}m",
                            selected = uiState.installmentMonths == months,
                            onClick = {
                                if (!uiState.hasInstallmentPayments) {
                                    viewModel.updateInstallmentMonths(months)
                                }
                            },
                            activeColor = accent,
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Numeric keypad ────────────────────────────────────
            if (!uiState.hasInstallmentPayments) {
                NumericKeypad(
                    onPress = { key -> handleKeypad(key, uiState.amount, viewModel::updateAmount) },
                )
            }

            Spacer(Modifier.height(20.dp))
            BigButton(
                text = if (isEdit) "Guardar cambios" else "Registrar compra",
                onClick = viewModel::saveTransaction,
                color = accent,
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading,
            )
            Spacer(Modifier.height(24.dp))
        }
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

@Composable
internal fun NumericKeypad(onPress: (String) -> Unit) {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "back")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SolanceDesign.surface)
                            .border(1.dp, SolanceDesign.line, RoundedCornerShape(14.dp))
                            .semantics {
                                contentDescription = if (k == "back") "Borrar" else "Tecla $k"
                            }
                            .springTap { onPress(k) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (k == "back") {
                            Icon(
                                Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "borrar",
                                tint = SolanceDesign.textDim,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(
                                text = k,
                                color = SolanceDesign.text,
                                fontFamily = SolMono,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun handleKeypad(key: String, current: String, set: (String) -> Unit) {
    when (key) {
        "back" -> set(if (current.length <= 1) "" else current.dropLast(1))
        "." -> if (!current.contains(".")) set(if (current.isEmpty()) "0." else "$current.")
        else -> set(if (current == "0" || current.isEmpty()) key else current + key)
    }
}

@Composable
internal fun SolTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SolanceDesign.surface)
            .border(1.dp, SolanceDesign.line, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(accent),
            textStyle = TextStyle(
                color = SolanceDesign.text,
                fontFamily = SolSans,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = placeholder },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = SolanceDesign.textFaint,
                            fontSize = 16.sp,
                        )
                    }
                    inner()
                }
            },
        )
    }
}
