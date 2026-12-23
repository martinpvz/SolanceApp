package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.cardTone
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.navigationBarInset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.solanceapp.ui.components.DeletePaymentDialog
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.PillButton
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.PaymentListItem
import com.example.solanceapp.ui.components.ProgressBar
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.utils.ForeignCurrency
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.PaymentWithContext
import com.example.solanceapp.viewmodel.TransactionDetailUiState
import com.example.solanceapp.viewmodel.TransactionDetailViewModel

@Composable
fun TransactionDetailScreen(
    viewModel: TransactionDetailViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit,
    onEditTransaction: (Long, Long) -> Unit,
    onAddPayment: (Long, Long) -> Unit,
    onEditPayment: (Long, Long) -> Unit,
    onRefund: (Long, Long) -> Unit = { _, _ -> },
    onOpenTag: (String) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var paymentToDelete by remember { mutableStateOf<Payment?>(null) }
    val transaction = state.transaction
    val card = state.card

    val tone = card?.takeIf { transaction != null }?.let { cardTone(it) }
    if (tone != null) StatusBarOver(tone.fill)
    val list = rememberLazyListState()
    val sheet = SolanceDesign.bg

    Column(Modifier.fillMaxSize().background(tone?.fill ?: SolanceDesign.bg).screenInsets()) {
        SolTopBar("Compra", onNavigateBack, ink = tone?.ink ?: SolanceDesign.text) {
            if (transaction != null && card != null && tone != null) Row {
                IconBtn(SolIcons.Edit, "Editar compra", { onEditTransaction(card.id, transaction.id) }, filled = false, tint = tone.ink)
                IconBtn(SolIcons.Delete, "Eliminar compra", { confirmDelete = true }, filled = false, tint = tone.ink)
            }
        }
        when {
            state.isLoading -> LoadingIndicator()
            transaction == null || card == null || tone == null -> MessageState(
                "No encontramos esta compra", "Es posible que la hayas eliminado.",
                icon = SolIcons.Movements, actionLabel = "Volver", onAction = onNavigateBack,
            )
            else -> LazyColumn(Modifier.fillMaxSize().drawBehind {
                // El color de la tarjeta termina donde empieza la hoja con los detalles.
                val hero = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
                val top = if (hero == null) 0f else (hero.offset + hero.size - list.layoutInfo.viewportStartOffset).toFloat()
                val round = CornerRadius(40.dp.toPx())
                drawRoundRect(sheet, Offset(0f, top), Size(size.width, size.height + 80.dp.toPx()), round)
            }, list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp + navigationBarInset())) {
                item(key = "hero") { Hero(transaction, tone) }
                state.duplicateOf?.let { first ->
                    item(key = "duplicate") {
                        DuplicateNotice(first, Modifier.animateItem().padding(top = 20.dp), viewModel::confirmNotDuplicate) { confirmDelete = true }
                    }
                }
                item(key = "balance") {
                    BalancePanel(state, transaction, Modifier.padding(top = 20.dp),
                        onPay = { onAddPayment(card.id, transaction.id) }, onToggleReserved = viewModel::toggleMarkAsPaid)
                }
                if (transaction.isInstallment) item(key = "msi") {
                    InstallmentTimeline(transaction, state.totalPaid, state.refunded, Modifier.padding(top = 12.dp))
                }
                item(key = "details") { DetailsPanel(transaction, card, onOpenTag, Modifier.padding(top = 12.dp)) }
                item(key = "money-back") {
                    MoneyBackPanel(state, transaction, Modifier.padding(top = 12.dp), viewModel::setReimbursable, viewModel::setReimbursed) {
                        onRefund(card.id, transaction.id)
                    }
                }
                if (state.payments.isNotEmpty()) item(key = "payments") {
                    SectionTitle(if (state.refunded > 0) "Pagos y devoluciones" else "Pagos a esta compra", Modifier.padding(top = 24.dp, bottom = 8.dp))
                }
                itemsIndexed(state.payments, key = { _, it -> it.id }) { index, payment ->
                    Box(
                        Modifier.animateItem().clip(groupShape(index == 0, index == state.payments.lastIndex))
                            .background(SolanceDesign.surface).padding(start = 16.dp, end = 6.dp),
                    ) {
                        if (index > 0) SolDivider(Modifier.padding(start = 58.dp))
                        PaymentListItem(PaymentWithContext(payment, transaction), title = if (payment.isPayment) "Abono" else payment.kind.label,
                            onEdit = { onEditPayment(card.id, payment.id) }, onDelete = { paymentToDelete = payment })
                    }
                }
            }
        }
    }

    if (confirmDelete) ConfirmDialog(
        title = "¿Eliminar esta compra?",
        message = "Los pagos que le hiciste se conservan en el historial de la tarjeta; sus devoluciones se borran con ella. No se puede deshacer.",
        confirmLabel = "Eliminar", destructive = true,
        onConfirm = { confirmDelete = false; viewModel.deleteTransaction(onSuccess = onNavigateBack) },
        onDismiss = { confirmDelete = false },
    )
    paymentToDelete?.let { payment ->
        DeletePaymentDialog(payment, { viewModel.deletePayment(payment.id); paymentToDelete = null }, { paymentToDelete = null })
    }
    state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}

