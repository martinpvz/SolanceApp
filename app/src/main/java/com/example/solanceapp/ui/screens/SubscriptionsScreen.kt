package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.PillButton
import com.example.solanceapp.ui.components.RowGroup
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.cardAccent
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.RecurringPlanner
import com.example.solanceapp.viewmodel.HomeAlert
import com.example.solanceapp.viewmodel.PlanningUiState
import com.example.solanceapp.viewmodel.PlanningViewModel
import com.example.solanceapp.viewmodel.RecurringItem
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

@Composable
fun SubscriptionsScreen(viewModel: PlanningViewModel, onNavigateBack: () -> Unit, onAdd: () -> Unit, onEdit: (Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) { viewModel.onResume(); onPauseOrDispose { } }
    SubscriptionsContent(state, onNavigateBack, onAdd, onEdit, viewModel::acceptSuggestion, viewModel::dismissSuggestion, viewModel::acceptPrice, viewModel::dismissAlert)
    state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}

@Composable
internal fun SubscriptionsContent(
    state: PlanningUiState,
    onNavigateBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onAccept: (RecurringItem) -> Unit,
    onReject: (RecurringItem) -> Unit,
    onAcceptPrice: (HomeAlert.Price) -> Unit = {},
    onIgnorePrice: (HomeAlert.Price) -> Unit = {},
) {
    val active = state.recurring.filter { it.expense.active }.sortedBy { it.expense.nextDate }
    val paused = state.recurring.filterNot { it.expense.active }
    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).screenInsets()) {
        SolTopBar("Suscripciones", onNavigateBack) { IconBtn(SolIcons.Add, "Agregar suscripción", onAdd) }
        when {
            state.isLoading -> LoadingIndicator()
            state.recurring.isEmpty() && state.suggestions.isEmpty() -> MessageState(
                "Ten tus suscripciones a la vista", "Agrega Netflix, el gimnasio o cualquier cargo que se repita. Te decimos cuánto suman al mes y cuándo se cobran.",
                icon = SolIcons.Subscription, actionLabel = "Agregar suscripción", onAction = onAdd,
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp + navigationBarInset())) {
                if (state.recurring.isNotEmpty()) {
                    item(key = "total") {
                        Column(Modifier.appear(0).padding(horizontal = 4.dp)) {
                            Text("Pagas al mes", color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                            MoneyDisplay(state.monthlyCost, integerSize = 44.sp, decimalSize = 22.sp)
                            Text("${money(MoneyMath.normalize(state.monthlyCost * 12))} al año · ${active.size} ${if (active.size == 1) "activa" else "activas"}",
                                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    item(key = "calendar") { TwoWeeks(active.map { it.expense }, state.today, Modifier.appear(1).padding(top = 20.dp)) }
                }
                val rises = state.alerts.filterIsInstance<HomeAlert.Price>()
                if (rises.isNotEmpty()) item(key = "rises") {
                    AlertSection(rises, Modifier.animateItem(), "Subieron de precio", gutter = 0.dp, { onAcceptPrice(it as HomeAlert.Price) }) { onIgnorePrice(it as HomeAlert.Price) }
                }
                if (state.suggestions.isNotEmpty()) item(key = "suggestions") {
                    Column(Modifier.animateItem().padding(top = 24.dp)) {
                        SectionTitle("¿También son suscripciones?")
                        Text("Estas compras se repiten en tu historial.", Modifier.padding(bottom = 12.dp), color = SolanceDesign.textDim,
                            style = MaterialTheme.typography.bodyMedium)
                        RowGroup(state.suggestions) { item -> SuggestionRow(item, { onAccept(item) }, { onReject(item) }) }
                    }
                }
                if (active.isNotEmpty()) item(key = "active") {
                    Column(Modifier.animateItem().padding(top = 24.dp)) {
                        SectionTitle("Próximos cobros")
                        RowGroup(active) { SubscriptionRow(it, state.today) { onEdit(it.expense.id) } }
                    }
                }
                if (paused.isNotEmpty()) item(key = "paused") {
                    Column(Modifier.animateItem().padding(top = 24.dp)) {
                        SectionTitle("En pausa")
                        RowGroup(paused) { SubscriptionRow(it, state.today) { onEdit(it.expense.id) } }
                    }
                }
            }
        }
    }
}

/** Las próximas dos semanas con el logotipo de lo que se cobra cada día. */
@Composable
private fun TwoWeeks(expenses: List<RecurringExpense>, today: LocalDate, modifier: Modifier) {
    val end = today.plusDays(13)
    val byDay = expenses.flatMap { expense -> RecurringPlanner.occurrences(expense, today, end).map { it to expense } }.groupBy({ it.first }, { it.second })
    val total = MoneyMath.sumMajor(byDay.values.flatten().map { it.amount })
    SolSurface(modifier.fillMaxWidth(), padded = false) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (total > 0) "${money(total)} en las próximas dos semanas" else "Sin cobros en las próximas dos semanas",
                Modifier.padding(horizontal = 8.dp, vertical = 2.dp), color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
            repeat(2) { week ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { index ->
                        val date = today.plusDays(week * 7L + index)
                        val charges = byDay[date].orEmpty()
                        val description = if (charges.isEmpty()) "${date.dayOfMonth}, sin cobros"
                        else "${date.dayOfMonth}: ${charges.joinToString { it.description }}"
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                .background(if (date == today) SolanceDesign.surfaceAlt else SolanceDesign.surface).padding(vertical = 8.dp)
                                .clearAndSetSemantics { contentDescription = description },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, FormatUtils.mexicanLocale), color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
                            Text("${date.dayOfMonth}", color = if (charges.isEmpty() && date != today) SolanceDesign.textDim else SolanceDesign.text,
                                style = MaterialTheme.typography.titleSmall)
                            Box(Modifier.heightIn(min = 26.dp), contentAlignment = Alignment.Center) {
                                charges.take(2).forEachIndexed { i, expense ->
                                    MerchantBadge(expense.description, expense.category, Modifier.offset(x = ((i - (minOf(charges.size, 2) - 1) / 2f) * 12).dp), size = 26.dp)
                                }
                                if (charges.isEmpty()) Box(Modifier.size(4.dp).clip(CircleShape).background(if (date == today) LocalAccent.current else SolanceDesign.lineStrong))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionRow(item: RecurringItem, today: LocalDate, onClick: () -> Unit) {
    val expense = item.expense
    val days = (expense.nextDate - today.toEpochDay()).toInt()
    val date = LocalDate.ofEpochDay(expense.nextDate).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    Row(
        Modifier.fillMaxWidth().springTap(onClickLabel = "Editar suscripción", onClick = onClick).heightIn(min = 76.dp).padding(vertical = 12.dp)
            .alpha(if (expense.active) 1f else .6f),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MerchantBadge(expense.description, expense.category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(expense.description, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.card?.let { Box(Modifier.size(7.dp).clip(CircleShape).background(cardAccent(it.customGradientId))) }
                Text(
                    listOfNotNull(
                        item.card?.lastFourDigits,
                        if (expense.active) "${FormatUtils.relativeDays(days)} · ${FormatUtils.formatDayMonth(date)}" else "sin registrar cobros",
                    ).joinToString(" · "),
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(money(expense.amount), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(expense.frequency.short(), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal fun RecurringFrequency.short() = when (this) {
    RecurringFrequency.WEEKLY -> "a la semana"
    RecurringFrequency.MONTHLY -> "al mes"
    RecurringFrequency.BIMONTHLY -> "cada 2 meses"
    RecurringFrequency.YEARLY -> "al año"
}

@Composable
private fun SuggestionRow(item: RecurringItem, onAccept: () -> Unit, onReject: () -> Unit) {
    val expense = item.expense
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MerchantBadge(expense.description, expense.category)
        Column(Modifier.weight(1f).padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(expense.description, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${money(expense.amount)} ${expense.frequency.short()}", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        PillButton("Agregar", onAccept)
        IconBtn(SolIcons.Close, "No es suscripción", onReject, Modifier.width(36.dp), filled = false, tint = SolanceDesign.textDim)
    }
}
