package com.example.solanceapp.ui.screens

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.example.solanceapp.ui.components.cardSwatch
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.litTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.cardColor
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.Cashback
import com.example.solanceapp.data.model.Reward
import com.example.solanceapp.data.model.RewardKind
import com.example.solanceapp.data.model.WaiverPeriod
import com.example.solanceapp.ui.components.CategorySheet
import com.example.solanceapp.ui.components.FormSwitch
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.SegmentedControl
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.SavedOverlay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.AddEditCardUiState
import com.example.solanceapp.viewmodel.AddEditCardViewModel
import com.example.solanceapp.viewmodel.CardWithStats
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle

@Composable
fun AddEditCardScreen(
    viewModel: AddEditCardViewModel,
    onNavigateBack: () -> Unit,
    isEdit: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val gutter = Modifier.padding(horizontal = 16.dp)
    val chips = PaddingValues(horizontal = 16.dp)
    // La pantalla se pinta del color que se va eligiendo.
    val fill = cardColor(state.customGradientId)
    val tone = remember(fill) { CardTone.of(fill) }

    Box(Modifier.fillMaxSize()) {
        ColorScreen(if (isEdit) "Editar tarjeta" else "Nueva tarjeta", onNavigateBack, tone, Modifier.imePadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CreditCardView(state.preview(), Modifier.padding(horizontal = 26.dp).drawBehind {
                    drawRoundRect(tone.ink.copy(alpha = .14f), Offset(0f, 12.dp.toPx()), size, CornerRadius(30.dp.toPx()))
                })
                Box(Modifier.padding(top = 22.dp, bottom = 10.dp)) { ColorPicker(state.customGradientId, viewModel::updateCustomGradient) }

                SolField(state.cardNickname, viewModel::updateCardNickname, "Nombre", gutter,
                    placeholder = "Ej. Tarjeta de diario", error = state.cardNicknameError)
                Eyebrow("Banco", Modifier.padding(horizontal = 24.dp).padding(top = 14.dp))
                LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BankType.entries, key = { it.name }) { SolChip(it.getDisplayName(), state.bankType == it, { viewModel.updateBankType(it) }) }
                }
                Eyebrow("Red", Modifier.padding(horizontal = 24.dp).padding(top = 14.dp))
                LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CardType.entries, key = { it.name }) { SolChip(it.getDisplayName(), state.cardType == it, { viewModel.updateCardType(it) }) }
                }
                SolField(state.lastFourDigits, viewModel::updateLastFourDigits, "Últimos 4 dígitos", gutter,
                    placeholder = "0000", keyboardType = KeyboardType.Number, error = state.lastFourDigitsError)
                SolField(state.creditLimit, viewModel::updateCreditLimit, "Límite de crédito", gutter,
                    placeholder = "0.00", keyboardType = KeyboardType.Decimal, prefix = "$", error = state.creditLimitError)
                Row(gutter, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SolField(state.cutoffDay, viewModel::updateCutoffDay, "Día de corte", Modifier.weight(1f),
                        placeholder = "15", keyboardType = KeyboardType.Number, error = state.cutoffDayError)
                    SolField(state.paymentDueDay, viewModel::updatePaymentDueDay, "Día de pago", Modifier.weight(1f),
                        placeholder = "5", keyboardType = KeyboardType.Number, error = state.paymentDueDayError, imeAction = ImeAction.Done)
                }
                FeeFields(state, viewModel, gutter, chips)
                RewardFields(state, viewModel, gutter, chips)
            }
            BigButton(if (isEdit) "Guardar cambios" else "Agregar tarjeta", viewModel::saveCard,
                gutter.fillMaxWidth().navigationBarsPadding().padding(vertical = 12.dp), enabled = !state.isLoading && !state.isSaved)
        }
        SavedOverlay(state.isSaved, onNavigateBack)
    }
    state.error?.let { MessageDialog("Revisa la tarjeta", it, viewModel::clearError) }
}

