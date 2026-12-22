package com.example.solanceapp.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.PaymentWithContext

/** Fila de un pago. Tocarla lo edita; la papelera lo elimina. */
@Composable
fun PaymentListItem(
    detail: PaymentWithContext,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val payment = detail.payment
    Row(
        Modifier.fillMaxWidth()
            .then(if (onEdit != null) Modifier.springTap(onClickLabel = "Editar pago", onClick = onEdit) else Modifier)
            .heightIn(min = 72.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(SolanceDesign.positive.copy(alpha = .14f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Payments, null, Modifier.size(20.dp), tint = SolanceDesign.positive) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(money(payment.amount), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
            Text(
                listOf(FormatUtils.formatDayMonthYear(payment.date), detail.relatedTransaction?.description ?: "Pago general")
                    .joinToString(" · "),
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (payment.notes.isNotBlank()) Text(payment.notes, color = SolanceDesign.textDim,
                style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onDelete != null) IconBtn(Icons.Outlined.Delete, "Eliminar pago", onDelete, filled = false, tint = SolanceDesign.textDim)
    }
}
