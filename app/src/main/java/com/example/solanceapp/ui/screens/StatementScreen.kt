package com.example.solanceapp.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.FlatRow
import com.example.solanceapp.ui.components.LocalTone
import com.example.solanceapp.ui.components.PillButton
import com.example.solanceapp.ui.components.SlabShape
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.cardTone
import com.example.solanceapp.ui.components.fieldAndSheet
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.toneOnAction
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.AmountStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.solanceapp.ui.theme.LocalHideAmounts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.StatementLine
import com.example.solanceapp.utils.StatementReviewer
import com.example.solanceapp.viewmodel.StatementUiState
import com.example.solanceapp.viewmodel.StatementViewModel

/** El corte según Solance frente al del banco, renglón por renglón. */
@Composable
fun StatementScreen(viewModel: StatementViewModel, onNavigateBack: () -> Unit, onAddPurchase: (Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val card = state.card
    val review = state.review
    ColorScreen("Estado de cuenta", onNavigateBack, if (card != null) cardTone(card) else screenTone(SolLilac), subtitle = card?.let { "${it.cardNickname} · ${it.lastFourDigits}" }, bottom = SolanceDesign.bg) {
        when {
            state.isLoading -> LoadingIndicator()
            card == null || review == null -> MessageState("No encontramos este corte", state.error ?: "Es posible que hayas eliminado la tarjeta.",
                actionLabel = "Volver", onAction = onNavigateBack)
            else -> {
                val list = rememberLazyListState()
                val field = toneOnAction
                val sheetGutter = Modifier.padding(horizontal = 24.dp)
                LazyColumn(Modifier.fillMaxSize().imePadding().fieldAndSheet(list, 2, field, SolanceDesign.bg), list, contentPadding = PaddingValues(bottom = 40.dp + navigationBarInset())) {
                item(key = "periods") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.periods.take(8), key = { it.endDate }) { period ->
                            SolChip(period.periodName, period.endDate == review.period.endDate, { viewModel.selectPeriod(period) })
                        }
                    }
                }
                item(key = "totals") {
                    Column(Modifier.padding(horizontal = 16.dp).padding(top = 18.dp, bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.padding(horizontal = 8.dp)) {
                            Text("Según Solance, al ${FormatUtils.formatDayMonth(review.period.endDate)} debías", color = toneInk, style = MaterialTheme.typography.titleMedium)
                            MoneyDisplay(review.total, Modifier.padding(top = 8.dp, bottom = 8.dp), size = 150.sp, countUp = false)
                        }
                        // Con los montos ocultos solo se lee mientras se escribe.
                        var editing by remember { mutableStateOf(false) }
                        SolField(state.bankTotal, viewModel::updateBankTotal, "«Pago para no generar intereses» de tu banco",
                            Modifier.onFocusChanged { editing = it.hasFocus },
                            visualTransformation = if (LocalHideAmounts.current && !editing) PasswordVisualTransformation() else VisualTransformation.None,
                            placeholder = "0.00", prefix = "$", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
                        Result(state) { onAddPurchase(card.id) }
                    }
                }
                item(key = "header") {
                    Column(Modifier.background(field).clip(SlabShape).background(SolanceDesign.bg).padding(top = 26.dp)) {
                        SectionTitle("Movimientos", sheetGutter, color = SolanceDesign.text) {
                            if (state.checked.size < review.lines.size) TextLink("Marcar todos", viewModel::checkAll, color = accentInk)
                        }
                        Text("Marca los que aparecen en tu estado de cuenta. Llevas ${state.checked.size} de ${review.lines.size}.", sheetGutter.padding(bottom = 12.dp),
                            color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                        if (review.previousBalance != 0.0) CompositionLocalProvider(LocalTone provides null) {
                            MetricLine(if (review.previousBalance > 0) "Venía del corte anterior" else "Saldo a favor del corte anterior",
                                money(kotlin.math.abs(review.previousBalance)), sheetGutter.padding(bottom = 12.dp))
                        }
                        if (review.lines.isEmpty()) Text("No registraste movimientos en este corte.", sheetGutter, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
                    }
                }
                items(review.lines, key = { it.key }) { line -> CompositionLocalProvider(LocalTone provides null) { LineRow(line, line.key in state.checked, sheetGutter) { viewModel.toggle(line.key) } } }
                item(key = "finish") {
                    CompositionLocalProvider(LocalTone provides null) {
                        BigButton(if (state.finished) "Revisado" else "Terminar revisión", { viewModel.setFinished(!state.finished) },
                            sheetGutter.padding(top = 20.dp).fillMaxWidth(), icon = SolIcons.Check, outlined = state.finished)
                    }
                }
                }
            }
        }
    }
    if (card != null) state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}

@Composable
private fun Result(state: StatementUiState, onAddPurchase: () -> Unit) {
    val difference = state.difference ?: return
    val balanced = StatementReviewer.isBalanced(difference)
    val culprit = state.review?.explains(state.bankTotal.toDoubleOrNull() ?: 0.0, state.checked)
    Tile(if (balanced) SolMint else SolOrange, Modifier.fillMaxWidth(), lit = true) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (balanced) "Todo cuadra" else "Hay ${money(kotlin.math.abs(difference))} de diferencia", Modifier.weight(1f), color = toneInk, style = MaterialTheme.typography.headlineLarge)
            Icon(if (balanced) SolIcons.Check else SolIcons.Warning, null, Modifier.size(40.dp), tint = toneInk)
        }
        if (!balanced) Text(
            when {
                culprit != null -> "Es justo lo de «${culprit.title}»: quizá el banco no lo tiene en este corte."
                difference > 0 -> "El banco cobra más. Puede faltarte una compra, o haber intereses o una comisión."
                else -> "El banco cobra menos. Puede haber una compra repetida o un pago sin registrar."
            },
            Modifier.padding(top = 8.dp), color = toneInk, style = MaterialTheme.typography.titleSmall,
        )
        if (!balanced && culprit == null && difference > 0) PillButton("Registrar lo que falta", onAddPurchase, Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun LineRow(line: StatementLine, checked: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    FlatRow(
        line.title, line.detail, Modifier.toggleable(checked, role = Role.Checkbox) { onToggle() }.then(modifier),
        leading = {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(if (checked) SolMint else SolanceDesign.surface).border(2.dp, if (checked) SolMint else SolanceDesign.textDim, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                if (checked) Icon(SolIcons.Check, null, Modifier.size(24.dp), tint = SolInk)
            }
        },
    ) { Text(if (line.amount < 0) "−${money(-line.amount)}" else money(line.amount), color = SolanceDesign.text, style = AmountStyle) }
}
