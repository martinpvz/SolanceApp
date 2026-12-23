package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.theme.onAction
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.TransactionCategories
import com.example.solanceapp.ui.components.AmountEntry
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CategoryBadge
import com.example.solanceapp.ui.components.CategorySheet
import com.example.solanceapp.ui.components.Donut
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.NumericKeypad
import com.example.solanceapp.ui.components.ProgressBar
import com.example.solanceapp.ui.components.RowGroup
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.categoryAccent
import com.example.solanceapp.ui.components.formatPercent
import com.example.solanceapp.ui.components.handleKeypad
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.PlanningUiState
import com.example.solanceapp.viewmodel.PlanningViewModel
import java.time.ZoneId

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

    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).screenInsets()) {
        val month = FormatUtils.formatMonthYear(state.today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        SolTopBar("Presupuestos", onNavigateBack, subtitle = month.replaceFirstChar(Char::titlecase)) {
            if (free.isNotEmpty()) IconBtn(SolIcons.Add, "Agregar presupuesto", { picking = true }, filled = false)
        }
        when {
            state.isLoading -> LoadingIndicator()
            state.budgets.isEmpty() -> MessageState(
                "Ponle un tope a tus gastos", "Elige una categoría y cuánto quieres gastar al mes. Te avisamos al llegar al 80% y cuando te pases.",
                icon = SolIcons.Budget, actionLabel = "Agregar presupuesto", onAction = { picking = true },
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp + navigationBarInset())) {
                item(key = "ring") { BudgetRing(state.budgets, state.today.lengthOfMonth() - state.today.dayOfMonth + 1, Modifier.appear(0)) }
                item(key = "list") {
                    Column(Modifier.appear(1).padding(top = 20.dp)) {
                        SectionTitle("Por categoría")
                        RowGroup(state.budgets) { BudgetRow(it) { editing = it.category } }
                        Text("Una compra a meses cuenta completa en el mes en que la hiciste.", Modifier.padding(horizontal = 4.dp, vertical = 14.dp),
                            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                    }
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

@Composable
private fun levelColor(status: BudgetStatus) = when (status.level) {
    100 -> SolanceDesign.danger
    80 -> SolanceDesign.warning
    else -> categoryAccent(status.category)
}

@Composable
private fun BudgetRing(budgets: List<BudgetStatus>, daysLeft: Int, modifier: Modifier) {
    val limit = MoneyMath.sumMajor(budgets.map { it.limit })
    val spent = MoneyMath.sumMajor(budgets.map { it.spent })
    val left = MoneyMath.normalize(limit - spent)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Donut(
            if (limit > 0) (spent / limit).toFloat() else 0f, Modifier.padding(top = 8.dp).size(216.dp), strokeWidth = 20.dp,
            color = if (left < 0) SolanceDesign.danger else accentInk,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (left < 0) "Te pasaste por" else "Te quedan", color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                Text(money(kotlin.math.abs(left)), color = SolanceDesign.text, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
                Text("de ${money(limit)}", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(
            if (left > 0) "Puedes gastar ${money(MoneyMath.normalize(left / daysLeft))} al día hasta fin de mes." else "Ya usaste todo tu presupuesto del mes.",
            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun BudgetRow(status: BudgetStatus, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().springTap(onClickLabel = "Editar presupuesto", onClick = onClick).heightIn(min = 84.dp).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CategoryBadge(status.category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(status.category, Modifier.weight(1f), color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                if (status.level > 0) Icon(SolIcons.Warning, null, Modifier.padding(end = 4.dp).size(14.dp), tint = levelColor(status))
                Text(formatPercent(status.progress * 100.0), color = if (status.level > 0) levelColor(status) else SolanceDesign.textDim,
                    style = MaterialTheme.typography.titleSmall)
            }
            ProgressBar(status.progress, color = levelColor(status), height = 7.dp)
            Row {
                Text("${money(status.spent)} de ${money(status.limit)}", Modifier.weight(1f), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                Text(
                    if (status.remaining < 0) "+${money(-status.remaining)}" else "quedan ${money(status.remaining)}",
                    color = if (status.remaining < 0) SolanceDesign.danger else SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                )
            }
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
            CategoryBadge(category, size = 60.dp)
            AmountEntry(amount, "Tope al mes · llevas ${money(spent)}")
            NumericKeypad({ handleKeypad(it, amount) { next -> if (MoneyMath.isValidInput(next)) amount = next } })
            BigButton(if (current == null) "Agregar presupuesto" else "Guardar cambios", { onSave(value) }, Modifier.fillMaxWidth(),
                enabled = MoneyMath.isValidPositiveMajor(value))
            if (current != null) Box(Modifier.heightIn(min = 48.dp)) { TextLink("Quitar presupuesto", onDelete) }
        }
    }
}