@Composable
private fun Hero(transaction: Transaction, tone: CardTone) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        MerchantBadge(transaction.description, transaction.category, size = 72.dp)
        Text(transaction.description, Modifier.padding(top = 14.dp), color = tone.ink,
            style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        MoneyDisplay(transaction.amount, Modifier.padding(top = 4.dp), size = 132.sp, color = tone.ink)
        val foreign = transaction.originalAmount
        val code = transaction.originalCurrency
        if (foreign != null && code != null) Text(
            if (LocalHideAmounts.current || foreign <= 0.0) "Cobrada en $code" else "${ForeignCurrency.format(foreign, code)} · ${FormatUtils.formatCurrency(transaction.amount / foreign)} por $code",
            Modifier.padding(top = 6.dp), color = tone.ink, style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun BalancePanel(
    state: TransactionDetailUiState,
    transaction: Transaction,
    modifier: Modifier,
    onPay: () -> Unit,
    onToggleReserved: () -> Unit,
) {
    val paid = state.remainingAmount <= 0.0
    SolSurface(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (!paid) "Pendiente" else if (state.refunded >= transaction.amount) "Compra devuelta" else "Compra pagada", Modifier.weight(1f), color = SolanceDesign.textDim,
                    style = MaterialTheme.typography.titleSmall)
                if (paid) Icon(SolIcons.Check, null, Modifier.size(22.dp), tint = SolanceDesign.positive)
                else Text(money(state.remainingAmount), color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall)
            }
            ProgressBar(if (transaction.amount > 0) (state.totalPaid / transaction.amount).toFloat() else 0f,
                Modifier.fillMaxWidth(), color = if (paid) SolanceDesign.positive else accentInk)
            if (state.linkedPaid > 0.0) MetricLine("Pagos a esta compra", money(state.linkedPaid))
            if (state.refunded > 0.0) MetricLine("Te devolvieron", money(state.refunded), valueColor = SolanceDesign.positive)
            if (state.overpaid > 0.0) Text("Lo que sobra (${money(state.overpaid)}) queda a favor de tu tarjeta.", color = SolanceDesign.textDim,
                style = MaterialTheme.typography.bodySmall)
            if (state.generalPaid > 0.0) {
                MetricLine("Cubierto por pagos generales", money(state.generalPaid))
                Text("Los pagos a toda la tarjeta cubren primero las compras más antiguas.", color = SolanceDesign.textDim,
                    style = MaterialTheme.typography.bodySmall)
            }
            if (!paid) {
                BigButton("Pagar esta compra", onPay, Modifier.fillMaxWidth(), icon = SolIcons.Payment)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(SolIcons.Savings, null, Modifier.size(20.dp),
                        tint = if (transaction.markedAsPaid) SolanceDesign.positive else SolanceDesign.textDim)
                    Column(Modifier.weight(1f)) {
                        Text(if (transaction.markedAsPaid) "Dinero apartado" else "¿Ya apartaste el dinero?",
                            color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
                        Text("Es un recordatorio: no cambia el saldo.", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                    }
                    TextLink(if (transaction.markedAsPaid) "Quitar" else "Apartar", onToggleReserved)
                }
            }
        }
    }
}

