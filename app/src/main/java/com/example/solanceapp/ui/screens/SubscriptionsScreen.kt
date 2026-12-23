package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.CompactText
import com.example.solanceapp.ui.components.FlatRow
import com.example.solanceapp.ui.components.IconBadge
import com.example.solanceapp.ui.components.StillAmount
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.merchantIcon
import com.example.solanceapp.ui.components.roundMoney
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneAction
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.toneOnAction
import com.example.solanceapp.ui.components.tonePanel
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolPink
import com.example.solanceapp.ui.theme.SolSky
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.SolLime
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.items
import com.example.solanceapp.ui.theme.AmountStyle
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.navigationBarInset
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
    // Cada una conserva su color aunque cambie el orden de los cobros.
    val colors = remember(state.recurring) { state.recurring.sortedBy { it.expense.id }.mapIndexed { index, item -> item.expense.id to tileColors[index % tileColors.size] }.toMap() }
    ColorScreen("Suscripciones", onNavigateBack, screenTone(SolLilac), actions = { IconBtn(SolIcons.Add, "Agregar suscripción", onAdd, filled = false) }) {
        when {
            state.isLoading -> LoadingIndicator()
            state.recurring.isEmpty() && state.suggestions.isEmpty() -> MessageState(
                "Ten tus suscripciones a la vista", "Agrega Netflix, el gimnasio o cualquier cargo que se repita. Te decimos cuánto suman al mes y cuándo se cobran.",
                actionLabel = "Agregar suscripción", onAction = onAdd,
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 48.dp + navigationBarInset()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.recurring.isNotEmpty()) item(key = "total") {
                    Column(Modifier.appear(0).padding(horizontal = 10.dp).padding(top = 6.dp, bottom = 20.dp)) {
                        Text("Pagas al mes", color = toneInk, style = MaterialTheme.typography.titleMedium)
                        MoneyDisplay(state.monthlyCost, Modifier.padding(vertical = 10.dp), size = 184.sp, cents = false)
                        Text("${roundMoney(MoneyMath.normalize(state.monthlyCost * 12))} al año por ${active.size} ${if (active.size == 1) "activa" else "activas"}", color = toneInk, style = MaterialTheme.typography.titleMedium)
                    }
                }
                val rises = state.alerts.filterIsInstance<HomeAlert.Price>()
                if (rises.isNotEmpty()) item(key = "rises") {
                    AlertTiles(rises, Modifier.animateItem(), 0.dp, { onAcceptPrice(it as HomeAlert.Price) }) { onIgnorePrice(it as HomeAlert.Price) }
                }
                active.firstOrNull()?.let { next ->
                    item(key = "next") { NextCharge(next, state.today, colors.getValue(next.expense.id), Modifier.animateItem()) { onEdit(next.expense.id) } }
                }
                items(active.drop(1).chunked(2), key = { row -> "row${row.first().expense.id}" }) { row ->
                    TileRow(Modifier.animateItem()) {
                        row.forEach { ChargeTile(it, state.today, colors.getValue(it.expense.id), Modifier.weight(1f).fillMaxHeight()) { onEdit(it.expense.id) } }
                    }
                }
                if (active.isNotEmpty()) item(key = "calendar") { TwoWeeks(active.map { it.expense }, state.today, Modifier.appear(1).padding(top = 18.dp)) }
                if (state.suggestions.isNotEmpty()) {
                    item(key = "suggestions") { SectionTitle("¿También son suscripciones?", Modifier.padding(horizontal = 10.dp).padding(top = 22.dp)) }
                    items(state.suggestions, key = { "suggestion${it.expense.description}${it.expense.cardId}" }) { item ->
                        SuggestionRow(item, Modifier.animateItem().padding(start = 10.dp), { onAccept(item) }) { onReject(item) }
                    }
                }
                if (paused.isNotEmpty()) {
                    item(key = "paused") { SectionTitle("En pausa", Modifier.padding(horizontal = 10.dp).padding(top = 22.dp)) }
                    items(paused, key = { "paused${it.expense.id}" }) { item ->
                        FlatRow(item.expense.description, "No se registra ni suma", Modifier.animateItem().padding(horizontal = 10.dp), { onEdit(item.expense.id) }, "Editar suscripción",
                            leading = { IconBadge(SolIcons.Pause, tonePanel) }) { Text(money(item.expense.amount), color = toneInk, style = AmountStyle, maxLines = 1) }
                    }
                }
            }
        }
    }
}

private val tileColors = listOf(SolPink, SolSun, SolMint, SolSky, SolOrange, SolLime)

