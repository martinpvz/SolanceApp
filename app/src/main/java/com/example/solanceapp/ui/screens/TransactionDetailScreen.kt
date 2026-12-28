package com.example.solanceapp.ui.screens

import androidx.compose.ui.text.style.TextAlign
import com.example.solanceapp.data.model.RewardKind
import com.example.solanceapp.ui.components.rewardNumber
import com.example.solanceapp.utils.RewardsCalculator
import com.example.solanceapp.ui.components.FlatRow
import com.example.solanceapp.ui.components.IconBadge
import com.example.solanceapp.ui.components.PeopleColors
import com.example.solanceapp.ui.components.PersonAvatar
import com.example.solanceapp.ui.components.ShareBar
import com.example.solanceapp.ui.components.SplitSheet
import com.example.solanceapp.ui.components.tileFill
import com.example.solanceapp.ui.components.toneSoft
import com.example.solanceapp.ui.theme.AmountStyle
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.LocalTone
import com.example.solanceapp.ui.components.StillAmount
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.TileShape
import com.example.solanceapp.ui.components.ToneTile
import com.example.solanceapp.ui.components.dayText
import com.example.solanceapp.ui.components.litTone
import com.example.solanceapp.ui.components.merchantIcon
import com.example.solanceapp.ui.components.roundMoney
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.rememberChartProgress
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.items
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.cardTone
import com.example.solanceapp.ui.theme.navigationBarInset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.solanceapp.ui.components.DeletePaymentDialog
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Receipt
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.utils.PersonBalance
import com.example.solanceapp.utils.PersonPlan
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
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.ReminderRow
import com.example.solanceapp.ui.components.ReminderSheet
import com.example.solanceapp.ui.components.rememberNoticePermission
import com.example.solanceapp.utils.ReminderNotice
import com.example.solanceapp.utils.Reminders
import com.example.solanceapp.utils.shareText
import com.example.solanceapp.utils.tryStart
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.LocalHideAmounts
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
    onAddPayment: (Long, Long, String) -> Unit,
    onEditPayment: (Long, Long) -> Unit,
    onRefund: (Long, Long) -> Unit = { _, _ -> },
    onOpenTag: (String) -> Unit = {},
    /** Se llegó desde un aviso con los montos ocultos para mandar el mensaje. */
    sendReminder: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    // Se recuerda cuál es y no el objeto, para que la pregunta siga ahí al girar el teléfono.
    var receiptToDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var paymentToDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingReminder by rememberSaveable { mutableStateOf(false) }
    val permission = rememberNoticePermission()
    val transaction = state.transaction
    val card = state.card
    val context = LocalContext.current
    val hideAmounts = LocalHideAmounts.current
    val receipts = remember(transaction?.split) { transaction?.let { receiptRows(it.split) }.orEmpty() }
    var sent by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(sendReminder, state.isLoading) {
        if (!sendReminder || sent || transaction == null || card == null || state.debts.isEmpty()) return@LaunchedEffect
        sent = true
        context.tryStart(shareText(Reminders.message(ReminderNotice(transaction, card, state.debts, state.remainingAmount), hideAmounts)))
    }

    val tone = card?.takeIf { transaction != null }?.let { cardTone(it) } ?: screenTone(SolLilac)
    ColorScreen("Compra", onNavigateBack, tone, actions = {
        if (transaction != null && card != null) Row {
            // Ya puesto, se cambia desde su fila.
            if (state.reminder == null) IconBtn(SolIcons.BellRinging, "Recordármelo", { editingReminder = true }, filled = false)
            IconBtn(SolIcons.Edit, "Editar compra", { onEditTransaction(card.id, transaction.id) }, filled = false)
            IconBtn(SolIcons.Delete, "Eliminar compra", { confirmDelete = true }, filled = false)
        }
    }) {
        when {
            state.isLoading -> LoadingIndicator()
            transaction == null || card == null -> MessageState("No encontramos esta compra", "Es posible que la hayas eliminado.",
                actionLabel = "Volver", onAction = onNavigateBack)
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 32.dp + navigationBarInset()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "hero") { Hero(transaction, card, tone) }
                item(key = "balance") {
                    BalancePanel(state, transaction, tone, onPay = { onAddPayment(card.id, transaction.id, "") }, onToggleReserved = viewModel::toggleMarkAsPaid)
                }
                state.duplicateOf?.let { first ->
                    item(key = "duplicate") { DuplicateNotice(first, Modifier.animateItem(), viewModel::confirmNotDuplicate) { confirmDelete = true } }
                }
                if (state.people.isNotEmpty()) item(key = "people") {
                    PeoplePanel(state, tone, viewModel::openSplit) { person -> onAddPayment(card.id, transaction.id, person) }
                }
                state.reminder?.let { reminder ->
                    item(key = "reminder") { ReminderRow(reminder, state.debts, tone, permission.allowed, { editingReminder = true }, Modifier.animateItem()) }
                }
                if (transaction.isInstallment) item(key = "msi") { InstallmentGrid(transaction, state.totalPaid, state.refunded, tone) }
                if (state.stillOwed(transaction) > 0) item(key = "money-back") {
                    MoneyBackPanel(shared = transaction.isShared, onSplit = viewModel::openSplit) { onRefund(card.id, transaction.id) }
                }
                item(key = "details") { DetailsPanel(transaction, card, state.earned, onOpenTag) }
                if (state.payments.isNotEmpty() || receipts.isNotEmpty()) item(key = "payments") {
                    Text(if (state.refunded > 0) "Pagos y devoluciones" else "Pagos a esta compra", Modifier.padding(horizontal = 12.dp).padding(top = 18.dp).semantics { heading() },
                        color = tone.ink, style = MaterialTheme.typography.headlineLarge)
                }
                items(state.payments, key = { it.id }) { payment ->
                    Box(Modifier.animateItem().padding(start = 12.dp)) {
                        PaymentListItem(PaymentWithContext(payment, transaction), title = if (payment.isPayment) "Abono" else payment.kind.label,
                            onEdit = { onEditPayment(card.id, payment.id) }, onDelete = { paymentToDelete = payment.id })
                    }
                }
                items(receipts, key = { it.key }) { (key, person, receipt) ->
                    Box(Modifier.animateItem().padding(start = 12.dp)) {
                        FlatRow("$person te dio", "${dayText(receipt.date)} · No pasó por la tarjeta", detailLines = 2, leading = { IconBadge(SolIcons.User, tileFill(SolSun)) }) {
                            Text(money(MoneyMath.fromMinor(receipt.amount)), color = toneInk, style = AmountStyle, maxLines = 1)
                            IconBtn(SolIcons.Delete, "Eliminar lo que te dio $person", { receiptToDelete = key }, filled = false, tint = toneSoft)
                        }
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
    state.payments.find { it.id == paymentToDelete }?.let { payment ->
        DeletePaymentDialog(payment, { viewModel.deletePayment(payment.id); paymentToDelete = null }, { paymentToDelete = null })
    }
    receipts.find { it.key == receiptToDelete }?.let { (_, person, receipt) ->
        ConfirmDialog(
            title = "¿Eliminar lo que te dio $person?", message = "Volverá a deber ${money(MoneyMath.fromMinor(receipt.amount))}. El saldo de la tarjeta no cambia.",
            confirmLabel = "Eliminar", destructive = true,
            onConfirm = { viewModel.deleteReceipt(person, receipt); receiptToDelete = null }, onDismiss = { receiptToDelete = null },
        )
    }
    val known = state.knownPeople
    if (known != null && transaction != null) SplitSheet(transaction.split, transaction.amount - state.refunded, known, state.lockedPeople, viewModel::setSplit, viewModel::closeSplit)
    if (editingReminder && transaction != null && card != null) ReminderSheet(
        card, state.reminder, state.debts, state.remainingAmount, transaction.isInstallment, onDismiss = { editingReminder = false }, allowed = permission.allowed,
        onSave = { reminder ->
            editingReminder = false
            viewModel.setReminder(reminder)
            if (reminder != null && !permission.allowed) permission.ask()
        },
    )
    state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
}

/** Lo que alguien te dio por la compra. [key] no cambia al borrar otro. */
private data class ReceiptRow(val key: String, val person: String, val receipt: Receipt)

private fun receiptRows(split: String): List<ReceiptRow> {
    val seen = HashMap<String, Int>()
    return Split.parse(split).flatMap { share -> share.receipts.map { share.name to it } }.sortedByDescending { it.second.date }.map { (name, receipt) ->
        val key = "receipt-$name-${receipt.amount}-${receipt.date}"
        // Dos iguales son intercambiables: basta con numerarlos.
        ReceiptRow("$key-${seen.merge(key, 1, Int::plus)}", name, receipt)
    }
}

/** El icono de la compra, gigante, se sale por la esquina; encima, qué fue y cuánto costó. */
@Composable
private fun Hero(transaction: Transaction, card: CreditCard, tone: CardTone) {
    Box(Modifier.fillMaxWidth()) {
        Icon(merchantIcon(transaction.description, transaction.category), null, Modifier.align(Alignment.TopEnd).requiredSize(220.dp).offset(x = 44.dp, y = 2.dp).graphicsLayer { rotationZ = 12f }, tint = tone.pale(.3f))
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 72.dp, bottom = 22.dp)) {
            Text(transaction.description, Modifier.semantics { heading() }, color = tone.ink, style = MaterialTheme.typography.displaySmall.copy(fontSize = 48.sp, lineHeight = 47.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text("${dayText(transaction.date)} · ${card.cardNickname}", Modifier.padding(top = 4.dp, bottom = 16.dp), color = tone.ink, style = MaterialTheme.typography.titleMedium)
            MoneyDisplay(transaction.amount, size = 168.sp, color = tone.ink)
            val foreign = transaction.originalAmount
            val code = transaction.originalCurrency
            if (foreign != null && code != null) Text(
                if (LocalHideAmounts.current || foreign <= 0.0) "Cobrada en $code" else "${ForeignCurrency.format(foreign, code)} · ${FormatUtils.formatCurrency(transaction.amount / foreign)} por $code",
                Modifier.padding(top = 10.dp), color = tone.ink, style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/** El mosaico se va llenando con lo pagado. */
@Composable
private fun BalancePanel(state: TransactionDetailUiState, transaction: Transaction, tone: CardTone, onPay: () -> Unit, onToggleReserved: () -> Unit) {
    val paid = state.remainingAmount <= 0.0
    val progress = rememberChartProgress(transaction.id)
    val share = if (transaction.amount > 0) (state.totalPaid / transaction.amount).toFloat().coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(TileShape).background(tone.panel).drawBehind { if (!paid) drawRect(tone.pale(.18f), size = Size(size.width * share * progress.value, size.height)) }.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (!paid) "Pendiente" else if (state.refunded >= transaction.amount) "Compra devuelta" else "Compra pagada", color = tone.ink,
                        style = if (paid) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleMedium)
                    if (!paid) StillAmount(state.remainingAmount, 72.sp, tone.ink, Modifier.padding(top = 6.dp))
                }
                if (paid) Icon(SolIcons.Check, null, Modifier.size(40.dp), tint = tone.ink)
            }
            if (state.linkedPaid > 0.0) MetricLine("Pagos a esta compra", money(state.linkedPaid))
            if (state.refunded > 0.0) MetricLine("Te devolvieron", money(state.refunded))
            if (state.overpaid > 0.0) Text("Lo que sobra (${money(state.overpaid)}) queda a favor de tu tarjeta.", color = tone.ink, style = MaterialTheme.typography.bodyMedium)
            if (state.generalPaid > 0.0) {
                MetricLine("Cubierto por pagos generales", money(state.generalPaid))
                Text("Los pagos a toda la tarjeta cubren primero las compras más antiguas.", color = tone.ink, style = MaterialTheme.typography.bodySmall)
            }
            if (!paid && transaction.markedAsPaid) Text("Ya apartaste el dinero. Es un recordatorio: no cambia el saldo.", color = tone.ink, style = MaterialTheme.typography.bodyMedium)
        }
        if (!paid) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("Pagar esta compra", onPay, Modifier.weight(1.4f))
            BigButton(if (transaction.markedAsPaid) "No apartar" else "Apartar", onToggleReserved, Modifier.weight(1f), outlined = true)
        }
    }
}

