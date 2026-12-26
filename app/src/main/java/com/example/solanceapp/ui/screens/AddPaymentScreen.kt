package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.AmountScreen
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.SlideToConfirm
import com.example.solanceapp.ui.components.Celebration
import com.example.solanceapp.ui.components.CardTone
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.selection.selectable
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.ui.components.CategoryField
import com.example.solanceapp.ui.components.CardChips
import com.example.solanceapp.ui.components.SegmentedControl
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.DateField
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.NumericKeypad
import com.example.solanceapp.ui.components.SavedOverlay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.handleKeypad
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.AddPaymentViewModel
import com.example.solanceapp.viewmodel.PaymentMode

@Composable
fun AddPaymentScreen(viewModel: AddPaymentViewModel, onNavigateBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isEdit = viewModel.isEdit
    val refund = state.isRefund
    val other = state.byOther
    val pending = when {
        refund -> if (state.isTransactionPayment) state.refundable else 0.0
        other -> state.personOwes
        else -> state.cardPending
    }
    // De una compra repartida, lo tuyo no es todo lo que falta.
    val mine = if (!refund && !other && state.isTransactionPayment && state.payers.isNotEmpty()) state.personOwes else null
    // Se decide antes de guardar: después el saldo ya bajó.
    var finished by rememberSaveable { mutableStateOf(false) }
    val paying = MoneyMath.toMinor(state.amount.toDoubleOrNull() ?: 0.0)
    val covers = !isEdit && !refund && !state.toMe && state.cardPending > 0 && paying >= MoneyMath.toMinor(state.cardPending)
    if (!state.isSaved) SideEffect { finished = covers }
    val gutter = Modifier.padding(horizontal = 16.dp)
    val chips = PaddingValues(horizontal = 16.dp)
    val card = state.card
    // Sin tarjeta elegida todavía no hay color que mostrar.
    val fill = if (card != null) cardFill(card) else SolLilac
    val tone = remember(fill) { CardTone.of(fill) }

    Box(Modifier.fillMaxSize()) {
        AmountScreen(
            when {
                other -> "Pago de ${state.person}"
                state.kind == PaymentKind.PAYMENT -> if (isEdit) "Editar pago" else if (card != null) "Pagar ${card.cardNickname}" else "Nuevo pago"
                isEdit -> "Editar ${state.kind.label.lowercase()}"
                else -> "Nueva ${state.kind.label.lowercase()}"
            }, onNavigateBack, fill, state.amount,
            caption = when {
                state.availableCards.isNotEmpty() && state.selectedCardId == null -> if (refund) "Elige a qué tarjeta llegó" else "Elige la tarjeta que pagaste"
                refund && state.isTransactionPayment -> if (pending > 0) "Te pueden devolver hasta ${money(pending)}" else "Ya se devolvió completa"
                refund -> "Baja lo que debes y lo que gastaste"
                other -> if (pending > 0) "Debe ${money(pending)}" else "Ya puso su parte"
                mine != null && pending > 0 -> if (mine > 0) "Te tocan ${money(mine)} de ${money(pending)}" else "Ya pagaste lo tuyo. Faltan ${money(pending)}"
                pending > 0 -> "Debes ${money(pending)}"
                else -> "Sin saldo pendiente"
            },
            subtitle = if (state.isTransactionPayment) state.transactionDescription else if (refund) "Sin contarla como pago" else null,
            footer = {
                NumericKeypad({ handleKeypad(it, state.amount, viewModel::updateAmount) })
                SlideToConfirm(if (isEdit) "Desliza para guardar" else "Desliza para registrar",
                    if (isEdit) "Guardar cambios" else "Registrar ${state.kind.label.lowercase()}", viewModel::savePayment, enabled = !state.isLoading && !state.isSaved,
                    track = if (SolanceDesign.isDark) SolanceDesign.surfaceAlt else SolInk)
            },
        ) {
                SegmentedControl(PaymentKind.entries, state.kind, viewModel::selectKind, { it.label }, gutter)
                if (state.availableCards.isNotEmpty()) CardChips(state.availableCards, state.selectedCardId, viewModel::selectCard)
                if (!refund && state.payers.isNotEmpty()) {
                    Eyebrow("¿Quién paga?", gutter, tone.ink)
                    LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.payers) { name -> SolChip(name.ifEmpty { "Tú" }, Split.same(name, state.person), { viewModel.selectPerson(name) }) }
                    }
                }
                if (other && !isEdit) SegmentedControl(listOf(false, true), state.toMe, viewModel::setToMe, { if (it) "Me lo dio a mí" else "A la tarjeta" }, gutter)
                if (pending > 0) {
                    val total = MoneyMath.toMinor(pending)
                    val due = MoneyMath.toMinor(if (other) state.personDue else state.statementDue)
                    // Lo del corte solo tiene sentido al pagar la tarjeta y si no es ya todo lo que se debe.
                    // La mitad de un centavo no se puede pagar.
                    val ownPart = MoneyMath.toMinor(mine ?: 0.0)
                    val first = when {
                        !refund && !state.isTransactionPayment && due in 1 until total -> "Lo que vence" to due
                        ownPart in 1 until total -> "Tu parte" to ownPart
                        else -> ("La mitad" to total / 2).takeIf { it.second > 0 }
                    }
                    Row(gutter.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOfNotNull(first, (if (other && state.isTransactionPayment && !state.isInstallmentTransaction) "Su parte" else "Todo") to total).forEach { (label, value) ->
                            // Se comparan centavos: "500" y "500.00" son lo mismo.
                            AmountOption(label, MoneyMath.fromMinor(value), paying > 0 && paying == value, tone, Modifier.weight(1f).fillMaxHeight()) {
                                viewModel.updateAmount(MoneyMath.formatEditable(MoneyMath.fromMinor(value)))
                            }
                        }
                    }
                }
                if (state.isInstallmentTransaction && !refund && state.installmentRemainingMonths > 0) {
                    Eyebrow("Qué estás pagando", gutter, tone.ink)
                    LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { SolChip("Este mes", state.paymentMode == PaymentMode.CURRENT_MONTH, { viewModel.setPaymentMode(PaymentMode.CURRENT_MONTH) }) }
                        item { SolChip("Adelantar meses", state.paymentMode == PaymentMode.PREPAY_MONTHS, { viewModel.setPaymentMode(PaymentMode.PREPAY_MONTHS, 1) }) }
                        item { SolChip("Otro monto", state.paymentMode == PaymentMode.CUSTOM_AMOUNT, { viewModel.setPaymentMode(PaymentMode.CUSTOM_AMOUNT) }) }
                    }
                    AnimatedVisibility(state.paymentMode == PaymentMode.PREPAY_MONTHS && state.installmentRemainingMonths > 0) {
                        LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.installmentRemainingMonths) { index ->
                                val months = index + 1
                                SolChip(if (months == 1) "1 mes" else "$months meses", state.prepayMonths == months, { viewModel.updatePrepayMonths(months) })
                            }
                        }
                    }
                }
                DateField(state.paymentDate, viewModel::updatePaymentDate, gutter, label = if (refund) "Fecha" else "Fecha del pago")
                if (refund && !state.isTransactionPayment) CategoryField(state.category, viewModel::updateCategory, gutter)
                // Lo que te dan a ti se anota en la compra, que ya tiene sus notas.
                if (!state.toMe) SolField(state.notes, viewModel::updateNotes, "Notas (opcional)", gutter,
                    icon = SolIcons.Note, imeAction = ImeAction.Done)
        }
        val leave = { if (!viewModel.uiState.value.isUndoing) onNavigateBack() }
        if (state.isSaved && finished) Celebration(
            if (state.isTransactionPayment) "¡Pagada!" else "¡En ceros!",
            "${if (other) "${state.person} pagó" else "Pagaste"} ${money(state.amount.toDoubleOrNull() ?: 0.0)} y ${if (state.isTransactionPayment) "ya no debes nada de ${state.transactionDescription}" else "${card?.cardNickname ?: "tu tarjeta"} quedó sin deuda"}.",
            tone, leave, viewModel::undoPayment.takeIf { state.canUndo },
        ) else SavedOverlay(state.isSaved, leave,
            // Lo que te dan a ti puede repartirse entre varias compras: a mano sería largo de deshacer.
            onUndo = viewModel::undoPayment.takeIf { state.canUndo && state.toMe })
    }

    if (state.showExcessPaymentDialog) ConfirmDialog(
        title = "Pagas más de lo que debes",
        message = "Hay ${money(state.excessAmount)} de más. Quedarán como saldo a favor de la tarjeta.",
        confirmLabel = "Registrar así",
        onConfirm = viewModel::confirmSavePayment,
        onDismiss = viewModel::dismissExcessDialog,
    )
    state.error?.let { MessageDialog(if (refund) "Revisa los datos" else "Revisa el pago", it, viewModel::clearError) }
}

@Composable
private fun AmountOption(label: String, amount: Double, selected: Boolean, tone: CardTone, modifier: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) tone.ink else tone.panel, tween(SolMotion.MEDIUM), label = "optionBg")
    val ink = if (selected) tone.fill else tone.ink
    Column(
        modifier.clip(RoundedCornerShape(32.dp)).background(bg).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, color = ink, style = MaterialTheme.typography.titleSmall)
        Text(money(amount), Modifier.shrinkToFit(), color = ink, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
    }
}