@Composable
private fun whenCharged(expense: RecurringExpense, today: LocalDate): String {
    val date = LocalDate.ofEpochDay(expense.nextDate).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return "${FormatUtils.relativeDays((expense.nextDate - today.toEpochDay()).toInt()).replaceFirstChar(Char::titlecase)}, el ${FormatUtils.formatDayMonth(date)}"
}

/** El siguiente cobro, en grande. */
@Composable
private fun NextCharge(item: RecurringItem, today: LocalDate, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val expense = item.expense
    Tile(color, modifier.fillMaxWidth(), onClick = onClick, onClickLabel = "Editar suscripción") {
        Row {
            Column(Modifier.weight(1f)) {
                Text("Sigue ${expense.description}", color = toneInk, style = MaterialTheme.typography.headlineLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(whenCharged(expense, today), color = toneInk, style = MaterialTheme.typography.titleSmall)
            }
            Icon(merchantIcon(expense.description, expense.category), null, Modifier.size(72.dp).graphicsLayer { rotationZ = 10f }, tint = toneInk)
        }
        StillAmount(expense.amount, 104.sp, toneInk, Modifier.padding(top = 16.dp, bottom = 4.dp))
        Text(listOfNotNull(expense.frequency.short(), item.card?.cardNickname).joinToString(" · "), color = toneInk, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun ChargeTile(item: RecurringItem, today: LocalDate, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val expense = item.expense
    Tile(color, modifier.heightIn(min = 176.dp), onClick = onClick, onClickLabel = "Editar suscripción") {
        Icon(merchantIcon(expense.description, expense.category), null, Modifier.size(34.dp), tint = toneInk)
        Column(Modifier.padding(top = 18.dp)) {
            StillAmount(expense.amount, 60.sp, toneInk)
            Text(expense.description, Modifier.padding(top = 5.dp), color = toneInk, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(whenCharged(expense, today), color = toneInk, style = MaterialTheme.typography.bodySmall)
            if (expense.frequency != RecurringFrequency.MONTHLY) Text(expense.frequency.short(), color = toneInk, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Las próximas dos semanas: los días con cobro van llenos y con el icono de lo que se cobra. */
@Composable
private fun TwoWeeks(expenses: List<RecurringExpense>, today: LocalDate, modifier: Modifier) {
    val end = today.plusDays(13)
    val byDay = expenses.flatMap { expense -> RecurringPlanner.occurrences(expense, today, end).map { it to expense } }.groupBy({ it.first }, { it.second })
    val total = MoneyMath.sumMajor(byDay.values.flatten().map { it.amount })
    Column(modifier.padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (total > 0) "${roundMoney(total)} en las próximas dos semanas" else "Sin cobros en las próximas dos semanas",
            Modifier.padding(horizontal = 4.dp).semantics { heading() }, color = toneInk, style = MaterialTheme.typography.headlineSmall)
        CompactText {
            repeat(2) { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(7) { index ->
                        val date = today.plusDays(week * 7L + index)
                        val charges = byDay[date].orEmpty()
                        val description = if (charges.isEmpty()) "${date.dayOfMonth}, sin cobros" else "${date.dayOfMonth}: ${charges.joinToString { it.description }}"
                        val ink = if (charges.isEmpty()) toneInk else toneOnAction
                        Column(
                            Modifier.weight(1f).clearAndSetSemantics { contentDescription = description }.clip(RoundedCornerShape(18.dp))
                                .background(if (charges.isEmpty()) tonePanel else toneAction).height(72.dp).padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(if (date == today) "hoy" else date.dayOfWeek.getDisplayName(TextStyle.SHORT, FormatUtils.mexicanLocale).removeSuffix("."), color = ink, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            if (charges.isEmpty()) Text("${date.dayOfMonth}", color = ink, style = MaterialTheme.typography.headlineSmall)
                            else Icon(merchantIcon(charges.first().description, charges.first().category), null, Modifier.size(26.dp), tint = ink)
                        }
                    }
                }
            }
        }
    }
}

internal fun RecurringFrequency.short() = when (this) {
    RecurringFrequency.WEEKLY -> "a la semana"
    RecurringFrequency.MONTHLY -> "al mes"
    RecurringFrequency.BIMONTHLY -> "cada 2 meses"
    RecurringFrequency.YEARLY -> "al año"
}

/** Una compra que se repite en el historial y podría ser una suscripción. */
@Composable
private fun SuggestionRow(item: RecurringItem, modifier: Modifier, onAccept: () -> Unit, onReject: () -> Unit) {
    val expense = item.expense
    FlatRow(expense.description, "${money(expense.amount)} ${expense.frequency.short()}", modifier, leading = { MerchantBadge(expense.description, expense.category, fill = tonePanel) }) {
        Row {
            PillButton("Agregar", onAccept)
            IconBtn(SolIcons.Close, "No es suscripción", onReject, filled = false)
        }
    }
}
