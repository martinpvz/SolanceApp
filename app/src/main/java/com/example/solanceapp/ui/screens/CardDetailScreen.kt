package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.ui.components.Donut
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.StatBlock
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.CardDetailViewModel
import com.example.solanceapp.viewmodel.CardWithStats
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CardDetailScreen(
    viewModel: CardDetailViewModel,
    onNavigateBack: () -> Unit,
    onAddTransaction: (Long) -> Unit,
    onAddPayment: (Long) -> Unit,
    onViewPayments: (Long, Long, Long) -> Unit,
    onEditCard: (Long) -> Unit = {},
    onViewTransactionDetail: (Long, Long) -> Unit = { _, _ -> },
) {
    val accent = LocalAccent.current
    val uiState by viewModel.uiState.collectAsState()
    var showDeleteCardDialog by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val onlyLive = uiState.filters.paymentStatus == com.example.solanceapp.viewmodel.PaymentStatusFilter.NOT_PAID

    Scaffold(containerColor = SolanceDesign.bg) { padding ->
        when {
            uiState.isLoading && uiState.card == null -> LoadingIndicator(
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            uiState.card == null -> Text(
                text = uiState.error ?: "Tarjeta no encontrada",
                modifier = Modifier.padding(padding).padding(20.dp),
                color = SolanceDesign.danger,
            )
            else -> {
                val card = uiState.card!!
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(bottom = 40.dp),
                ) {
                    item {
                        DetailTopBar(
                            title = card.cardNickname,
                            subtitle = "${card.bankType.getDisplayName()} · •${card.lastFourDigits}",
                            onBack = onNavigateBack,
                            onEdit = { onEditCard(card.id) },
                            onDelete = { showDeleteCardDialog = true },
                        )
                    }
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                            CreditCardView(
                                cardWithStats = CardWithStats(
                                    card = card,
                                    outstandingBalance = uiState.outstandingBalance,
                                    availableCredit = uiState.availableCredit,
                                    usagePercentage = uiState.usagePercentage,
                                    creditBalance = uiState.creditBalance,
                                    overLimitAmount = uiState.overLimitAmount,
                                ),
                            )
                        }
                    }
                    item {
                        // Hero balance
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Eyebrow(text = "SALDO ACTUAL")
                            Spacer(Modifier.height(10.dp))
                            com.example.solanceapp.ui.components.HeavyAmount(
                                text = FormatUtils.formatCurrency(uiState.outstandingBalance),
                                color = accent,
                                fontSize = 56.sp,
                                letterSpacing = (-2.4).sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            if (card.creditLimit > 0) {
                                Text(
                                    text = "de ${FormatUtils.formatCurrency(card.creditLimit)} · " +
                                            FormatUtils.formatCurrency(uiState.availableCredit) + " disponible",
                                    color = SolanceDesign.textDim,
                                    fontFamily = SolMono,
                                    fontSize = 12.sp,
                                )
                            } else {
                                Text(
                                    text = "Sin límite de crédito configurado",
                                    color = SolanceDesign.textFaint,
                                    fontFamily = SolMono,
                                    fontSize = 12.sp,
                                )
                            }
                            if (uiState.creditBalance > 0.0) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Saldo a favor ${FormatUtils.formatCurrency(uiState.creditBalance)}",
                                    color = SolanceDesign.emerald,
                                    fontFamily = SolMono,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (uiState.overLimitAmount > 0.0) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Excedido por ${FormatUtils.formatCurrency(uiState.overLimitAmount)}",
                                    color = SolanceDesign.danger,
                                    fontFamily = SolMono,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    item {
                        // Donut + advice
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                            SolSurface {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Donut(
                                        progress = (uiState.usagePercentage / 100f).coerceIn(0f, 1f),
                                        color = accent,
                                        modifier = Modifier.size(110.dp),
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = if (card.creditLimit > 0) "${uiState.usagePercentage.toInt()}%" else "—",
                                                color = SolanceDesign.text,
                                                fontFamily = SolMono,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                            Text(
                                                text = if (card.creditLimit > 0) "USO" else "SIN LÍMITE",
                                                color = SolanceDesign.textFaint,
                                                fontFamily = SolMono,
                                                fontSize = 9.sp,
                                                letterSpacing = 1.4.sp,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.padding(start = 18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Uso de crédito",
                                            color = SolanceDesign.text,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = when {
                                                card.creditLimit <= 0 -> "Configura un límite para ver tu uso de crédito"
                                                uiState.usagePercentage > 70f -> "Alto · considera bajar consumo"
                                                uiState.usagePercentage > 40f -> "Saludable"
                                                else -> "Excelente — mantienes bajo uso"
                                            },
                                            color = SolanceDesign.textDim,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        // Cutoff / Payment dates
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DateTile(
                                label = "CORTE",
                                accent = accent,
                                day = card.cutoffDay,
                                nextDate = uiState.nextCutoffDate,
                                modifier = Modifier.weight(1f),
                            )
                            DateTile(
                                label = "PAGO",
                                accent = accent,
                                day = card.paymentDueDay,
                                nextDate = uiState.nextPaymentDate,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        // Action buttons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BigButton(
                                text = "Compra",
                                onClick = { onAddTransaction(card.id) },
                                color = accent,
                                icon = Icons.Default.Add,
                                modifier = Modifier.weight(1f),
                            )
                            BigButton(
                                text = "Pago",
                                onClick = { onAddPayment(card.id) },
                                color = accent,
                                icon = Icons.Default.AddCard,
                                outlined = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        // Statement summary
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            SectionTitle(
                                text = if (uiState.statementIsClosed) {
                                    "ESTADO DE CUENTA"
                                } else {
                                    "PRÓXIMO ESTADO DE CUENTA"
                                }
                            )
                        }
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                            SolSurface {
                                Column {
                                    StatBlock(
                                        label = "PARA NO GENERAR INTERESES",
                                        value = FormatUtils.formatCurrency(uiState.currentPeriodBalance),
                                        valueColor = accent,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    if (uiState.statementIsClosed && uiState.statementPaymentsAfterClose > 0.0) {
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            StatBlock(
                                                label = "SALDO AL CORTE",
                                                value = FormatUtils.formatCurrency(uiState.statementClosingBalance),
                                                modifier = Modifier.weight(1f),
                                            )
                                            StatBlock(
                                                label = "PAGOS DESPUÉS DEL CORTE",
                                                value = FormatUtils.formatCurrency(uiState.statementPaymentsAfterClose),
                                                valueColor = SolanceDesign.emerald,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        Spacer(Modifier.height(14.dp))
                                    }
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        StatBlock(
                                            label = "CIERRE",
                                            value = uiState.currentPeriod?.endDate?.let(FormatUtils::formatShortDate) ?: "—",
                                            modifier = Modifier.weight(1f),
                                        )
                                        StatBlock(
                                            label = "FECHA LÍMITE",
                                            value = uiState.currentPeriod?.paymentDueDate?.let(FormatUtils::formatShortDate) ?: "—",
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                            SolSurface {
                                Column {
                                    Eyebrow(text = "CICLO ABIERTO")
                                    Spacer(Modifier.height(10.dp))
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                    StatBlock(
                                        label = "CARGOS",
                                        value = FormatUtils.formatCurrency(uiState.currentPeriodPurchases),
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatBlock(
                                        label = "PAGOS",
                                        value = FormatUtils.formatCurrency(uiState.currentPeriodPayments),
                                        valueColor = accent,
                                        modifier = Modifier.weight(1f),
                                    )
                                    }
                                    TextButton(
                                        onClick = {
                                            uiState.openCyclePeriod?.let { period ->
                                                onViewPayments(card.id, period.startDate, period.endDate)
                                            }
                                        },
                                        modifier = Modifier.align(Alignment.End),
                                    ) {
                                        Text("Ver historial de pagos", color = accent)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Eyebrow(
                                text = "TRANSACCIONES · ${uiState.filteredTransactionDetails.size}",
                                modifier = Modifier.weight(1f).padding(start = 4.dp),
                            )
                            // Muestra únicamente movimientos con saldo pendiente.
                            FilterPillButton(
                                icon = Icons.Default.FlashOn,
                                label = "Pendientes",
                                active = onlyLive,
                                onClick = {
                                    val newStatus = if (onlyLive)
                                        com.example.solanceapp.viewmodel.PaymentStatusFilter.ALL
                                    else
                                        com.example.solanceapp.viewmodel.PaymentStatusFilter.NOT_PAID
                                    viewModel.updateFilters(uiState.filters.copy(paymentStatus = newStatus))
                                },
                            )
                            Spacer(Modifier.size(8.dp))
                            FilterPillButton(
                                icon = Icons.Default.Tune,
                                label = null,
                                active = (uiState.filters.selectedCategory != null ||
                                        uiState.filters.selectedPeriod != null ||
                                        uiState.filters.sortOption != com.example.solanceapp.viewmodel.TransactionSortOption.DATE_DESC),
                                onClick = { showFilterSheet = true },
                            )
                        }
                    }
                    val txDetails = uiState.filteredTransactionDetails
                    if (txDetails.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (uiState.transactionDetails.isEmpty()) {
                                        "Sin transacciones aún"
                                    } else {
                                        "No hay movimientos con estos filtros"
                                    },
                                    color = SolanceDesign.textFaint,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    } else {
                        item {
                            val cardAccent = accentForCardDetail(card.id, card.customGradientId)
                            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                                com.example.solanceapp.ui.components.SolSurface(
                                    padded = false,
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        txDetails.forEachIndexed { i, detail ->
                                            val tx = detail.transaction
                                            val isPaid = detail.remainingAmount <= 0.0
                                            Column {
                                                com.example.solanceapp.ui.components.SolanceTxRow(
                                                    description = tx.description,
                                                    category = tx.category,
                                                    dateMillis = tx.date,
                                                    amount = tx.amount,
                                                    cardAccent = cardAccent,
                                                    cardLast4 = card.lastFourDigits,
                                                    categoryAccent = com.example.solanceapp.ui.components.categoryAccent(tx.category),
                                                    categoryIcon = com.example.solanceapp.ui.components.categoryIcon(tx.category),
                                                    remainingAmount = detail.remainingAmount,
                                                    isMsi = tx.isInstallment,
                                                    msiPaid = detail.paidInstallments,
                                                    msiMonths = tx.installmentMonths,
                                                    isPaid = isPaid,
                                                    isReserved = tx.markedAsPaid && !isPaid,
                                                    showCard = false,
                                                    onClick = { onViewTransactionDetail(card.id, tx.id) },
                                                )
                                                if (tx.notes.isNotBlank()) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 60.dp, end = 4.dp, bottom = 10.dp),
                                                    ) {
                                                        Text(
                                                            text = tx.notes,
                                                            color = SolanceDesign.textDim,
                                                            fontSize = 12.sp,
                                                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                                            maxLines = 2,
                                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                            if (i < txDetails.size - 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(1.dp)
                                                        .background(SolanceDesign.line),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteCardDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteCardDialog = false },
            containerColor = SolanceDesign.surface,
            titleContentColor = SolanceDesign.text,
            textContentColor = SolanceDesign.textDim,
            title = { Text("Eliminar tarjeta") },
            text = { Text("Se eliminarán todos sus movimientos. ¿Continuar?") },
            confirmButton = {
                TextButton(onClick = {
                    uiState.card?.let { viewModel.deleteCard(it) }
                    showDeleteCardDialog = false
                    onNavigateBack()
                }) { Text("Eliminar", color = SolanceDesign.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCardDialog = false }) {
                    Text("Cancelar", color = SolanceDesign.textDim)
                }
            },
        )
    }

    if (showFilterSheet) {
        CardDetailFilterSheet(
            current = uiState.filters,
            availableCategories = uiState.availableCategories,
            availablePeriods = uiState.availablePeriods,
            onApply = { newFilters ->
                viewModel.updateFilters(newFilters)
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CardDetailFilterSheet(
    current: com.example.solanceapp.viewmodel.TransactionFilters,
    availableCategories: List<String>,
    availablePeriods: List<com.example.solanceapp.utils.BillingPeriod>,
    onApply: (com.example.solanceapp.viewmodel.TransactionFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    var sortOption by remember { mutableStateOf(current.sortOption) }
    var selectedCategory by remember { mutableStateOf(current.selectedCategory) }
    var selectedPeriod by remember { mutableStateOf(current.selectedPeriod) }
    var paymentStatus by remember { mutableStateOf(current.paymentStatus) }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SolanceDesign.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Eyebrow(text = "FILTROS")
            Spacer(Modifier.height(4.dp))
            Text(
                "Refinar transacciones",
                color = SolanceDesign.text,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
            )

            Spacer(Modifier.height(20.dp))
            Eyebrow(text = "ESTADO")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    com.example.solanceapp.viewmodel.PaymentStatusFilter.ALL to "Todos",
                    com.example.solanceapp.viewmodel.PaymentStatusFilter.NOT_PAID to "Pendientes",
                    com.example.solanceapp.viewmodel.PaymentStatusFilter.FULLY_PAID to "Pagados",
                    com.example.solanceapp.viewmodel.PaymentStatusFilter.MARKED_AS_PAID to "Apartado",
                ).forEach { (status, label) ->
                    com.example.solanceapp.ui.components.SolChip(
                        label = label,
                        selected = paymentStatus == status,
                        onClick = { paymentStatus = status },
                    )
                }
            }

            if (availableCategories.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Eyebrow(text = "CATEGORÍA")
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    com.example.solanceapp.ui.components.SolChip(
                        label = "Todas",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                    )
                    availableCategories.forEach { c ->
                        com.example.solanceapp.ui.components.SolChip(
                            label = c,
                            selected = selectedCategory == c,
                            onClick = { selectedCategory = c },
                            activeColor = com.example.solanceapp.ui.components.categoryAccent(c),
                        )
                    }
                }
            }

            if (availablePeriods.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Eyebrow(text = "PERÍODO")
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    com.example.solanceapp.ui.components.SolChip(
                        label = "Todos",
                        selected = selectedPeriod == null,
                        onClick = { selectedPeriod = null },
                    )
                    availablePeriods.take(6).forEach { p ->
                        com.example.solanceapp.ui.components.SolChip(
                            label = p.periodName,
                            selected = selectedPeriod?.startDate == p.startDate,
                            onClick = { selectedPeriod = p },
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Eyebrow(text = "ORDEN")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    com.example.solanceapp.viewmodel.TransactionSortOption.DATE_DESC to "Fecha ↓",
                    com.example.solanceapp.viewmodel.TransactionSortOption.DATE_ASC to "Fecha ↑",
                    com.example.solanceapp.viewmodel.TransactionSortOption.AMOUNT_DESC to "Monto ↓",
                    com.example.solanceapp.viewmodel.TransactionSortOption.AMOUNT_ASC to "Monto ↑",
                    com.example.solanceapp.viewmodel.TransactionSortOption.ALPHA_ASC to "A-Z",
                    com.example.solanceapp.viewmodel.TransactionSortOption.ALPHA_DESC to "Z-A",
                ).forEach { (opt, label) ->
                    com.example.solanceapp.ui.components.SolChip(
                        label = label,
                        selected = sortOption == opt,
                        onClick = { sortOption = opt },
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            BigButton(
                text = "Aplicar filtros",
                onClick = {
                    onApply(
                        current.copy(
                            sortOption = sortOption,
                            selectedCategory = selectedCategory,
                            selectedPeriod = selectedPeriod,
                            paymentStatus = paymentStatus,
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DetailTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBtn(icon = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", onClick = onBack)
        Spacer(Modifier.padding(start = 12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Eyebrow(text = subtitle.uppercase())
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                color = SolanceDesign.text,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
            )
        }
        IconBtn(icon = Icons.Outlined.Edit, contentDescription = "Editar tarjeta", onClick = onEdit)
        Spacer(Modifier.padding(start = 8.dp))
        IconBtn(
            icon = Icons.Default.Delete,
            contentDescription = "Eliminar tarjeta",
            onClick = onDelete,
            tint = SolanceDesign.danger,
        )
    }
}

@Composable
private fun DateTile(
    label: String,
    accent: Color,
    day: Int,
    nextDate: Long?,
    modifier: Modifier = Modifier,
) {
    val dateText = nextDate?.let {
        SimpleDateFormat("dd MMM", Locale.forLanguageTag("es-MX")).format(Date(it))
    } ?: "día $day"
    val daysLeft = nextDate?.let {
        ((it - System.currentTimeMillis()) / (24 * 60 * 60 * 1000)).coerceAtLeast(0).toInt()
    }
    SolSurface(modifier = modifier) {
        Column {
            Icon(
                Icons.Default.CalendarMonth,
                null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.height(10.dp))
            Eyebrow(text = label)
            Spacer(Modifier.height(4.dp))
            if (daysLeft != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$daysLeft",
                        color = if (label == "PAGO" && daysLeft <= 7) accent
                        else SolanceDesign.text,
                        fontFamily = SolMono,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                    )
                    Spacer(Modifier.padding(start = 4.dp))
                    Text(
                        text = "días",
                        color = SolanceDesign.textDim,
                        fontSize = 13.sp,
                    )
                }
            } else {
                Text(
                    text = "día $day",
                    color = SolanceDesign.text,
                    fontFamily = SolMono,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = dateText,
                color = SolanceDesign.textFaint,
                fontFamily = SolMono,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun FilterPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String?,
    active: Boolean,
    onClick: () -> Unit,
) {
    val accent = LocalAccent.current
    val bg = if (active) accent.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.04f)
    val fg = if (active) accent else SolanceDesign.textDim
    val borderColor = if (active) accent.copy(alpha = 0.4f) else SolanceDesign.line
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .springTap(onClick = onClick)
            .padding(horizontal = if (label != null) 12.dp else 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        if (label != null) {
            Spacer(Modifier.size(6.dp))
            Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun accentForCardDetail(id: Long, gradientId: String?): Color {
    val palette = listOf(
        SolanceDesign.lime, SolanceDesign.magenta, SolanceDesign.cyan,
        SolanceDesign.amber, SolanceDesign.emerald,
    )
    val idx = gradientId?.hashCode()?.let { kotlin.math.abs(it) % palette.size }
        ?: ((id % palette.size).toInt())
    return palette[idx]
}
