package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.cardTone
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.theme.AmountStyle
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.FlatRow
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.LocalTone
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.Slab
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.StillAmount
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.bottomFill
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.dayText
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.tileFill
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PersonPurchase
import com.example.solanceapp.utils.PersonSummaries
import com.example.solanceapp.utils.shareText
import com.example.solanceapp.utils.tryStart
import com.example.solanceapp.viewmodel.PersonViewModel

/** Lo que te debe una persona en todas tus tarjetas, listo para mandárselo. */
@Composable
fun PersonScreen(viewModel: PersonViewModel, onNavigateBack: () -> Unit, onPurchaseClick: (Long, Long) -> Unit, onAddPayment: (Long, String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) { viewModel.onResume(); onPauseOrDispose { } }
    val context = LocalContext.current
    val hideAmounts = LocalHideAmounts.current
    val summary = state.summary
    val tone = screenTone(SolSun)
    val list = rememberLazyListState()
    val fills = summary.cards.associate { it.card.id to screenTone(cardFill(it.card)).fill }
    ColorScreen(summary.name, onNavigateBack, tone, bottom = list.bottomFill(fills, tone.fill)) {
        val error = state.error
        when {
            state.isLoading -> LoadingIndicator()
            error != null -> MessageState("No pudimos hacer la cuenta", error)
            summary.cards.isEmpty() -> MessageState("Están a mano", "${summary.name} no te debe nada en tus tarjetas.")
            else -> LazyColumn(Modifier.fillMaxSize().testTag("person-list"), list, contentPadding = PaddingValues(bottom = navigationBarInset())) {
                item(key = "total") {
                    Column(Modifier.padding(horizontal = 24.dp).padding(top = 4.dp, bottom = 26.dp)) {
                        Text("Te debe", color = tone.ink, style = MaterialTheme.typography.titleMedium)
                        MoneyDisplay(summary.total, Modifier.padding(top = 8.dp), size = 150.sp)
                        val count = summary.purchases.size
                        Text(
                            when {
                                !summary.hasLater -> "${if (count == 1) "1 compra" else "$count compras"} en ${if (summary.cards.size == 1) summary.cards.single().card.cardNickname else "${summary.cards.size} tarjetas"}"
                                MoneyMath.toMinor(summary.now) <= 0L -> "Va al corriente. Son los meses que faltan."
                                else -> "Por ahora le tocan ${money(summary.now)}. Lo demás son meses que faltan."
                            },
                            Modifier.padding(top = 10.dp), color = tone.ink, style = MaterialTheme.typography.titleMedium,
                        )
                        BigButton("Mandar resumen", { context.tryStart(shareText(PersonSummaries.message(summary, hideAmounts))) },
                            Modifier.fillMaxWidth().padding(top = 20.dp), icon = SolIcons.Export)
                        if (hideAmounts) Text("Tienes los montos ocultos: el resumen se manda sin cantidades.", Modifier.padding(top = 10.dp), color = tone.ink, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                summary.cards.forEachIndexed { order, debt ->
                    val card = debt.card
                    item(key = "card-${card.id}", contentType = card.id) {
                        val cardTone = screenTone(cardFill(card))
                        val under = if (order == 0) tone.fill else screenTone(cardFill(summary.cards[order - 1].card)).fill
                        Slab(cardTone, under, padding = PaddingValues(start = 26.dp, end = 26.dp, top = 24.dp, bottom = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(card.cardNickname, Modifier.weight(1f), color = cardTone.ink, style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                StillAmount(debt.total, 38.sp, cardTone.ink)
                            }
                        }
                    }
                    items(debt.purchases, key = { "tx-${it.purchase.id}" }, contentType = { card.id }) { item ->
                        val cardTone = screenTone(cardFill(card))
                        CompositionLocalProvider(LocalTone provides cardTone) {
                            Box(Modifier.background(cardTone.fill).padding(horizontal = 26.dp)) {
                                FlatRow(item.purchase.description, detail(item), detailLines = 2, onClick = { onPurchaseClick(card.id, item.purchase.id) }, onClickLabel = "Ver compra",
                                    leading = { MerchantBadge(item.purchase.description, item.purchase.category, fill = tileFill(cardFill(card))) }) {
                                    Text(money(item.owes), color = toneInk, style = AmountStyle, maxLines = 1)
                                }
                            }
                        }
                    }
                    item(key = "pay-${card.id}", contentType = card.id) {
                        val cardTone = screenTone(cardFill(card))
                        CompositionLocalProvider(LocalTone provides cardTone) {
                            Box(Modifier.fillMaxWidth().background(cardTone.fill).padding(start = 26.dp, end = 26.dp, top = 4.dp, bottom = 22.dp)) {
                                TextLink("Registrar un pago", { onAddPayment(card.id, summary.name) }, Modifier.offset(x = (-12).dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun detail(item: PersonPurchase): String = listOfNotNull(
    if (!item.purchase.isInstallment) dayText(item.purchase.date) else if (item.upToDate) "Al corriente · Próxima de ${money(item.now)}" else "${money(item.now)} este mes",
    "Ya puso ${money(item.paid)}".takeIf { MoneyMath.toMinor(item.paid) > 0 && !item.purchase.isInstallment },
    "${item.percent}% de ${money(item.price)}".takeIf { item.percent < 100 && !item.purchase.isInstallment },
).joinToString(" · ")