/** Una parada por mensualidad, para ver de un vistazo cuáles ya están cubiertas y cuánto falta. */
@Composable
private fun InstallmentTimeline(transaction: Transaction, totalPaid: Double, refunded: Double, modifier: Modifier) {
    val applied = remember(transaction, totalPaid, refunded) { InstallmentManager.appliedInstallmentAmounts(transaction, totalPaid, refunded) }
    // Lo devuelto cancela desde el último mes; esos ya no se van a cobrar.
    val lastBilled = if (MoneyMath.toMinor(refunded) >= MoneyMath.toMinor(transaction.amount)) 0 else InstallmentManager.lastBilledMonth(transaction, refunded)
    val paidMonths = applied.take(lastBilled).withIndex().count { (index, amount) ->
        MoneyMath.toMinor(amount) >= MoneyMath.toMinor(InstallmentManager.getInstallmentTargetAmount(transaction, index + 1))
    }
    SolSurface(modifier.fillMaxWidth()) {
        Column {
            Text("Meses sin intereses", color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall)
            Text(when {
                lastBilled == 0 -> "Se devolvió completa: ya no se cobran mensualidades"
                lastBilled < transaction.installmentMonths -> "$paidMonths de $lastBilled mensualidades pagadas · la devolución canceló ${transaction.installmentMonths - lastBilled}"
                else -> "$paidMonths de ${transaction.installmentMonths} mensualidades pagadas"
            }, Modifier.padding(bottom = 14.dp),
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
            applied.forEachIndexed { index, amount ->
                val target = InstallmentManager.getInstallmentTargetAmount(transaction, index + 1)
                val done = MoneyMath.toMinor(amount) >= MoneyMath.toMinor(target)
                val cancelled = index >= lastBilled
                val next = index == paidMonths && !cancelled
                val accent = accentInk
                // La línea crece con el texto para no cortarse entre un mes y otro.
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(2.dp).weight(1f).heightIn(min = 8.dp).background(
                            if (index == 0) SolanceDesign.surface else if (index <= paidMonths && !cancelled) accent else SolanceDesign.lineStrong))
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).background(if (done && !cancelled) accent else SolanceDesign.surfaceAlt),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) Icon(if (cancelled) SolIcons.Undo else SolIcons.Check, if (cancelled) "Cancelada" else "Pagada", Modifier.size(14.dp), tint = if (cancelled) SolanceDesign.textDim else SolanceDesign.onColor(accent))
                            else Text("${index + 1}", color = SolanceDesign.text, style = MaterialTheme.typography.labelSmall)
                        }
                        Box(Modifier.width(2.dp).weight(1f).heightIn(min = 8.dp).background(
                            if (index == applied.lastIndex) SolanceDesign.surface else if (done && index + 1 < lastBilled) accent else SolanceDesign.lineStrong))
                    }
                    Text(if (next) "Mes ${index + 1} · sigue" else if (cancelled) "Mes ${index + 1} · cancelado" else "Mes ${index + 1}", Modifier.weight(1f),
                        color = if ((done && !cancelled) || next) SolanceDesign.text else SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (!done && MoneyMath.toMinor(amount) > 0L) "${money(amount)} de ${money(target)}" else money(target),
                        color = if ((done && !cancelled) || next) SolanceDesign.text else SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun DuplicateNotice(first: Transaction, modifier: Modifier, onKeep: () -> Unit, onDelete: () -> Unit) {
    SolSurface(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(SolIcons.Warning, null, Modifier.size(22.dp), tint = SolanceDesign.warning)
                Text("¿Te cobraron dos veces?", color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
            }
            Text("Hay otra compra igual en ${first.description} el ${FormatUtils.formatDayMonth(first.date)}. Si solo compraste una vez, reclama al banco o elimina la que sobra.",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Está bien", onKeep, icon = SolIcons.Check)
                PillButton("Eliminar esta", onDelete, tonal = true)
            }
        }
    }
}

/** Lo que regresa a tu bolsa: el comercio que devuelve o la persona que te debe. */
@Composable
private fun MoneyBackPanel(
    state: TransactionDetailUiState, transaction: Transaction, modifier: Modifier,
    onReimbursable: (Boolean) -> Unit, onReimbursed: (Boolean) -> Unit, onRefund: () -> Unit,
) {
    val owed = MoneyMath.normalize(transaction.amount - state.refunded).coerceAtLeast(0.0)
    SolSurface(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (owed > 0) MoneyBackRow(SolIcons.Undo, "¿Te devolvieron dinero?", "Baja el saldo y lo que gastaste, sin contarlo como pago", "Registrar", onRefund)
            when {
                !transaction.reimbursable -> MoneyBackRow(SolIcons.User, "¿Alguien te la va a pagar?", "Llévala en «Por cobrar» para no olvidarla", "Marcar") { onReimbursable(true) }
                transaction.reimbursedAt == null -> {
                    MoneyBackRow(SolIcons.User, "Por cobrar: ${money(owed)}", "Márcala cuando te la paguen", "Ya me pagaron") { onReimbursed(true) }
                    TextLink("No es reembolsable", { onReimbursable(false) }, Modifier.align(Alignment.End))
                }
                else -> MoneyBackRow(SolIcons.Check, "Ya te la pagaron", FormatUtils.formatLongDate(transaction.reimbursedAt), "Deshacer") { onReimbursed(false) }
            }
        }
    }
}

@Composable
private fun MoneyBackRow(icon: ImageVector, title: String, detail: String, action: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = SolanceDesign.textDim)
        Column(Modifier.weight(1f)) {
            Text(title, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
            Text(detail, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
        TextLink(action, onClick)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsPanel(transaction: Transaction, card: CreditCard, onOpenTag: (String) -> Unit, modifier: Modifier) {
    SolSurface(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricLine("Fecha", FormatUtils.formatLongDate(transaction.date))
            MetricLine("Categoría", transaction.category)
            MetricLine("Tarjeta", "${card.cardNickname} · ${card.lastFourDigits}")
            transaction.markedAsPaidDate?.takeIf { transaction.markedAsPaid }?.let {
                MetricLine("Dinero apartado", FormatUtils.formatDayMonthYear(it))
            }
            if (transaction.tagList.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                transaction.tagList.forEach { tag -> SolChip("#$tag", false, { onOpenTag(tag) }) }
            }
            if (transaction.notes.isNotBlank()) {
                SolDivider()
                Text(transaction.notes, color = SolanceDesign.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
