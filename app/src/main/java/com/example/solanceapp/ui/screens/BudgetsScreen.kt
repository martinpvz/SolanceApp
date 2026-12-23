package com.example.solanceapp.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.BigAmount
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.FillTile
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.ui.components.categoryVivid
import com.example.solanceapp.ui.components.roundMoney
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolSun
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.items
import com.example.solanceapp.ui.theme.onAction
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.TransactionCategories
import com.example.solanceapp.ui.components.AmountEntry
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CategorySheet
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.NumericKeypad
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.formatPercent
import com.example.solanceapp.ui.components.handleKeypad
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.PlanningUiState
import com.example.solanceapp.viewmodel.PlanningViewModel

@Composable
fun BudgetsScreen(viewModel: PlanningViewModel, onNavigateBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) { viewModel.onResume(); onPauseOrDispose { } }
    BudgetsContent(state, onNavigateBack, viewModel::saveBudget, viewModel::deleteBudget)
    state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}

@Composable
internal fun BudgetsContent(
    state: PlanningUiState, onNavigateBack: () -> Unit, onSave: (String, Double) -> Unit, onDelete: (String) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val free = TransactionCategories.categories.filter { category -> state.budgets.none { it.category == category } }

    val limit = MoneyMath.sumMajor(state.budgets.map { it.limit })
    val spent = MoneyMath.sumMajor(state.budgets.map { it.spent })
    val left = MoneyMath.normalize(limit - spent)
    ColorScreen("Presupuestos", onNavigateBack, screenTone(if (left < 0) SolOrange else SolMint), actions = {
        if (free.isNotEmpty()) IconBtn(SolIcons.Add, "Agregar presupuesto", { picking = true }, filled = false)
    }) {
        when {
            state.isLoading -> LoadingIndicator()
            state.budgets.isEmpty() -> MessageState(
                "Ponle un tope a tus gastos", "Elige una categoría y cuánto quieres gastar al mes. Te avisamos al llegar al 80% y cuando te pases.",
                actionLabel = "Agregar presupuesto", onAction = { picking = true },
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 48.dp + navigationBarInset()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "left") {
                    val days = state.today.lengthOfMonth() - state.today.dayOfMonth + 1
                    Column(Modifier.appear(0).padding(horizontal = 10.dp).padding(top = 6.dp, bottom = 22.dp)) {
                        Text(if (left < 0) "Te pasaste por" else "Este mes te quedan", color = toneInk, style = MaterialTheme.typography.titleMedium)
                        MoneyDisplay(kotlin.math.abs(left), Modifier.padding(top = 10.dp, bottom = 10.dp), size = 184.sp, cents = false)
                        Text(if (left > 0) "Alcanza para ${roundMoney(MoneyMath.normalize(left / days))} al día" else "Tu tope de este mes era ${roundMoney(limit)}", color = toneInk, style = MaterialTheme.typography.titleMedium)
                    }
                }
                // La que va sola al final ocupa todo el ancho.
                items(state.budgets.chunked(2), key = { row -> row.first().category }) { row ->
                    TileRow(Modifier.animateItem()) { row.forEach { BudgetTile(it, Modifier.weight(1f).fillMaxHeight()) { editing = it.category } } }
                }
                item(key = "note") {
                    Text("Una compra a meses cuenta completa en el mes en que la hiciste.", Modifier.padding(horizontal = 10.dp, vertical = 12.dp), color = toneInk, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    if (picking) CategorySheet("¿Para qué categoría?", null, { picking = false; editing = it }, { picking = false }, free)
    editing?.let { category ->
        BudgetSheet(
            category, state.budgets.firstOrNull { it.category == category },
            state.budgets.firstOrNull { it.category == category }?.spent ?: state.spentByCategory[category] ?: 0.0,
            onSave = { onSave(category, it); editing = null }, onDelete = { onDelete(category); editing = null }, onDismiss = { editing = null },
        )
    }
}

/** El color de la categoría mientras hay espacio; amarillo al acercarse al tope y naranja al pasarlo. */
internal fun budgetColor(status: BudgetStatus): Color = when (status.level) {
    100 -> SolOrange
    80 -> SolSun
    else -> categoryVivid(status.category)
}

@Composable
private fun BudgetTile(status: BudgetStatus, modifier: Modifier, onClick: () -> Unit) {
    FillTile(budgetColor(status), status.progress, modifier.heightIn(min = 212.dp), onClick, "Editar presupuesto") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(categoryIcon(status.category), null, Modifier.size(34.dp), tint = toneInk)
            Box(Modifier.weight(1f))
            if (status.level > 0) Icon(SolIcons.Warning, null, Modifier.size(26.dp), tint = toneInk)
        }
        Column(Modifier.padding(top = 18.dp)) {
            val percent = formatPercent(status.progress * 100.0)
            BigAmount(percent, size = 76.sp, color = toneInk, spoken = percent)
            Text(status.category, Modifier.padding(top = 4.dp), color = toneInk, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${money(status.spent)} de ${money(status.limit)}", color = toneInk, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            Text(if (status.remaining < 0) "+${money(-status.remaining)}" else "quedan ${money(status.remaining)}", color = toneInk, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}

@Composable
private fun BudgetSheet(
    category: String, current: BudgetStatus?, spent: Double, onSave: (Double) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit,
) {
    var amount by rememberSaveable(category) { mutableStateOf(current?.let { MoneyMath.formatEditable(it.limit) }.orEmpty()) }
    val value = amount.toDoubleOrNull() ?: 0.0
    SolSheet(category, onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AmountEntry(amount, "Tope al mes · llevas ${money(spent)}")
            NumericKeypad({ handleKeypad(it, amount) { next -> if (MoneyMath.isValidInput(next)) amount = next } })
            BigButton(if (current == null) "Agregar presupuesto" else "Guardar cambios", { onSave(value) }, Modifier.fillMaxWidth(),
                enabled = MoneyMath.isValidPositiveMajor(value))
            if (current != null) Box(Modifier.heightIn(min = 48.dp)) { TextLink("Quitar presupuesto", onDelete) }
        }
    }
}
