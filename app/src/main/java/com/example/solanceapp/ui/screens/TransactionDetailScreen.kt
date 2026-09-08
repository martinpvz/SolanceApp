package com.example.solanceapp.ui.screens

import androidx.compose.animation.*
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.ui.theme.*
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.TransactionDetailViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailScreen(
    viewModel: TransactionDetailViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit,
    onEditTransaction: (Long, Long) -> Unit,
    onAddPayment: (Long, Long) -> Unit,
    onEditPayment: (Long, Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMarkAsPaidDialog by remember { mutableStateOf(false) }
    var paymentToDelete by remember { mutableStateOf<Payment?>(null) }

    Scaffold(
        containerColor = com.example.solanceapp.ui.theme.SolanceDesign.bg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.example.solanceapp.ui.components.IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    onClick = onNavigateBack,
                )
                Spacer(modifier = Modifier.padding(start = 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    com.example.solanceapp.ui.components.Eyebrow(text = "DETALLE")
                    Spacer(modifier = Modifier.padding(top = 2.dp))
                    Text(
                        text = "Transacción",
                        color = com.example.solanceapp.ui.theme.SolanceDesign.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    )
                }
                com.example.solanceapp.ui.components.IconBtn(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "Editar transacción",
                    onClick = {
                        uiState.card?.let { card ->
                            uiState.transaction?.let { transaction ->
                                onEditTransaction(card.id, transaction.id)
                            }
                        }
                    },
                )
                Spacer(modifier = Modifier.padding(start = 8.dp))
                com.example.solanceapp.ui.components.IconBtn(
                    icon = Icons.Default.Delete,
                    contentDescription = "Eliminar transacción",
                    onClick = { showDeleteDialog = true },
                    tint = com.example.solanceapp.ui.theme.SolanceDesign.danger,
                )
            }
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (uiState.transaction == null || uiState.card == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Transacción no encontrada",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val transaction = uiState.transaction!!
            val card = uiState.card!!

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                // Tarjeta principal con información de la transacción
                item {
                    TransactionHeaderCard(
                        transaction = transaction,
                        card = card,
                        totalPaid = uiState.totalPaid,
                        generalPaid = uiState.generalPaid,
                        remainingAmount = uiState.remainingAmount,
                        onToggleMarkAsPaid = { showMarkAsPaidDialog = true }
                    )
                }

                // Información detallada
                item {
                    TransactionDetailsCard(transaction = transaction)
                }

                // Información de MSI si aplica
                if (transaction.isInstallment) {
                    item {
                        InstallmentDetailsCard(
                            transaction = transaction,
                            totalPaid = uiState.totalPaid,
                        )
                    }
                }

                // Sección de pagos
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pagos vinculados (${uiState.payments.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        
                        if (uiState.remainingAmount > 0.0) {
                            FilledTonalButton(
                                onClick = { onAddPayment(card.id, transaction.id) }
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Agregar pago")
                            }
                        }
                    }
                }

                if (uiState.generalPaid > 0.0) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        text = "Pago general conciliado",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${FormatUtils.formatCurrency(uiState.generalPaid)} de los pagos generales de esta tarjeta se aplicaron por antigüedad a esta compra.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.payments.isEmpty() && uiState.generalPaid <= 0.0) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No hay pagos registrados",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.payments) { payment ->
                        PaymentItemCard(
                            payment = payment,
                            onEdit = { onEditPayment(card.id, payment.id) },
                            onDelete = { paymentToDelete = payment }
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    // Diálogo de confirmación para eliminar transacción
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Eliminar transacción") },
            text = {
                Text(
                    "La compra se eliminará. Los pagos reales asociados se conservarán " +
                        "en el historial general de la tarjeta. Esta acción no se puede deshacer."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransaction(onSuccess = onNavigateBack)
                        showDeleteDialog = false
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Dinero apartado es solo una ayuda visual; nunca modifica el saldo bancario.
    if (showMarkAsPaidDialog) {
        val isMarkedAsPaid = uiState.transaction?.markedAsPaid ?: false
        AlertDialog(
            onDismissRequest = { showMarkAsPaidDialog = false },
            title = {
                Text(if (isMarkedAsPaid) "Quitar dinero apartado" else "Marcar dinero apartado")
            },
            text = {
                Text(
                    if (isMarkedAsPaid) {
                        "¿Deseas quitar la marca de dinero apartado?"
                    } else {
                        "Esto indica que ya separaste el dinero para pagarla. Es solo visual: no registra un pago ni reduce el saldo de la tarjeta."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.toggleMarkAsPaid()
                        showMarkAsPaidDialog = false
                    }
                ) {
                    Text(if (isMarkedAsPaid) "Quitar marca" else "Marcar apartado")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMarkAsPaidDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Diálogo para eliminar pago
    paymentToDelete?.let { payment ->
        AlertDialog(
            onDismissRequest = { paymentToDelete = null },
            title = { Text("Eliminar pago") },
            text = {
                Text("¿Estás seguro de que deseas eliminar este pago de ${FormatUtils.formatCurrency(payment.amount)}?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePayment(payment.id)
                        paymentToDelete = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    uiState.error?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("No se completó la operación") },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Entendido") }
            },
        )
    }
}

@Composable
private fun TransactionHeaderCard(
    transaction: Transaction,
    card: com.example.solanceapp.data.model.CreditCard,
    totalPaid: Double,
    generalPaid: Double,
    remainingAmount: Double,
    onToggleMarkAsPaid: () -> Unit
) {
    val categoryIcon = getCategoryIcon(transaction.category)
    val categoryColor = com.example.solanceapp.ui.components.categoryAccent(transaction.category)
    val isFullyPaid = remainingAmount <= 0.0
    val isMarkedAsPaid = transaction.markedAsPaid

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isFullyPaid -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                isMarkedAsPaid -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Ícono y título
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = CircleShape,
                    color = categoryColor.copy(alpha = 0.2f)
                ) {
                    Icon(
                        imageVector = categoryIcon,
                        contentDescription = transaction.category,
                        modifier = Modifier.padding(16.dp),
                        tint = categoryColor
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transaction.description,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = transaction.category,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Estado de pago
                when {
                    isFullyPaid -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "Completada",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    isMarkedAsPaid -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    "Apartado",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Montos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AmountDetail(
                    label = "Monto total",
                    amount = transaction.amount,
                    icon = Icons.Default.ShoppingCart,
                    color = MaterialTheme.colorScheme.primary
                )

                if (totalPaid > 0.0) {
                    AmountDetail(
                        label = if (generalPaid > 0.0) "Pagado / conciliado" else "Pagado",
                        amount = totalPaid,
                        icon = Icons.Default.CheckCircle,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            if (remainingAmount > 0.0) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Pendiente por pagar",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatCurrency(remainingAmount),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (!isFullyPaid) {
                OutlinedButton(
                    onClick = onToggleMarkAsPaid,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (isMarkedAsPaid) Icons.Default.Close else Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isMarkedAsPaid) "Quitar dinero apartado" else "Marcar dinero apartado"
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionDetailsCard(transaction: Transaction) {
    val dateFormat = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-MX"))
    val timeFormat = SimpleDateFormat("HH:mm", Locale.forLanguageTag("es-MX"))
    val date = Date(transaction.date)

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Información detallada",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            HorizontalDivider()

            DetailRow(
                icon = Icons.Default.CalendarToday,
                label = "Fecha",
                value = dateFormat.format(date)
            )

            DetailRow(
                icon = Icons.Default.AccessTime,
                label = "Hora",
                value = timeFormat.format(date)
            )

            DetailRow(
                icon = Icons.Default.Category,
                label = "Categoría",
                value = transaction.category
            )

            if (transaction.notes.isNotBlank()) {
                DetailRow(
                    icon = Icons.AutoMirrored.Filled.Notes,
                    label = "Notas",
                    value = transaction.notes,
                    isMultiline = true
                )
            }

            if (transaction.markedAsPaid && transaction.markedAsPaidDate != null) {
                val markedDate = Date(transaction.markedAsPaidDate!!)
                DetailRow(
                    icon = Icons.Default.CheckCircle,
                    label = "Dinero apartado el",
                    value = dateFormat.format(markedDate)
                )
            }
        }
    }
}

@Composable
private fun InstallmentDetailsCard(
    transaction: Transaction,
    totalPaid: Double,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
                Text(
                    text = "Meses Sin Intereses (MSI)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            HorizontalDivider()

            DetailRow(
                icon = Icons.Default.CalendarToday,
                label = "Plazo",
                value = "${transaction.installmentMonths} meses"
            )

            val firstInstallment = InstallmentManager.getInstallmentTargetAmount(transaction, 1)
            val finalInstallment = InstallmentManager.getInstallmentTargetAmount(
                transaction,
                transaction.installmentMonths,
            )
            DetailRow(
                icon = Icons.Default.AttachMoney,
                label = "Pago mensual",
                value = if (firstInstallment == finalInstallment) {
                    FormatUtils.formatCurrency(firstInstallment)
                } else {
                    "${FormatUtils.formatCurrency(firstInstallment)} · última ${FormatUtils.formatCurrency(finalInstallment)}"
                }
            )

            // Progreso de pagos
            val appliedByMonth = InstallmentManager.appliedInstallmentAmounts(transaction, totalPaid)
            val paidMonths = InstallmentManager.fullyPaidMonths(transaction, totalPaid)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Progreso",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$paidMonths / ${transaction.installmentMonths} meses",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    LinearProgressIndicator(
                        progress = { paidMonths.toFloat() / transaction.installmentMonths },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.tertiary,
                    )

                    val remainingMonths = transaction.installmentMonths - paidMonths
                    if (remainingMonths > 0) {
                        Text(
                            text = "$remainingMonths ${if (remainingMonths == 1) "mes" else "meses"} restantes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "¡Todos los meses completados! 🎉",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Lista de pagos por mes
            if (appliedByMonth.any { MoneyMath.toMinor(it) > 0L }) {
                Text(
                    text = "Detalle por mes",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )

                appliedByMonth.forEachIndexed { index, monthTotal ->
                    if (MoneyMath.toMinor(monthTotal) <= 0L) return@forEachIndexed
                    val month = index + 1
                    val monthTotalMinor = MoneyMath.toMinor(monthTotal)
                    val targetAmount = InstallmentManager.getInstallmentTargetAmount(transaction, month)
                    val isPaid = monthTotalMinor >= MoneyMath.toMinor(targetAmount)

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = if (isPaid) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (isPaid) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (isPaid) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = "Mes $month",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = if (isPaid) {
                                    FormatUtils.formatCurrency(monthTotal)
                                } else {
                                    "${FormatUtils.formatCurrency(monthTotal)} / ${FormatUtils.formatCurrency(targetAmount)}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isPaid) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentItemCard(
    payment: Payment,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("es-MX"))
    val date = Date(payment.date)

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Icon(
                    Icons.Default.AttachMoney,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = FormatUtils.formatCurrency(payment.amount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = dateFormat.format(date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (payment.notes.isNotBlank()) {
                    Text(
                        text = payment.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 2
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Editar",
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Eliminar",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AmountDetail(
    label: String,
    amount: Double,
    icon: ImageVector,
    color: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = FormatUtils.formatCurrency(amount),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    isMultiline: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = if (isMultiline) Alignment.Top else Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun getCategoryIcon(category: String): ImageVector {
    return when (category) {
        "Comida y Bebidas" -> Icons.Default.Restaurant
        "Supermercado" -> Icons.Default.ShoppingCart
        "Transporte" -> Icons.Default.DirectionsCar
        "Entretenimiento" -> Icons.Default.Movie
        "Servicios" -> Icons.Default.Build
        "Salud" -> Icons.Default.MedicalServices
        "Ropa y Accesorios" -> Icons.Default.ShoppingBag
        "Educación" -> Icons.Default.School
        "Tecnología" -> Icons.Default.Laptop
        "Viajes" -> Icons.Default.Flight
        "Hogar" -> Icons.Default.Home
        else -> Icons.Default.AttachMoney
    }
}
