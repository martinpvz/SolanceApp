package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.BigAmount
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.TileShape
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.litTone
import com.example.solanceapp.ui.components.merchantIcon
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.tonePanel
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolSun
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.items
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
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.PillButton
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.UndoBar
import com.example.solanceapp.ui.components.tick
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.utils.DetectedCardMatcher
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
    Box(Modifier.fillMaxSize()) {
        ColorScreen("Por revisar", onNavigateBack, if (state.pending.isEmpty()) screenTone(SolMint) else litTone(SolSun)) {
            when {
                state.isLoading -> LoadingIndicator()
                state.pending.isEmpty() -> MessageState(
                    "Todo al día", "Cuando tu banco o Google Wallet avisen de una compra, aparecerá aquí para que la confirmes.",
                    actionLabel = "Configurar detección", onAction = onOpenSettings,
                )
                else -> LazyColumn(
                    Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 100.dp + navigationBarInset()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "count") {
                        Row(Modifier.padding(horizontal = 10.dp).padding(top = 6.dp, bottom = 18.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            BigAmount("${state.pending.size}", size = 184.sp, color = toneInk, spoken = "${state.pending.size}")
                            Text(if (state.pending.size == 1) "compra\ndetectada" else "compras\ndetectadas", color = toneInk, style = MaterialTheme.typography.headlineLarge)
                        }
                    }
                    items(state.pending, key = { it.purchase.id }) { item ->
                        PendingCard(item, Modifier.animateItem(), { onReview(item) }, { onSave(item) }, { onDismiss(item) })
                    }
                    item(key = "hint") {
                        Text("Desliza a la derecha para guardar o a la izquierda para descartar.", Modifier.appear(2).padding(horizontal = 10.dp, vertical = 8.dp),
                            color = toneInk, style = MaterialTheme.typography.titleSmall)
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
        swipe, enableDismissFromStartToEnd = swipeSaves, modifier = modifier.clip(TileShape),
        backgroundContent = {
            val saving = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val color by animateColorAsState(
                when (swipe.dismissDirection) {
                    SwipeToDismissBoxValue.StartToEnd -> SolMint
                    SwipeToDismissBoxValue.EndToStart -> SolOrange
                    SwipeToDismissBoxValue.Settled -> SolSun
                }, label = "swipe",
            )
            if (swipe.dismissDirection != SwipeToDismissBoxValue.Settled) Row(
                Modifier.fillMaxSize().background(color).padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (saving) Arrangement.Start else Arrangement.End,
            ) {
                Icon(if (saving) SolIcons.Check else SolIcons.Delete, null, Modifier.size(44.dp), tint = SolInk)
            }
        },
    ) { PendingBody(item, onReview, onSave, onDismiss) }
}

@Composable
private fun PendingBody(item: PendingPurchase, onReview: () -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    val purchase = item.purchase
    Tile(if (item.card != null) cardFill(item.card) else SolLilac, Modifier.fillMaxWidth(), lit = true, onClick = onReview, onClickLabel = "Revisar compra") {
        Row {
            Column(Modifier.weight(1f)) {
                Text(purchase.merchant, color = toneInk, style = MaterialTheme.typography.headlineLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${listOfNotNull(item.card?.cardNickname ?: "Sin tarjeta", DetectedCardMatcher.holder(item.card, purchase.cardLastDigits)).joinToString(" · ")} · ${whenText(purchase.postedAt)}", color = toneInk, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(merchantIcon(purchase.merchant, purchase.category), null, Modifier.size(56.dp).graphicsLayer { rotationZ = 10f }, tint = toneInk)
        }
        val amount = detectedAmount(item)
        BigAmount(amount, Modifier.padding(top = 16.dp), size = 92.sp, color = toneInk, spoken = amount)
        if (purchase.installmentMonths > 0) Text("a ${purchase.installmentMonths} MSI", Modifier.padding(top = 4.dp), color = toneInk, style = MaterialTheme.typography.titleSmall)
        val warning = when {
            item.duplicateOf != null -> "Parece la misma que registraste el ${FormatUtils.formatDayMonth(item.duplicateOf.date)}."
            !purchase.isMxn -> "Está en ${purchase.currencyCode}: escribe cuánto fue en pesos."
            else -> null
        }
        if (warning != null) Row(
            Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tonePanel).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(SolIcons.Warning, null, Modifier.size(24.dp), tint = toneInk)
            Text(warning, color = toneInk, style = MaterialTheme.typography.titleSmall)
        }
        Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                !item.canSave -> PillButton("Completar", onReview, Modifier.weight(1.3f), fill = true)
                item.duplicateOf != null -> PillButton("Es otra, guardar", onSave, Modifier.weight(1.3f), fill = true)
                else -> PillButton("Guardar", onSave, Modifier.weight(1.3f), icon = SolIcons.Check, fill = true)
            }
            PillButton("Descartar", onDismiss, Modifier.weight(1f), tonal = true, fill = true)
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