/** La tarjeta se va armando mientras se llena el formulario. */
private fun AddEditCardUiState.preview(): CardWithStats {
    val card = CreditCard(
        cardNickname = cardNickname.ifBlank { "Mi tarjeta" },
        cardType = cardType,
        bankType = bankType,
        lastFourDigits = lastFourDigits.padEnd(4, '•').take(4),
        creditLimit = creditLimit.toDoubleOrNull() ?: 0.0,
        cutoffDay = cutoffDay.toIntOrNull()?.coerceIn(1, 31) ?: 1,
        paymentDueDay = paymentDueDay.toIntOrNull()?.coerceIn(1, 31) ?: 1,
        customGradientId = customGradientId,
    )
    return CardWithStats(card, outstandingBalance = 0.0, availableCredit = card.creditLimit, usagePercentage = 0f)
}

@Composable
private fun ColorPicker(selected: String?, onSelect: (String?) -> Unit) {
    val options =
        // Una tarjeta de antes conserva su color aunque ya no se ofrezca.
        listOf<Pair<String?, String>>(null to "Lima Solance") + (CardColorPalette.legacy.filter { it.id == selected } + CardColorPalette.gradients).map { it.id to it.name }
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().height(132.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(options, key = { it.first ?: "default" }) { (id, name) ->
            val active = id == selected
            Box(
                Modifier.size(62.dp).clip(CircleShape)
                    .selectable(active, role = Role.RadioButton) { onSelect(id) }
                    .semantics { contentDescription = "Color $name" }
                    .border(3.dp, if (active) toneInk else Color.Transparent, CircleShape)
                    .padding(6.dp).clip(CircleShape).cardSwatch(id).border(2.dp, Color.White.copy(alpha = .5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (active) Icon(SolIcons.Check, null, Modifier.size(22.dp), tint = litTone(cardColor(id)).ink)
            }
        }
    }
}

/** Anualidad o comisión, y cuánto hay que gastar para que no la cobren. */
@Composable
private fun FeeFields(state: AddEditCardUiState, viewModel: AddEditCardViewModel, modifier: Modifier, chips: PaddingValues) {
    FormSwitch("Cobra anualidad o comisión", state.hasFee, viewModel::setHasFee, SolIcons.Calendar, modifier,
        detail = "Te decimos cuándo toca y si puedes evitarla")
    AnimatedVisibility(state.hasFee) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SegmentedControl(listOf(true, false), state.feeMonth != null,
                { yearly -> viewModel.updateFeeMonth(if (yearly) state.feeMonth ?: LocalDate.now().monthValue else null) },
                { if (it) "Una vez al año" else "Cada mes" }, modifier)
            SolField(state.fee, viewModel::updateFee, "Cuánto cobra", modifier, placeholder = "0.00", keyboardType = KeyboardType.Decimal, prefix = "$",
                imeAction = ImeAction.Done)
            if (state.feeMonth != null) LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Month.entries) { month ->
                    SolChip(month.getDisplayName(TextStyle.FULL, FormatUtils.mexicanLocale).replaceFirstChar(Char::titlecase),
                        state.feeMonth == month.value, { viewModel.updateFeeMonth(month.value) })
                }
            }
            FormSwitch("No la cobra si gastas cierto monto", state.hasWaiver, viewModel::setHasWaiver, SolIcons.Budget, modifier)
            AnimatedVisibility(state.hasWaiver) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentedControl(WaiverPeriod.entries, state.waiverPeriod, viewModel::updateWaiverPeriod, { it.label }, modifier)
                    SolField(state.waiverSpend, viewModel::updateWaiverSpend, "Gasto mínimo", modifier, placeholder = "200.00",
                        keyboardType = KeyboardType.Decimal, prefix = "$", imeAction = ImeAction.Done)
                }
            }
        }
    }
}

