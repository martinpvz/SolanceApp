package com.example.solanceapp.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.utils.BillingPeriodUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.ExpenseActionsViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Acciones rápidas sobre una compra. Sin ellas, las filas simplemente no se deslizan. */
val LocalExpenseActions = staticCompositionLocalOf<ExpenseActionsViewModel?> { null }

private val TRIGGER = 88.dp
/** Aire entre la fila y lo que se descubre detrás. */
private val SWIPE_GAP = 10.dp

/** Da a [content] las acciones rápidas y muestra sus confirmaciones. */
@Composable
fun ExpenseActionsHost(viewModel: ExpenseActionsViewModel, content: @Composable () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalExpenseActions provides viewModel, content = content)
    state.toDelete?.let { transaction ->
        ConfirmDialog(
            title = "¿Eliminar esta compra?",
            message = "${transaction.description} · ${money(transaction.amount)}\n\nSi ya le hiciste pagos, se conservan en el historial de la tarjeta. No se puede deshacer.",
            confirmLabel = "Eliminar", destructive = true, onConfirm = viewModel::confirmDelete, onDismiss = viewModel::cancel,
        )
    }
    state.toSettle?.let { (transaction, remaining) ->
        ConfirmDialog(
            title = if (transaction.isInstallment) "¿Liquidar todos los meses?" else "¿Pagarla toda tú?",
            message = "Se registrará un pago${if (transaction.isShared) " tuyo" else ""} de ${money(remaining)}, todo lo que falta de ${transaction.description}." +
                if (transaction.isShared) "\n\nLo que les toca a los demás te lo seguirán debiendo a ti. Si alguien ya pagó su parte, regístralo desde la compra." else "",
            confirmLabel = "Pagar todo", onConfirm = viewModel::confirmSettle, onDismiss = viewModel::cancel,
        )
    }
    state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}

/** Si en este momento se ofrece deshacer un pago. */
@Composable
fun expenseUndoShown(): Boolean {
    val state = LocalExpenseActions.current?.uiState?.collectAsStateWithLifecycle() ?: return false
    return state.value.undo != null
}

/** "Pagaste Starbucks", con Deshacer. */
@Composable
fun ExpenseUndoBar(modifier: Modifier = Modifier) {
    val actions = LocalExpenseActions.current ?: return
    val state by actions.uiState.collectAsStateWithLifecycle()
    val undo = state.undo
    UndoBar(undo?.let { "Pagaste ${money(it.amount)} de ${it.transaction.description}" }, actions::undo, { undo?.let(actions::clearUndo) }, modifier, id = undo)
}

/** Explica el gesto hasta que se usa por primera vez. */
@Composable
fun ExpenseSwipeHint(modifier: Modifier = Modifier) {
    val actions = LocalExpenseActions.current ?: return
    val state by actions.uiState.collectAsStateWithLifecycle()
    if (state.showHint) Text(
        "Desliza una compra a la derecha para pagarla completa o a la izquierda para eliminarla.", modifier,
        color = toneSoft, style = MaterialTheme.typography.bodyMedium,
    )
}

/**
 * Fila o mosaico de una compra que se desliza: a la derecha la paga completa, a la izquierda la elimina.
 * La fila siempre regresa a su lugar; si cambia o desaparece es porque cambiaron los datos.
 * [content] recibe un modificador con las mismas acciones para lectores de pantalla.
 */
