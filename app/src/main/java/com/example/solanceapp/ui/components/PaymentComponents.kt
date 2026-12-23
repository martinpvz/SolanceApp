package com.example.solanceapp.ui.components

import com.example.solanceapp.data.model.CreditCard
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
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
    Row(
        Modifier.fillMaxWidth()
            .then(if (onEdit != null) Modifier.springTap(onClickLabel = "Editar ${payment.kind.label.lowercase()}", onClick = onEdit) else Modifier)
            .heightIn(min = 72.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconBadge(when (payment.kind) {
            PaymentKind.PAYMENT -> SolIcons.Payment
            PaymentKind.REFUND -> SolIcons.Undo
            PaymentKind.CASHBACK -> SolIcons.Gift
        }, SolanceDesign.positive)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title ?: card?.cardNickname ?: linked ?: general, color = SolanceDesign.text,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (card != null) Box(Modifier.size(7.dp).clip(CircleShape).background(cardAccent(card.customGradientId)))
                Text(
                    listOfNotNull(
                        card?.lastFourDigits, FormatUtils.formatDayMonthYear(payment.date).takeIf { showDate },
                        (linked ?: general).takeIf { card != null }, payment.notes.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(money(payment.amount), color = SolanceDesign.positive, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        if (onDelete != null) IconBtn(SolIcons.Delete, "Eliminar ${payment.kind.label.lowercase()}", onDelete, filled = false, tint = SolanceDesign.textDim)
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
    if (amount > 0) Text(text.format(money(amount)), Modifier.padding(top = 4.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
}
