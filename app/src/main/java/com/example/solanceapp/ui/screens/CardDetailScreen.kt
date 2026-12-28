package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.components.rewardNumber
import com.example.solanceapp.utils.RewardsCalculator
import com.example.solanceapp.utils.RewardTotal
import com.example.solanceapp.data.model.RewardKind
import com.example.solanceapp.ui.components.BigAmount
import com.example.solanceapp.ui.components.toneSoft
import androidx.compose.foundation.layout.offset
import com.example.solanceapp.ui.components.AdditionalsSheet
import com.example.solanceapp.ui.components.FlatRow
import com.example.solanceapp.ui.components.PeopleColors
import com.example.solanceapp.ui.components.PersonAvatar
import com.example.solanceapp.ui.components.ShareBar
import com.example.solanceapp.ui.theme.AmountStyle
import com.example.solanceapp.ui.theme.rememberChartProgress
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.solanceapp.ui.components.IconBadge
import com.example.solanceapp.ui.components.LocalTone
import com.example.solanceapp.ui.components.PillButton
import com.example.solanceapp.ui.components.StillAmount
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.TileShape
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolPink
import com.example.solanceapp.ui.theme.SolSky
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.components.SelectSheet
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.items
import com.example.solanceapp.ui.theme.onAction
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.components.fieldAndSheet
import com.example.solanceapp.ui.components.cardTone
import com.example.solanceapp.ui.components.SlabShape
import com.example.solanceapp.ui.components.CardTone
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.ExpenseSwipe
import com.example.solanceapp.ui.components.FlippableCreditCard
import com.example.solanceapp.ui.components.ProgressBar
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.formatPercent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.ChipGroup
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.utils.BillingPeriod
import com.example.solanceapp.utils.CardPerson
import com.example.solanceapp.utils.FeeWaiver
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.CardDetailUiState
import com.example.solanceapp.viewmodel.CardDetailViewModel
import com.example.solanceapp.viewmodel.CardWithStats
import com.example.solanceapp.viewmodel.PaymentStatusFilter
import com.example.solanceapp.viewmodel.TransactionFilters
import com.example.solanceapp.viewmodel.TransactionSortOption
import com.example.solanceapp.viewmodel.TransactionWithPayments
import java.time.format.DateTimeFormatter

@Composable
fun CardDetailScreen(
    viewModel: CardDetailViewModel,
    onNavigateBack: () -> Unit,
    onAddTransaction: (Long) -> Unit,
    onAddPayment: (Long, String) -> Unit,
    onViewPayments: (Long, Long, Long) -> Unit,
    onEditCard: (Long) -> Unit = {},
    onViewTransactionDetail: (Long, Long) -> Unit = { _, _ -> },
    onReviewStatement: (Long) -> Unit = {},
    onOpenPerson: (String) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showAdditionals by rememberSaveable { mutableStateOf(false) }
    var showMenu by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    // Se sale solo cuando la tarjeta ya se eliminó; si falla, la pantalla sigue y explica por qué.
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onNavigateBack() }

    val tone = state.card?.let { cardTone(it) }
    if (tone != null) StatusBarOver(tone.fill)
    Column(Modifier.fillMaxSize().background(tone?.fill ?: SolanceDesign.bg).screenInsets()) {
        val card = state.card
        when {
            card != null && tone != null -> {
                SolTopBar(card.cardNickname, onNavigateBack, ink = tone.ink) {
                    IconBtn(SolIcons.More, "Más opciones", { showMenu = true }, filled = false, tint = tone.ink)
                }
                CardDetailContent(card, tone, state, viewModel::updateFilters,
                    onAddTransaction, onAddPayment, onViewPayments, onViewTransactionDetail, onReviewStatement, onOpenPerson) { showAdditionals = true }
            }
            state.isLoading || state.isDeleting || state.isDeleted -> LoadingIndicator()
            else -> {
                SolTopBar("Tarjeta", onNavigateBack)
                MessageState("No encontramos esta tarjeta", state.error ?: "Es posible que la hayas eliminado.",
                    actionLabel = "Volver al inicio", onAction = onNavigateBack)
            }
        }
    }

    val card = state.card
    if (showMenu && card != null) SelectSheet(
        title = card.cardNickname, items = CardMenu.entries, selectedItem = null, onDismiss = { showMenu = false },
        onItemSelected = { option ->
            when (option) {
                CardMenu.EDIT -> onEditCard(card.id)
                CardMenu.ADDITIONALS -> showAdditionals = true
                CardMenu.FILTER -> showFilters = true
                CardMenu.STATEMENT -> onReviewStatement(card.id)
                CardMenu.DELETE -> confirmDelete = true
            }
        },
        itemLabel = { it.label }, leading = { IconBadge(it.icon, it.color, size = 44.dp) },
    )
    if (showAdditionals && card != null) AdditionalsSheet(card, viewModel::saveAdditional, viewModel::deleteAdditional) { showAdditionals = false }
    if (confirmDelete) ConfirmDialog(
        title = "¿Eliminar esta tarjeta?",
        message = "También se borrarán sus compras, pagos y recordatorios. No se puede deshacer.",
        confirmLabel = "Eliminar",
        destructive = true,
        onConfirm = { confirmDelete = false; state.card?.let(viewModel::deleteCard) },
        onDismiss = { confirmDelete = false },
    )
    if (state.card != null) state.error?.let { MessageDialog("No se completó la operación", it, viewModel::clearError) }
    if (showFilters) CardFilterSheet(state, { viewModel.updateFilters(it); showFilters = false }, { showFilters = false })
}

