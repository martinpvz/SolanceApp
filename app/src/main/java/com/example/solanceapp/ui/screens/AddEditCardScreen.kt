package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolSans
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.viewmodel.AddEditCardViewModel
import com.example.solanceapp.viewmodel.CardWithStats

@Composable
fun AddEditCardScreen(
    viewModel: AddEditCardViewModel,
    onNavigateBack: () -> Unit,
    isEdit: Boolean = false,
) {
    val accent = LocalAccent.current
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onNavigateBack()
    }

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
                    Eyebrow(text = if (isEdit) "EDITAR TARJETA" else "NUEVA TARJETA")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isEdit) "Cambios" else "Nueva tarjeta",
                        color = SolanceDesign.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Live preview ──────────────────────────────────────
            val previewCard = CreditCard(
                cardNickname = uiState.cardNickname.ifBlank { "Mi tarjeta" },
                cardType = uiState.cardType,
                bankType = uiState.bankType,
                lastFourDigits = uiState.lastFourDigits.padStart(4, '0').take(4),
                creditLimit = uiState.creditLimit.toDoubleOrNull() ?: 0.0,
                cutoffDay = uiState.cutoffDay.toIntOrNull() ?: 1,
                paymentDueDay = uiState.paymentDueDay.toIntOrNull() ?: 1,
                customGradientId = uiState.customGradientId,
            )
            CreditCardView(
                cardWithStats = CardWithStats(
                    card = previewCard,
                    outstandingBalance = 0.0,
                    availableCredit = previewCard.creditLimit,
                    usagePercentage = 0f,
                ),
            )

            Spacer(Modifier.height(28.dp))

            // ── Form ──────────────────────────────────────────────
            FieldLabel("NOMBRE")
            SolField(
                value = uiState.cardNickname,
                onValueChange = viewModel::updateCardNickname,
                placeholder = "Ej: Platinum",
                accessibilityLabel = "Nombre",
                error = uiState.cardNicknameError,
            )

            Spacer(Modifier.height(16.dp))
            FieldLabel("ÚLTIMOS 4 DÍGITOS")
            SolField(
                value = uiState.lastFourDigits,
                onValueChange = viewModel::updateLastFourDigits,
                placeholder = "0000",
                accessibilityLabel = "Últimos 4 dígitos",
                keyboardType = KeyboardType.Number,
                mono = true,
                error = uiState.lastFourDigitsError,
            )

            Spacer(Modifier.height(16.dp))
            FieldLabel("BANCO")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BankType.values().toList()) { b ->
                    SolChip(
                        label = b.getDisplayName(),
                        selected = uiState.bankType == b,
                        onClick = { viewModel.updateBankType(b) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            FieldLabel("TIPO")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardType.values().forEach { t ->
                    SolChip(
                        label = t.getDisplayName(),
                        selected = uiState.cardType == t,
                        onClick = { viewModel.updateCardType(t) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            FieldLabel("COLOR")
            GradientPickerGrid(
                selected = uiState.customGradientId,
                onSelect = viewModel::updateCustomGradient,
            )

            Spacer(Modifier.height(16.dp))
            FieldLabel("LÍMITE DE CRÉDITO")
            SolField(
                value = uiState.creditLimit,
                onValueChange = viewModel::updateCreditLimit,
                placeholder = "0.00",
                accessibilityLabel = "Límite de crédito",
                keyboardType = KeyboardType.Decimal,
                mono = true,
                error = uiState.creditLimitError,
            )

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel("DÍA DE CORTE")
                    SolField(
                        value = uiState.cutoffDay,
                        onValueChange = viewModel::updateCutoffDay,
                        placeholder = "15",
                        accessibilityLabel = "Día de corte",
                        keyboardType = KeyboardType.Number,
                        mono = true,
                        error = uiState.cutoffDayError,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel("DÍA DE PAGO")
                    SolField(
                        value = uiState.paymentDueDay,
                        onValueChange = viewModel::updatePaymentDueDay,
                        placeholder = "20",
                        accessibilityLabel = "Día de pago",
                        keyboardType = KeyboardType.Number,
                        mono = true,
                        error = uiState.paymentDueDayError,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            BigButton(
                text = if (isEdit) "Guardar cambios" else "Agregar tarjeta",
                onClick = viewModel::saveCard,
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    uiState.error?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            containerColor = SolanceDesign.surface,
            titleContentColor = SolanceDesign.text,
            textContentColor = SolanceDesign.textDim,
            title = { Text("Error") },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Entendido", color = accent) }
            },
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Eyebrow(text = text)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SolField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accessibilityLabel: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    mono: Boolean = false,
    error: String? = null,
) {
    val borderColor = if (error != null) SolanceDesign.danger else SolanceDesign.line
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SolanceDesign.surface)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(LocalAccent.current),
            textStyle = TextStyle(
                color = SolanceDesign.text,
                fontFamily = if (mono) SolMono else SolSans,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = if (mono) 1.sp else 0.sp,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = accessibilityLabel },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = SolanceDesign.textFaint,
                            fontFamily = if (mono) SolMono else SolSans,
                            fontSize = 16.sp,
                        )
                    }
                    inner()
                }
            },
        )
    }
    if (error != null) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = error,
            color = SolanceDesign.danger,
            fontSize = 11.sp,
            fontFamily = SolMono,
        )
    }
}

@Composable
private fun GradientPickerGrid(
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    val allGradients = CardColorPalette.gradients
    var expanded by remember { mutableStateOf(false) }
    val collapsedCount = 12
    val showAll = expanded || allGradients.size <= collapsedCount
    val gradients = if (showAll) allGradients else allGradients.take(collapsedCount)
    val rows = (gradients.size + 2) / 3
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val spacing = 10.dp
        val cellWidth = (maxWidth - spacing * 2) / 3f
        val cellHeight = cellWidth / 1.6f
        val gridHeight = cellHeight * rows + spacing * (rows - 1).coerceAtLeast(0)
        Column(modifier = Modifier.fillMaxWidth()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeight),
            userScrollEnabled = false,
            contentPadding = PaddingValues(0.dp),
        ) {
            gridItems(gradients) { g ->
            val isSel = selected == g.id
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.6f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(g.primaryColor),
                                Color(g.secondaryColor),
                                Color(0xFF0A0A0B),
                            )
                        )
                    )
                    .border(
                        width = if (isSel) 2.dp else 1.dp,
                        color = if (isSel) Color.White else SolanceDesign.line,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .springTap { onSelect(g.id) },
                contentAlignment = Alignment.TopEnd,
            ) {
                if (isSel) {
                    Box(
                        modifier = Modifier
                            .padding(6.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(SolanceDesign.onAccent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Check,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
        }
            if (allGradients.size > collapsedCount) {
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (expanded) "Mostrar menos" else "Mostrar más colores (${allGradients.size - collapsedCount})",
                        color = SolanceDesign.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