@Composable
fun ExpenseSwipe(transaction: Transaction, remaining: Double, modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit) {
    val actions = LocalExpenseActions.current
    if (actions == null) {
        Box(modifier, propagateMinConstraints = true) { content(Modifier) }
        return
    }
    // Un pago no puede ser anterior a su compra: las de fecha futura todavía no se pagan.
    val canPay = MoneyMath.toMinor(remaining) > 0L && !BillingPeriodUtils.isBeforeCalendarDay(System.currentTimeMillis(), transaction.date)
    val pay by rememberUpdatedState { actions.pay(transaction, remaining) }
    val delete by rememberUpdatedState { actions.delete(transaction) }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val trigger = with(LocalDensity.current) { TRIGGER.toPx() }
    val offset = remember { mutableFloatStateOf(0f) }
    val settling = remember { arrayOfNulls<Job>(1) }
    val payable by rememberUpdatedState(canPay)
    fun drag(delta: Float) {
        val from = offset.floatValue
        // Pasado el punto de acción la fila opone resistencia.
        val next = from + if (abs(from) >= trigger && from * delta > 0) delta * .3f else delta
        offset.floatValue = next.coerceIn(-trigger * 1.7f, if (payable) trigger * 1.7f else 0f)
        if (abs(from) < trigger != abs(offset.floatValue) < trigger) haptics.tick()
    }
    fun settle() {
        settling[0] = scope.launch {
            animate(offset.floatValue, 0f, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { value, _ -> offset.floatValue = value }
        }
    }
    Box(
        modifier.pointerInput(trigger) {
            detectHorizontalDragGestures(
                onDragStart = { settling[0]?.cancel() },
                onDragEnd = {
                    // Pudo pagarse por otro lado mientras se deslizaba.
                    if (offset.floatValue >= trigger) { if (payable) pay() } else if (offset.floatValue <= -trigger) delete()
                    settle()
                },
                // Si Android interrumpe el gesto, nadie soltó la fila: solo regresa.
                onDragCancel = { settle() },
            ) { change, delta -> change.consume(); drag(delta) }
        },
        propagateMinConstraints = true,
    ) {
        val direction by remember { derivedStateOf { offset.floatValue.compareTo(0f) } }
        if (direction != 0) SwipeAction(direction > 0, { offset.floatValue }, trigger, Modifier.matchParentSize())
        Box(Modifier.offset { IntOffset(offset.floatValue.roundToInt(), 0) }, propagateMinConstraints = true) {
            content(Modifier.semantics {
                customActions = listOfNotNull(
                    if (canPay) CustomAccessibilityAction("Pagar completa") { pay(); true } else null,
                    CustomAccessibilityAction("Eliminar") { delete(); true },
                )
            })
        }
    }
}

/** Lo que se descubre al deslizar. Toma color pleno cuando soltar ya hace algo. */
@Composable
private fun SwipeAction(paying: Boolean, offset: () -> Float, trigger: Float, modifier: Modifier) {
    val armed by remember(trigger) { derivedStateOf { abs(offset()) >= trigger } }
    val tone = if (paying) SolMint else SolOrange
    val color by animateColorAsState(if (armed) tone else lerp(LocalTone.current?.fill ?: SolanceDesign.bg, tone, .3f), label = "swipeColor")
    val ink = if (armed) SolInk else toneInk
    Box(
        modifier.drawBehind {
            // Una pastilla completa que crece con el dedo, separada de la fila: nunca se ve cortada.
            val width = abs(offset()) - SWIPE_GAP.toPx()
            if (width > 0f) drawRoundRect(color, Offset(if (paying) 0f else size.width - width, 0f), Size(width, size.height),
                CornerRadius(minOf(24.dp.toPx(), width / 2, size.height / 2)))
        },
        contentAlignment = if (paying) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Column(
            Modifier.width(TRIGGER).fillMaxHeight().graphicsLayer {
                val width = (abs(offset()) - SWIPE_GAP.toPx()).coerceAtLeast(0f)
                val room = (width / (size.width - SWIPE_GAP.toPx())).coerceIn(0f, 1f)
                // Siempre al centro de la pastilla; crece con ella y aparece cuando ya cabe.
                translationX = (width - size.width) / 2 * if (paying) 1f else -1f
                scaleX = .6f + .4f * room; scaleY = scaleX
                alpha = ((room - .45f) / .4f).coerceIn(0f, 1f)
            },
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Icon(if (paying) SolIcons.Check else SolIcons.Delete, null, Modifier.size(26.dp), tint = ink)
            Text(if (paying) "Pagar" else "Eliminar", Modifier.padding(top = 2.dp), color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