@Composable
private fun CardDetailContent(
    card: CreditCard,
    tone: CardTone,
    state: CardDetailUiState,
    onFilters: (TransactionFilters) -> Unit,
    onAddTransaction: (Long) -> Unit,
    onAddPayment: (Long, String) -> Unit,
    onViewPayments: (Long, Long, Long) -> Unit,
    onTxClick: (Long, Long) -> Unit,
    onReviewStatement: (Long) -> Unit, onOpenPerson: (String) -> Unit,
    onAdditionals: () -> Unit,
) {
    val gutter = Modifier.padding(horizontal = 24.dp)
    val tile = Modifier.padding(horizontal = 14.dp)
    val list = rememberLazyListState()
    var seeAll by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().fieldAndSheet(list, 3, tone.fill, SolanceDesign.bg), list, contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)) {
        item(key = "card") {
            FlippableCreditCard(
                CardWithStats(card, state.outstandingBalance, state.availableCredit, state.usagePercentage,
                    state.creditBalance, state.overLimitAmount),
                // Sombra dura, del mismo color: la tarjeta flota sin gris encima del color.
                Modifier.padding(horizontal = 26.dp).drawBehind { drawRoundRect(tone.ink.copy(alpha = .14f), Offset(0f, 12.dp.toPx()), size, CornerRadius(30.dp.toPx())) },
            )
        }
        item(key = "balance") {
            val credit = state.creditBalance > 0
            Column(Modifier.padding(horizontal = 26.dp).padding(top = 32.dp)) {
                Text(if (credit) "Tienes a tu favor" else "Debes en esta tarjeta", color = tone.ink, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
                MoneyDisplay(if (credit) state.creditBalance else state.outstandingBalance, Modifier.padding(top = 10.dp, bottom = 6.dp), size = 168.sp, color = tone.ink)
            }
        }
        item(key = "actions") {
            Row(Modifier.padding(horizontal = 26.dp).padding(top = 20.dp, bottom = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("Pagar", { onAddPayment(card.id, "") }, Modifier.weight(1f), color = tone.ink, ink = tone.fill)
                BigButton("Agregar compra", { onAddTransaction(card.id) }, Modifier.weight(1.15f), ink = tone.ink, outlined = true)
            }
        }
        val shared = state.people.isNotEmpty()
        // Lo primero de la hoja lleva su esquina redonda, sea esto o las compras.
        if (shared) item(key = "people") {
            SheetTop(tone.fill) { CardPeople(state.people, card, tone, gutter.padding(top = 26.dp), { onAddPayment(card.id, "") }, onOpenPerson, onAdditionals) }
        }
        item(key = "tx-header") {
            SheetTop(if (shared) SolanceDesign.bg else tone.fill) {
                Column(gutter.padding(top = 26.dp, bottom = 10.dp)) {
                    Text("Lo que compraste", Modifier.semantics { heading() }, color = SolanceDesign.text, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp))
                    if (state.filters != TransactionFilters()) SolChip("Quitar filtros", true, { onFilters(TransactionFilters()) }, Modifier.padding(top = 10.dp), icon = SolIcons.Close)
                }
            }
        }
        val found = state.filteredTransactionDetails
        val transactions = if (seeAll || found.size <= PREVIEW + 1) found else found.take(PREVIEW)
        if (transactions.isEmpty()) item(key = "tx-empty") {
            Text(
                if (state.transactionDetails.isEmpty()) "Aún no hay compras en esta tarjeta."
                else "Ninguna compra coincide con estos filtros.",
                gutter.padding(vertical = 12.dp), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium,
            )
        }
        items(transactions, key = { it.transaction.id }) { detail ->
            Box(Modifier.animateItem().then(gutter)) {
                ExpenseSwipe(detail.transaction, detail.remainingAmount, Modifier.fillMaxWidth()) { actions ->
                    TransactionItem(detail, card, detail.transaction.id in state.duplicates, actions) { onTxClick(card.id, detail.transaction.id) }
                }
            }
        }
        if (transactions.size < found.size) item(key = "tx-more") {
            TextLink("Ver las ${found.size} compras", { seeAll = true }, Modifier.animateItem().then(gutter))
        }
        item(key = "statement") { StatementTile(card, state, tile.appear(1, list).padding(top = 22.dp)) { onReviewStatement(card.id) } }
        item(key = "dates") {
            TileRow(tile.appear(2, list).padding(top = 8.dp)) {
                DateTile("Próximo corte", card.cutoffDay, state.nextCutoffDate, SolLilac, Modifier.weight(1f).fillMaxHeight())
                val days = state.nextPaymentDate?.let { FormatUtils.daysUntil(it) }
                val urgent = state.currentPeriodBalance > 0 && days != null && days <= 3
                DateTile("Fecha de pago", card.paymentDueDay, state.nextPaymentDate, if (urgent) SolOrange else SolSun, Modifier.weight(1f).fillMaxHeight(), urgent)
            }
        }
        item(key = "credit") { CreditTile(card, state, tile.appear(3, list).padding(top = 8.dp)) }
        if (card.annualFee > 0 || state.waiver != null) item(key = "fee") { FeeTile(card, state, tile.appear(4, list).padding(top = 8.dp)) }
        state.rewards?.let { rewards -> item(key = "rewards") { RewardTile(rewards, tile.appear(4, list).padding(top = 8.dp)) } }
        item(key = "cycle") {
            Tile(SolSky, tile.appear(4, list).padding(top = 8.dp).fillMaxWidth()) {
                Text("Ciclo abierto", color = toneInk, style = MaterialTheme.typography.headlineMedium)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    listOf("Cargos" to state.currentPeriodPurchases, "Pagos" to state.currentPeriodPayments).forEach { (label, amount) ->
                        Column(Modifier.weight(1f)) {
                            StillAmount(amount, 54.sp, toneInk)
                            Text(label, color = toneInk, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                if (state.currentPeriodRefunds > 0) MetricLine("Devoluciones y bonificaciones", money(state.currentPeriodRefunds), Modifier.padding(top = 12.dp))
                state.openCyclePeriod?.let { period -> PillButton("Ver historial de pagos", { onViewPayments(card.id, period.startDate, period.endDate) }, Modifier.padding(top = 14.dp)) }
            }
        }
        item { Box(Modifier.navigationBarsPadding()) }
    }
}

private const val PREVIEW = 5

private enum class CardMenu(val label: String, val icon: ImageVector, val color: Color) {
    EDIT("Editar tarjeta", SolIcons.Edit, SolLilac), ADDITIONALS("Tarjetas adicionales", SolIcons.User, SolMint), FILTER("Filtrar compras", SolIcons.Filter, SolSky),
    STATEMENT("Comparar con mi estado de cuenta", SolIcons.Note, SolSun), DELETE("Eliminar tarjeta", SolIcons.Delete, SolOrange),
}

/** Lo que se debe de la tarjeta, por persona. Al tocar a alguien se ve todo lo que te debe y se le puede mandar. */
@Composable
private fun CardPeople(people: List<CardPerson>, card: CreditCard, tone: CardTone, modifier: Modifier, onPay: () -> Unit, onOpenPerson: (String) -> Unit, onAdditionals: () -> Unit) {
    val colors = PeopleColors.of(tone)
    Column(modifier) {
        Text("¿De quién es?", Modifier.semantics { heading() }, color = SolanceDesign.text, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp))
        val owing = people.filter { it.owes > 0 }
        val total = owing.sumOf { it.owes }
        if (owing.size > 1) ShareBar(
            owing.map { it.name }.zip(Split.portions(100, owing.map { (it.owes / total * 100_000).toInt() }).map { it.toInt() }), colors, Modifier.padding(top = 14.dp, bottom = 4.dp),
        )
        people.forEach { person ->
            val detail = if (person.isYou) "•• ${card.lastFourDigits}" else listOfNotNull(
                person.digits?.let { "Adicional •• $it" },
                when {
                    person.owes <= 0 -> "al corriente"
                    person.toYou >= person.owes -> "te lo debe a ti"
                    person.toYou > 0 -> "te debe ${money(person.toYou)} a ti"
                    person.dueNow > 0 && person.dueNow < person.owes -> "${money(person.dueNow)} en este corte"
                    person.digits == null -> if (person.purchases == 1) "1 compra" else "${person.purchases} compras"
                    else -> null
                },
            ).joinToString(" · ")
            FlatRow(if (person.isYou) "Tuyo" else person.label, detail, detailLines = 2, onClick = if (person.owes > 0) ({ if (person.isYou) onPay() else onOpenPerson(person.name) }) else null, onClickLabel = if (person.isYou) "Pagar" else "Ver lo que debe ${person.name}",
                leading = { PersonAvatar(person.name, colors) }) { Text(money(person.owes), color = SolanceDesign.text, style = AmountStyle, maxLines = 1) }
        }
        TextLink(if (card.additionalCards.isEmpty()) "Agregar tarjeta adicional" else "Tarjetas adicionales", onAdditionals, Modifier.offset(x = (-12).dp))
    }
}

/** Primer renglón de la hoja: su esquina redonda deja ver el color de la tarjeta. */
@Composable
private fun SheetTop(behind: Color, content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().background(behind).clip(SlabShape).background(SolanceDesign.bg)) { content() }

@Composable
private fun TransactionItem(
    detail: TransactionWithPayments,
    card: CreditCard,
    duplicate: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val tx = detail.transaction
    val paid = detail.remainingAmount <= 0.0
    Column { SolanceTxRow(
        description = tx.description, category = tx.category, dateMillis = tx.date, amount = tx.amount,
        card = card,
        remainingAmount = detail.remainingAmount,
        isMsi = tx.isInstallment, msiPaid = detail.paidInstallments, msiMonths = tx.installmentMonths,
        isPaid = paid, isReserved = tx.markedAsPaid && !paid, showCard = false, duplicate = duplicate,
        split = tx.split, owed = detail.owed,
        modifier = modifier, onClick = onClick,
    )
    if (tx.notes.isNotBlank()) Text(
        tx.notes, Modifier.padding(start = 66.dp, bottom = 10.dp), color = SolanceDesign.textDim,
        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
    ) }
}

/** Lo que toca pagar de este corte, del color de la tarjeta. */
@Composable
private fun StatementTile(card: CreditCard, state: CardDetailUiState, modifier: Modifier, onReview: () -> Unit) {
    val period = state.currentPeriod
    Tile(cardFill(card), modifier.fillMaxWidth(), lit = true) {
        Text(if (state.statementIsClosed) "Para no generar intereses" else "Pago estimado de este corte", color = toneInk, style = MaterialTheme.typography.titleMedium)
        MoneyDisplay(state.currentPeriodBalance, Modifier.padding(vertical = 8.dp), size = 112.sp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (period != null) {
                MetricLine(if (state.statementIsClosed) "Cerró el" else "Cierra el", FormatUtils.formatDayMonth(period.endDate))
                MetricLine("Paga antes del", FormatUtils.formatDayMonth(period.paymentDueDate))
            }
            if (state.statementIsClosed && state.statementPaymentsAfterClose > 0.0) {
                MetricLine("Saldo al corte", money(state.statementClosingBalance))
                MetricLine("Abonado después del corte", money(state.statementPaymentsAfterClose))
            }
            PillButton("Comparar con mi estado de cuenta", onReview, Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun DateTile(label: String, day: Int, next: Long?, color: Color, modifier: Modifier, urgent: Boolean = false) {
    val days = next?.let { FormatUtils.daysUntil(it) }
    Tile(color, modifier.heightIn(min = 156.dp), lit = urgent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = toneInk, style = MaterialTheme.typography.titleSmall)
            if (urgent) Icon(SolIcons.Warning, null, Modifier.size(22.dp), tint = toneInk)
        }
        Column {
            Text(days?.let { FormatUtils.relativeDays(it).replaceFirstChar(Char::titlecase) } ?: "Día $day", color = toneInk, style = MaterialTheme.typography.headlineLarge)
            Text(next?.let(FormatUtils::formatDayMonth) ?: "de cada mes", color = toneInk, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** El mosaico completo es el límite: la parte llena es lo que ya usas. */
@Composable
private fun CreditTile(card: CreditCard, state: CardDetailUiState, modifier: Modifier) {
    val hasLimit = card.creditLimit > 0
    val usage = state.usagePercentage
    val tone = screenTone(if (usage > 70f) SolOrange else SolMint)
    val level = tone.pale(.5f)
    val progress = rememberChartProgress(card.id)
    CompositionLocalProvider(LocalTone provides tone) {
        Column(
            modifier.fillMaxWidth().clip(TileShape).background(level).drawBehind {
                drawRect(tone.fill, size = Size(size.width * (usage / 100f).coerceIn(0f, 1f) * progress.value, size.height))
            }.padding(20.dp),
        ) {
            if (hasLimit) {
                Text("Crédito disponible", color = tone.ink, style = MaterialTheme.typography.titleSmall)
                StillAmount(state.availableCredit, 72.sp, tone.ink, Modifier.padding(vertical = 6.dp), cents = false)
            }
            Text(
                when {
                    !hasLimit -> "Registra el límite de tu tarjeta para ver cuánto crédito te queda."
                    state.overLimitAmount > 0.0 -> "Te pasaste del límite por ${money(state.overLimitAmount)}."
                    state.creditBalance > 0.0 -> "Tienes ${money(state.creditBalance)} a favor."
                    usage > 70f -> "Usas ${formatPercent(usage.toDouble())}. Pagar antes del corte ayuda a bajarlo."
                    usage > 30f -> "Usas ${formatPercent(usage.toDouble())}. Lo ideal es quedar debajo del 30%."
                    else -> "Usas ${formatPercent(usage.toDouble())}: vas bien, menos del 30% de tu límite."
                },
                color = tone.ink, style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/** Millas, puntos o cashback que lleva el ciclo abierto. */
@Composable
private fun RewardTile(rewards: RewardTotal, modifier: Modifier) = Tile(SolLilac, modifier.fillMaxWidth()) {
    val pending = "Falta saber a cuánto está el dólar para contar tus compras en pesos. Conéctate a internet un momento."
    // Lo comprado en dólares sí se sabe: solo se espera si no hay nada que mostrar.
    if (rewards.missingRate && !RewardsCalculator.isAny(rewards.kind, rewards.year)) {
        Text("Tus ${rewards.kind.many}", color = toneInk, style = MaterialTheme.typography.headlineMedium)
        Text(pending, Modifier.padding(top = 6.dp), color = toneInk, style = MaterialTheme.typography.titleSmall)
        return@Tile
    }
    Text("En este ciclo llevas", color = toneInk, style = MaterialTheme.typography.titleSmall)
    BigAmount(rewardNumber(rewards.kind, rewards.amount), Modifier.padding(vertical = 6.dp), 72.sp, toneInk)
    Text(RewardsCalculator.label(rewards, LocalHideAmounts.current), color = toneInk, style = MaterialTheme.typography.titleMedium)
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rewards.worth?.takeIf { rewards.kind != RewardKind.CASHBACK && it >= 1 }?.let { MetricLine("Valen cerca de", money(it)) }
        MetricLine("En ${rewards.calendarYear}", rewardNumber(rewards.kind, rewards.year))
        Text(if (rewards.missingRate) pending else REWARDS_NOTE, color = toneSoft, style = MaterialTheme.typography.bodySmall)
    }
}

internal const val REWARDS_NOTE = "Es un cálculo con lo que registraste. Tu banco puede contarlo distinto."

/** Lo que cobra la tarjeta por tenerla y cuánto falta gastar para evitarlo. */
@Composable
private fun FeeTile(card: CreditCard, state: CardDetailUiState, modifier: Modifier) {
    val waiver = state.waiver
    val monthly = card.annualFeeMonth == null
    val warn = waiver != null && FeeWaiver.shouldWarn(waiver)
    Tile(if (warn) SolOrange else SolPink, modifier.fillMaxWidth(), lit = warn) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (monthly) "Comisión mensual" else "Anualidad", Modifier.weight(1f), color = toneInk, style = MaterialTheme.typography.headlineMedium)
            Text(money(card.annualFee), color = toneInk, style = MaterialTheme.typography.headlineMedium)
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.nextFee?.let { MetricLine("Se cobra en", it.format(DateTimeFormatter.ofPattern("MMMM yyyy", FormatUtils.mexicanLocale))) }
            if (waiver != null) {
                ProgressBar((waiver.spent / waiver.goal).toFloat().coerceIn(0f, 1f), Modifier.fillMaxWidth())
                Text(
                    if (waiver.missing <= 0) "Ya gastaste lo necesario: no deberían cobrártela."
                    else "Gasta ${money(waiver.missing)} más antes del ${waiver.deadline.format(DateTimeFormatter.ofPattern("d 'de' MMMM", FormatUtils.mexicanLocale))} para no pagarla.",
                    color = toneInk, style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun CardFilterSheet(state: CardDetailUiState, onApply: (TransactionFilters) -> Unit, onDismiss: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(state.filters) }
    SolSheet("Filtrar compras", onDismiss) {
        ChipGroup("Estado") {
            listOf(
                PaymentStatusFilter.ALL to "Todas",
                PaymentStatusFilter.NOT_PAID to "Pendientes",
                PaymentStatusFilter.FULLY_PAID to "Pagadas",
                PaymentStatusFilter.MARKED_AS_PAID to "Apartadas",
            ).forEach { (status, label) ->
                SolChip(label, draft.paymentStatus == status, { draft = draft.copy(paymentStatus = status) })
            }
        }
        if (state.availableCategories.isNotEmpty()) ChipGroup("Categoría") {
            SolChip("Todas", draft.selectedCategory == null, { draft = draft.copy(selectedCategory = null) })
            state.availableCategories.forEach { category ->
                SolChip(category, draft.selectedCategory == category, { draft = draft.copy(selectedCategory = category) },
                    icon = categoryIcon(category))
            }
        }
        if (state.availablePeriods.isNotEmpty()) ChipGroup("Período") {
            SolChip("Todos", draft.selectedPeriod == null, { draft = draft.copy(selectedPeriod = null) })
            state.availablePeriods.take(6).forEach { period: BillingPeriod ->
                SolChip(period.periodName, draft.selectedPeriod?.startDate == period.startDate,
                    { draft = draft.copy(selectedPeriod = period) })
            }
        }
        ChipGroup("Ordenar por") {
            listOf(
                TransactionSortOption.DATE_DESC to "Más recientes",
                TransactionSortOption.DATE_ASC to "Más antiguas",
                TransactionSortOption.AMOUNT_DESC to "Monto mayor",
                TransactionSortOption.AMOUNT_ASC to "Monto menor",
                TransactionSortOption.ALPHA_ASC to "A-Z",
                TransactionSortOption.ALPHA_DESC to "Z-A",
            ).forEach { (option, label) ->
                SolChip(label, draft.sortOption == option, { draft = draft.copy(sortOption = option) })
            }
        }
        BigButton("Aplicar filtros", { onApply(draft) }, Modifier.fillMaxWidth())
    }
}
