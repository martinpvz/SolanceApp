package com.example.solanceapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.PaymentWithContext
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun PaymentListItem(
    detail: PaymentWithContext,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    showDivider: Boolean = true
) {
    val payment = detail.payment
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", java.util.Locale.forLanguageTag("es-MX")) }
    val formattedDate = dateFormatter.format(Date(payment.date))

    androidx.compose.foundation.layout.Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatPaymentCurrency(payment.amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        detail.relatedTransaction?.let { transaction ->
            Text(
                text = "Aplicado a: ${transaction.description}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } ?: Text(
            text = "Pago general",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (payment.notes.isNotBlank()) {
            Text(
                text = payment.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }

        if (onEdit != null || onDelete != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                onEdit?.let {
                    ColoredActionButton(
                        label = "Editar",
                        color = MaterialTheme.colorScheme.primary,
                        onClick = it
                    )
                }
                onDelete?.let {
                    ColoredActionButton(
                        label = "Eliminar",
                        color = MaterialTheme.colorScheme.error,
                        onClick = it
                    )
                }
            }
        }

        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
        }
    }
}

@Composable
private fun ColoredActionButton(label: String, color: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Spacer(
            modifier = Modifier
                .size(6.dp)
                .background(color = color, shape = CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label)
    }
}

private fun formatPaymentCurrency(value: Double): String {
    return FormatUtils.formatCurrency(value)
}
