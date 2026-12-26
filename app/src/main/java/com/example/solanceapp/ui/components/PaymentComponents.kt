package com.example.solanceapp.ui.components

import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.AmountStyle
import com.example.solanceapp.data.model.CreditCard
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.viewmodel.PaymentWithContext

/**
 * Fila de un pago. Tocarla lo edita; la papelera lo elimina. Con [card], además dice a qué
 * tarjeta fue: es para el historial de todas las tarjetas.
 */
@Composable
fun PaymentListItem(
    detail: PaymentWithContext,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    card: CreditCard? = null,
    showDate: Boolean = true,
    title: String? = null,
) {
    val payment = detail.payment
    val purchase = detail.relatedTransaction?.description
    // Lo que no es un pago siempre dice qué es.
    val general = if (payment.isPayment) "Pago general" else listOfNotNull(payment.kind.label, payment.category).joinToString(" · ")
    val linked = purchase?.let { if (payment.isPayment) it else "${payment.kind.label} · $it" }
    FlatRow(
        lead = payment.person, title = title ?: card?.cardNickname ?: linked ?: general,
        detail = listOfNotNull(dayText(payment.date).takeIf { showDate }, card?.let { "•• ${it.lastFourDigits}" },
            (linked ?: general).takeIf { card != null }, payment.notes.takeIf { it.isNotBlank() }).joinToString(" · "),
        onClick = onEdit, onClickLabel = "Editar ${payment.kind.label.lowercase()}",
        leading = {
            IconBadge(when (payment.kind) {
                PaymentKind.PAYMENT -> SolIcons.Payment
                PaymentKind.REFUND -> SolIcons.Undo
                PaymentKind.CASHBACK -> SolIcons.Gift
            }, tileFill(if (card != null) cardFill(card) else SolMint))
        },
    ) {
        Text(money(payment.amount), color = toneInk, style = AmountStyle, maxLines = 1)
        if (onDelete != null) IconBtn(SolIcons.Delete, "Eliminar ${payment.kind.label.lowercase()}", onDelete, filled = false, tint = toneSoft)
    }
}

/** Confirma el borrado diciendo qué se borra y qué le pasa al saldo. */
@Composable
fun DeletePaymentDialog(payment: Payment, onConfirm: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    title = if (payment.isPayment) "¿Eliminar este pago?" else "¿Eliminar esta ${payment.kind.label.lowercase()}?",
    message = "El saldo de la tarjeta subirá ${money(payment.amount)}.",
    confirmLabel = "Eliminar", destructive = true, onConfirm = onConfirm, onDismiss = onDismiss,
)

/** Las devoluciones se cuentan aparte: no son dinero que pagaste. */
@Composable
fun RefundsNote(amount: Double, text: String = "Además, %s en devoluciones y bonificaciones") {
    if (amount > 0) Text(text.format(money(amount)), Modifier.padding(top = 4.dp), color = toneInk, style = MaterialTheme.typography.bodyMedium)
}
