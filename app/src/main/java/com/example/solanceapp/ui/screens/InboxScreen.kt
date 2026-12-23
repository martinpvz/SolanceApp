package com.example.solanceapp.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.PillButton
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.UndoBar
import com.example.solanceapp.ui.components.cardAccent
import com.example.solanceapp.ui.components.tick
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.PendingPurchase
import com.example.solanceapp.viewmodel.PlanningViewModel
import com.example.solanceapp.viewmodel.PlanningUiState
import kotlinx.coroutines.delay

@Composable
fun InboxScreen(viewModel: PlanningViewModel, onNavigateBack: () -> Unit, onReview: (Long) -> Unit, onOpenSettings: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) { viewModel.onResume(); onPauseOrDispose { } }
    InboxContent(state, onNavigateBack, { onReview(it.purchase.id) }, viewModel::save, viewModel::dismiss, viewModel::undo,
        { state.undo?.let(viewModel::clearUndo) }, onOpenSettings)
    state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}

@Composable
internal fun InboxContent(
    state: PlanningUiState,
    onNavigateBack: () -> Unit,
    onReview: (PendingPurchase) -> Unit,
    onSave: (PendingPurchase) -> Unit,
    onDismiss: (PendingPurchase) -> Unit,
    onUndo: () -> Unit,
    onUndoTimeout: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        Column(Modifier.fillMaxSize().screenInsets()) {
            SolTopBar("Por revisar", onNavigateBack, subtitle = when (state.pending.size) {
                0 -> null
                1 -> "1 compra detectada"
                else -> "${state.pending.size} compras detectadas"
            })
            when {
                state.isLoading -> LoadingIndicator()
                state.pending.isEmpty() -> MessageState(
                    "Todo al día", "Cuando tu banco o Google Wallet avisen de una compra, aparecerá aquí para que la confirmes.",
                    icon = SolIcons.Inbox, actionLabel = "Configurar detección", onAction = onOpenSettings,
                )
                else -> LazyColumn(
                    Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 100.dp + navigationBarInset()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.pending, key = { it.purchase.id }) { item ->
                        PendingCard(item, Modifier.animateItem(), { onReview(item) }, { onSave(item) }, { onDismiss(item) })
                    }
                    item(key = "hint") {
                        Text("Desliza a la derecha para guardar o a la izquierda para descartar.", Modifier.appear(2).padding(horizontal = 4.dp, vertical = 4.dp),
                            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        UndoBar(state.undo?.message, onUndo, onUndoTimeout, Modifier.align(Alignment.BottomCenter), id = state.undo)
    }
}

@Composable
private fun PendingCard(item: PendingPurchase, modifier: Modifier, onReview: () -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val latest by rememberUpdatedState(item)
    val save by rememberUpdatedState(onSave)
    val dismiss by rememberUpdatedState(onDismiss)
    val density = LocalDensity.current
    // Una posible repetida nunca se guarda con un gesto: hay que decidirlo con el botón.
    val swipeSaves = item.canSave && item.duplicateOf == null
    // No se guarda con la lista: una compra que vuelve con Deshacer debe volver en su sitio.
    val swipe = remember {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, density, { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> (latest.canSave && latest.duplicateOf == null).also { if (it) { haptics.tick(); save() } }
                SwipeToDismissBoxValue.EndToStart -> true.also { haptics.tick(); dismiss() }
                SwipeToDismissBoxValue.Settled -> true
            }
        }, { it * .4f })
    }
    // Si no se pudo guardar, la tarjeta regresa en lugar de quedarse en blanco.
    LaunchedEffect(swipe.currentValue) {
        if (swipe.currentValue != SwipeToDismissBoxValue.Settled) { delay(1_200); swipe.reset() }
    }
    SwipeToDismissBox(
        swipe, enableDismissFromStartToEnd = swipeSaves, modifier = modifier.clip(RoundedCornerShape(SolanceDesign.radius)),
        backgroundContent = {
            val saving = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val color by animateColorAsState(
                when (swipe.dismissDirection) {
                    SwipeToDismissBoxValue.StartToEnd -> SolanceDesign.positive
                    SwipeToDismissBoxValue.EndToStart -> SolanceDesign.danger
                    SwipeToDismissBoxValue.Settled -> SolanceDesign.bg
                }, label = "swipe",
            )
            if (swipe.dismissDirection != SwipeToDismissBoxValue.Settled) Row(
                Modifier.fillMaxSize().background(color).padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (saving) Arrangement.Start else Arrangement.End,
            ) {
                val ink = SolanceDesign.onColor(color)
                Icon(if (saving) SolIcons.Check else SolIcons.Delete, null, Modifier.size(26.dp), tint = ink)
            }
        },
    ) { PendingBody(item, onReview, onSave, onDismiss) }
}

@Composable
private fun PendingBody(item: PendingPurchase, onReview: () -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    val purchase = item.purchase
    SolSurface(Modifier.fillMaxWidth(), padded = false, onClick = onReview) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                MerchantBadge(purchase.merchant, purchase.category, size = 50.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(purchase.merchant, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.card?.let { Box(Modifier.size(7.dp).clip(CircleShape).background(cardAccent(it.customGradientId))) }
                        Text(
                            listOf(
                                item.card?.cardNickname ?: "Sin tarjeta",
                                whenText(purchase.postedAt),
                            ).joinToString(" · "),
                            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(detectedAmount(item), color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    if (purchase.installmentMonths > 0) Text("a ${purchase.installmentMonths} MSI", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                }
            }
            val warning = when {
                item.duplicateOf != null -> "Parece la misma que registraste el ${FormatUtils.formatDayMonth(item.duplicateOf.date)}."
                !purchase.isMxn -> "Está en ${purchase.currencyCode}: escribe cuánto fue en pesos."
                else -> null
            }
            if (warning != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(SolIcons.Warning, null, Modifier.size(16.dp), tint = SolanceDesign.warning)
                Text(warning, color = SolanceDesign.warning, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                PillButton("Descartar", onDismiss, tonal = true)
                when {
                    !item.canSave -> PillButton("Completar", onReview)
                    item.duplicateOf != null -> PillButton("Es otra, guardar", onSave)
                    else -> PillButton("Guardar", onSave, icon = SolIcons.Check)
                }
            }
        }
    }
}

private fun whenText(postedAt: Long): String {
    val time = FormatUtils.formatTime(postedAt)
    return when (val days = FormatUtils.daysUntil(postedAt)) {
        0 -> time
        -1 -> "ayer"
        else -> FormatUtils.relativeDays(days)
    }
}