/** Cashback, millas o puntos, en general y por categoría. Sirve para saber cuánto ganas y qué tarjeta conviene. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RewardFields(state: AddEditCardUiState, viewModel: AddEditCardViewModel, modifier: Modifier, chips: PaddingValues) {
    val kind = state.rewardKind
    Eyebrow("Qué te da por comprar", Modifier.padding(horizontal = 24.dp).padding(top = 14.dp))
    LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf(null) + RewardKind.entries) { SolChip(it?.label ?: "Nada", kind == it, { viewModel.updateRewardKind(it) }) }
    }
    if (kind == null) return
    val units = kind != RewardKind.CASHBACK
    var picking by rememberSaveable { mutableStateOf(false) }
    if (picking) CategorySheet("¿En qué categoría?", null, { picking = false; if (it !in state.rates) viewModel.updateRate(it, "") }, { picking = false })
    if (units) {
        SolField(state.program, viewModel::updateProgram, "Programa (opcional)", modifier, placeholder = "Ej. ${Reward.programs(kind).first()}", icon = SolIcons.Gift)
        LazyRow(contentPadding = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Reward.programs(kind)) { name -> SolChip(name, state.program == name, { viewModel.updateProgram(if (state.program == name) "" else name) }) }
        }
        SegmentedControl(listOf(true, false), state.perDollar, viewModel::setPerDollar, { if (it) "Por dólar" else "Por pesos" }, modifier.padding(top = 6.dp))
        val dollarToday by viewModel.dollarToday.collectAsStateWithLifecycle(null)
        // Con letra grande no caben juntos: van uno debajo del otro.
        val stacked = LocalDensity.current.fontScale > 1.3f
        FlowRow(modifier, maxItemsInEachRow = if (stacked) 1 else 2, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SolField(state.rates[Cashback.BASE].orEmpty(), { viewModel.updateRate(Cashback.BASE, it) }, if (state.perDollar) "${kind.label} por dólar" else "${kind.label} que da", Modifier.weight(1f), placeholder = "1", keyboardType = KeyboardType.Decimal)
            SolField(state.every, viewModel::updateEvery, if (state.perDollar) "Tipo de cambio" else "Por cada", Modifier.weight(1f),
                placeholder = if (state.perDollar) "Automático" else "10", keyboardType = KeyboardType.Decimal, prefix = "$".takeIf { !state.perDollar || state.every.isNotEmpty() }, imeAction = ImeAction.Done)
        }
        if (state.perDollar) Text(
            if (state.every.isNotEmpty()) "Se usará ese para todas tus compras. Déjalo vacío para usar el de cada día."
            else "Cada compra usa el dólar de referencia de su fecha." + dollarToday?.let { " Hoy está en ${FormatUtils.formatCurrency(it)}." }.orEmpty(),
            Modifier.padding(horizontal = 24.dp), color = toneInk, style = MaterialTheme.typography.bodyMedium)
    } else SolField(state.rates[Cashback.BASE].orEmpty(), { viewModel.updateRate(Cashback.BASE, it) }, "En todas tus compras, en %", modifier,
        placeholder = "1", keyboardType = KeyboardType.Decimal, icon = SolIcons.Gift, imeAction = ImeAction.Done)
    state.rates.filterKeys { it != Cashback.BASE }.forEach { (category, rate) ->
        Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SolField(rate, { viewModel.updateRate(category, it) }, if (units) "$category, ${kind.many}" else "$category, en %", Modifier.weight(1f), placeholder = if (units) "2" else "5",
                keyboardType = KeyboardType.Decimal, icon = categoryIcon(category), imeAction = ImeAction.Done)
            IconBtn(SolIcons.Close, "Quitar $category", { viewModel.removeRate(category) }, filled = false)
        }
    }
    TextLink("Agregar una categoría que da más", { picking = true }, modifier)
    if (units) SolField(state.thousandWorth, viewModel::updateThousandWorth, "Cuánto valen 1,000 ${kind.many} (opcional)", modifier,
        placeholder = "100", keyboardType = KeyboardType.Decimal, prefix = "$", imeAction = ImeAction.Done)
    FormSwitch("¿También en compras a meses?", state.rewardsInstallments, viewModel::setRewardsInstallments, SolIcons.Calendar, modifier,
        detail = "Varios bancos ya no dan nada en meses sin intereses")
}