/** Cómo va cada quien. Al tocar a alguien se registra su pago. */
@Composable
private fun PeoplePanel(state: TransactionDetailUiState, tone: CardTone, onChange: () -> Unit, onPay: (String) -> Unit) {
    val installment = state.transaction?.isInstallment == true
    ToneTile(tone.copy(fill = tone.panel), Modifier.fillMaxWidth()) {
        // Los círculos llevan el color de la pantalla, no el del mosaico.
        val colors = PeopleColors(tone.ink, tone.fill, tone.fill, tone.ink)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("¿De quién es?", Modifier.weight(1f).semantics { heading() }, color = tone.ink, style = MaterialTheme.typography.headlineLarge)
            TextLink("Cambiar", onChange, color = tone.ink)
        }
        val shares = state.people.filter { it.percent > 0 }
        if (shares.size > 1) ShareBar(shares.map { it.name to it.percent }, colors, Modifier.padding(top = 10.dp, bottom = 4.dp))
        state.people.forEach { person ->
            FlatRow(
                if (person.isYou) "Tu parte" else person.label, personLine(person, state.plans[person.name], installment, state.remainingAmount), detailLines = 2, detailColor = tone.ink,
                onClick = if (person.settled) null else ({ onPay(person.name) }), onClickLabel = if (person.isYou) "Pagar tu parte" else "Registrar pago de ${person.name}",
                leading = { PersonAvatar(person.name, colors) },
            ) {
                if (person.settled) Icon(SolIcons.Check, "Completo", Modifier.size(26.dp), tint = tone.ink)
                else {
                    Text(money(person.owes), color = tone.ink, style = AmountStyle, maxLines = 1)
                    Icon(SolIcons.Next, null, Modifier.size(16.dp), tint = tone.ink)
                }
            }
        }
    }
}

