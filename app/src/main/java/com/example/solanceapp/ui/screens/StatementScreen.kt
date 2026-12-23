package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.theme.actionFill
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.screens.groupShape
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.screenInsets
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
    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).screenInsets()) {
        SolTopBar("Estado de cuenta", onNavigateBack, subtitle = card?.let { "${it.cardNickname} · ${it.lastFourDigits}" })
        when {
            state.isLoading -> LoadingIndicator()
            card == null || review == null -> MessageState("No encontramos este corte", state.error ?: "Es posible que hayas eliminado la tarjeta.",
                icon = SolIcons.Card, actionLabel = "Volver", onAction = onNavigateBack)
            else -> LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 40.dp + navigationBarInset())) {
                item(key = "periods") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.periods.take(8), key = { it.endDate }) { period ->
                            SolChip(period.periodName, period.endDate == review.period.endDate, { viewModel.selectPeriod(period) })
                        }
                    }
                }
                item(key = "totals") {
                    Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.padding(horizontal = 4.dp)) {
                            Text("Según Solance, al ${FormatUtils.formatDayMonth(review.period.endDate)} debías", color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                            MoneyDisplay(review.total, size = 76.sp, countUp = false)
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
                    SectionTitle("Movimientos", Modifier.padding(horizontal = 20.dp).padding(top = 20.dp)) {
                        if (state.checked.size < review.lines.size) TextLink("Marcar todos", viewModel::checkAll)
                    }
                    Text("Marca los que aparecen en tu estado de cuenta. Llevas ${state.checked.size} de ${review.lines.size}.", Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp),
                        color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
                }
                if (review.previousBalance != 0.0) item(key = "previous") {
                    MetricLine(if (review.previousBalance > 0) "Venía del corte anterior" else "Saldo a favor del corte anterior",
                        money(kotlin.math.abs(review.previousBalance)), Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp))
                }
                if (review.lines.isEmpty()) item(key = "empty") {
                    Text("No registraste movimientos en este corte.", Modifier.padding(horizontal = 24.dp), color = SolanceDesign.textDim,
                        style = MaterialTheme.typography.bodyMedium)
                }
                itemsIndexed(review.lines, key = { _, line -> line.key }) { index, line ->
                    Box(Modifier.padding(horizontal = 20.dp).clip(groupShape(index == 0, index == review.lines.lastIndex)).background(SolanceDesign.surface)) {
                        LineRow(line, line.key in state.checked) { viewModel.toggle(line.key) }
                        if (index > 0) SolDivider(Modifier.padding(start = 56.dp, end = 16.dp))
                    }
                }
                item(key = "finish") {
                    BigButton(if (state.finished) "Revisado" else "Terminar revisión", { viewModel.setFinished(!state.finished) },
                        Modifier.padding(horizontal = 20.dp).padding(top = 20.dp).fillMaxWidth(), icon = SolIcons.Check, outlined = state.finished)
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
    SolSurface(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(if (balanced) SolIcons.Check else SolIcons.Warning, null, Modifier.size(22.dp),
                    tint = if (balanced) SolanceDesign.positive else SolanceDesign.warning)
                Text(if (balanced) "Todo cuadra" else "Hay ${money(kotlin.math.abs(difference))} de diferencia", color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
            }
            if (!balanced) Text(
                when {
                    culprit != null -> "Es justo lo de «${culprit.title}»: quizá el banco no lo tiene en este corte."
                    difference > 0 -> "El banco cobra más. Puede faltarte una compra, o haber intereses o una comisión."
                    else -> "El banco cobra menos. Puede haber una compra repetida o un pago sin registrar."
                },
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium,
            )
            if (!balanced && culprit == null && difference > 0) TextLink("Registrar lo que falta", onAddPurchase, Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun LineRow(line: StatementLine, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { onToggle() }.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(if (checked) actionFill else SolanceDesign.surfaceAlt), contentAlignment = Alignment.Center) {
            if (checked) Icon(SolIcons.Check, null, Modifier.size(15.dp), tint = onAction)
        }
        Column(Modifier.weight(1f)) {
            Text(line.title, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line.detail, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
        Text(if (line.amount < 0) "−${money(-line.amount)}" else money(line.amount),
            color = if (line.amount < 0) SolanceDesign.positive else SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
    }
}