@Composable
private fun personLine(person: PersonBalance, plan: PersonPlan?, installment: Boolean, remaining: Double): String {
    val paid = money(person.paid)
    return listOfNotNull(
        "${person.percent}%".takeIf { person.percent > 0 },
        when {
            person.extra > 0 -> "puso ${money(person.extra)} de más"
            person.settled -> if (person.isYou) "ya pagaste $paid" else "ya puso $paid"
            // Alguien te dio su parte: pasarla a la tarjeta ya te toca a ti.
            person.isYou && person.owes > person.share -> "incluye lo que te dieron"
            !person.isYou && remaining <= 0.0 -> "te lo debe a ti"
            installment && plan != null && plan.dueNow > 0 && plan.dueNow < person.owes -> "este mes ${money(plan.dueNow)}"
            installment && plan != null && plan.dueNow <= 0 -> "al corriente"
            person.paid > 0 -> if (person.isYou) "pagaste $paid" else "puso $paid"
            else -> null
        },
        plan?.takeIf { it.coveredMonths > 0 && !person.settled }?.let { "${it.coveredMonths} de ${it.months} meses" },
    ).joinToString(" · ")
}

/** Un cuadro por mensualidad: los llenos ya están cubiertos, el del borde es el que sigue. */
@Composable
private fun InstallmentGrid(transaction: Transaction, totalPaid: Double, refunded: Double, tone: CardTone) {
    val applied = remember(transaction, totalPaid, refunded) { InstallmentManager.appliedInstallmentAmounts(transaction, totalPaid, refunded) }
    // Lo devuelto cancela desde el último mes; esos ya no se van a cobrar.
    val lastBilled = if (MoneyMath.toMinor(refunded) >= MoneyMath.toMinor(transaction.amount)) 0 else InstallmentManager.lastBilledMonth(transaction, refunded)
    fun target(index: Int) = InstallmentManager.getInstallmentTargetAmount(transaction, index + 1)
    val paidMonths = applied.take(lastBilled).withIndex().count { (index, amount) -> MoneyMath.toMinor(amount) >= MoneyMath.toMinor(target(index)) }
    ToneTile(tone.copy(fill = tone.panel), Modifier.fillMaxWidth()) {
        Text("Meses sin intereses", color = tone.ink, style = MaterialTheme.typography.headlineLarge)
        Text(when {
            lastBilled == 0 -> "Se devolvió completa: ya no se cobran mensualidades"
            lastBilled < transaction.installmentMonths -> "$paidMonths de $lastBilled mensualidades pagadas · la devolución canceló ${transaction.installmentMonths - lastBilled}"
            else -> "$paidMonths de ${transaction.installmentMonths} mensualidades pagadas"
        }, color = tone.ink, style = MaterialTheme.typography.titleSmall)
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            applied.withIndex().chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (index, amount) ->
                        val cancelled = index >= lastBilled
                        val done = !cancelled && MoneyMath.toMinor(amount) >= MoneyMath.toMinor(target(index))
                        val next = index == paidMonths && !cancelled
                        val spoken = "Mes ${index + 1}: ${money(target(index))}, " + when { cancelled -> "cancelado"; done -> "pagado"; amount > 0 -> "llevas ${money(amount)}"; next -> "sigue"; else -> "pendiente" }
                        val ink = if (done) tone.fill else tone.ink
                        Column(
                            Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }.clip(RoundedCornerShape(22.dp))
                                .background(if (done) tone.ink else if (cancelled) Color.Transparent else tone.fill)
                                .then(if (next) Modifier.border(3.dp, tone.ink, RoundedCornerShape(22.dp)) else Modifier).heightIn(min = 72.dp).padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}", Modifier.weight(1f), color = ink, style = MaterialTheme.typography.headlineSmall)
                                if (done || cancelled) Icon(if (done) SolIcons.Check else SolIcons.Undo, null, Modifier.size(16.dp), tint = ink)
                            }
                            // En el que va a medias se lee lo que falta.
                            Text(roundMoney(if (done || cancelled) target(index) else target(index) - amount), Modifier.shrinkToFit(), color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun DuplicateNotice(first: Transaction, modifier: Modifier, onKeep: () -> Unit, onDelete: () -> Unit) {
    Tile(SolSun, modifier.fillMaxWidth(), lit = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("¿Te cobraron dos veces?", Modifier.weight(1f), color = toneInk, style = MaterialTheme.typography.headlineLarge)
            Icon(SolIcons.Warning, null, Modifier.size(40.dp), tint = toneInk)
        }
        Text("Hay otra compra igual en ${first.description} el ${FormatUtils.formatDayMonth(first.date)}. Si solo compraste una vez, reclama al banco o elimina la que sobra.",
            Modifier.padding(vertical = 10.dp), color = toneInk, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Está bien", onKeep, icon = SolIcons.Check)
            PillButton("Eliminar esta", onDelete, tonal = true)
        }
    }
}

/** Lo que la compra sigue costando. En cero ya no hay nada que devolver ni que cobrarle a nadie. */
private fun TransactionDetailUiState.stillOwed(transaction: Transaction) = MoneyMath.normalize(transaction.amount - refunded).coerceAtLeast(0.0)

/** Lo que el comercio devuelve y, si es solo tuya, la entrada para repartirla. */
@Composable
private fun MoneyBackPanel(shared: Boolean, onSplit: () -> Unit, onRefund: () -> Unit) {
    TileRow {
        val half = Modifier.weight(1f).fillMaxHeight()
        if (!shared) MoneyBackTile(SolIcons.User, "¿Es de alguien más?", "Toda o una parte, con lo que debe cada quien", "Repartir", half, onSplit)
        MoneyBackTile(SolIcons.Undo, "¿Te devolvieron dinero?", "Baja el saldo sin contarlo como pago", "Registrar", half, onRefund)
    }
}

@Composable
private fun MoneyBackTile(icon: ImageVector, title: String, detail: String, action: String, modifier: Modifier, onClick: () -> Unit) {
    val tone = LocalTone.current ?: litTone(SolLilac)
    ToneTile(tone.copy(fill = tone.panel), modifier) {
        Column {
            Icon(icon, null, Modifier.size(30.dp), tint = toneInk)
            Text(title, Modifier.padding(top = 12.dp), color = toneInk, style = MaterialTheme.typography.titleMedium)
            Text(detail, Modifier.padding(top = 2.dp), color = toneInk, style = MaterialTheme.typography.bodySmall)
        }
        Column(Modifier.padding(top = 10.dp)) { PillButton(action, onClick) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsPanel(transaction: Transaction, card: CreditCard, earned: Double, onOpenTag: (String) -> Unit) {
    val reward = card.reward?.kind?.takeIf { RewardsCalculator.isAny(it, earned) }?.let { "${rewardNumber(it, earned)} ${if (LocalHideAmounts.current && it != RewardKind.CASHBACK) it.many else RewardsCalculator.unit(it, earned)}" }
    Column(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOfNotNull(
            "Fecha" to FormatUtils.formatLongDate(transaction.date), "Categoría" to transaction.category, "Tarjeta" to "${card.cardNickname} · ${card.lastFourDigits}",
            reward?.let { "Te da cerca de" to it },
            transaction.markedAsPaidDate?.takeIf { transaction.markedAsPaid }?.let { "Dinero apartado" to FormatUtils.formatDayMonthYear(it) },
        ).forEach { (label, value) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(label, color = toneInk, style = MaterialTheme.typography.bodyMedium)
                Text(value, Modifier.weight(1f), color = toneInk, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
            }
        }
        if (transaction.tagList.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            transaction.tagList.forEach { tag -> SolChip("#$tag", false, { onOpenTag(tag) }) }
        }
        if (transaction.notes.isNotBlank()) Text(transaction.notes, color = toneInk, style = MaterialTheme.typography.titleMedium)
    }
}
