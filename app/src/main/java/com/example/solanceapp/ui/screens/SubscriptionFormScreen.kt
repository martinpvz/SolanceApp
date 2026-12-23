package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.AmountScreen
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.tonePanel
import com.example.solanceapp.ui.theme.SolLilac
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CardChips
import com.example.solanceapp.ui.components.CategoryField
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.DateField
import com.example.solanceapp.ui.components.FormSwitch
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.NumericKeypad
import com.example.solanceapp.ui.components.SavedOverlay
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.handleKeypad
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.viewmodel.SubscriptionViewModel

private val popular = listOf("Netflix", "Spotify", "YouTube", "Disney+", "HBO Max", "Prime Video", "iCloud", "ChatGPT", "Smart Fit", "Telcel")

@Composable
fun SubscriptionFormScreen(viewModel: SubscriptionViewModel, onNavigateBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onNavigateBack() }
    val gutter = Modifier.padding(horizontal = 16.dp)
    val card = state.cards.find { it.id == state.cardId }
    val yearly = state.amount.toDoubleOrNull()?.let {
        when (state.frequency) {
            RecurringFrequency.WEEKLY -> it * 52
            RecurringFrequency.MONTHLY -> it * 12
            RecurringFrequency.BIMONTHLY -> it * 6
            RecurringFrequency.YEARLY -> null
        }
    }

    Box(Modifier.fillMaxSize()) {
        AmountScreen(
            if (viewModel.isEdit) "Editar suscripción" else "Nueva suscripción", onNavigateBack,
            fill = if (card != null) cardFill(card) else SolLilac, amount = state.amount,
            caption = if (yearly != null && yearly > 0) "Son ${money(yearly)} al año" else "Cuánto te cobran cada vez",
            actions = { if (viewModel.isEdit) IconBtn(SolIcons.Delete, "Eliminar suscripción", { confirmDelete = true }, filled = false) },
            footer = {
                NumericKeypad({ handleKeypad(it, state.amount, viewModel::updateAmount) })
                BigButton(if (viewModel.isEdit) "Guardar cambios" else "Agregar suscripción", viewModel::save, Modifier.fillMaxWidth(),
                    enabled = !state.isSaving && !state.isSaved)
            },
        ) {
                AnimatedVisibility(state.name.isEmpty() && !viewModel.isEdit) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(popular, key = { it }) { name ->
                            Column(Modifier.springTap(onClickLabel = "Usar $name") { viewModel.updateName(name) }.width(68.dp).padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                MerchantBadge(name, "Suscripciones", size = 60.dp, fill = tonePanel)
                                Text(name, color = toneInk, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                SolField(state.name, viewModel::updateName, "¿Qué se cobra?", gutter, placeholder = "Ej. Internet de casa", icon = SolIcons.Subscription,
                    imeAction = ImeAction.Done)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RecurringFrequency.entries, key = { it.name }) { SolChip(it.label, state.frequency == it, { viewModel.updateFrequency(it) }) }
                }
                DateField(state.nextDate, viewModel::updateNextDate, gutter, label = "Próximo cobro")
                CardChips(state.cards, state.cardId, viewModel::selectCard)
                CategoryField(state.category, viewModel::updateCategory, gutter)
                FormSwitch(
                    "Registrarla sola", state.autoRegister, viewModel::updateAutoRegister, SolIcons.Sparkle, gutter,
                    detail = if (state.autoRegister) "La compra se agrega el día del cobro." else "Ese día te la dejamos en Por revisar.",
                )
                if (viewModel.isEdit) FormSwitch(
                    "Suscripción activa", state.active, viewModel::updateActive, if (state.active) SolIcons.Play else SolIcons.Pause, gutter,
                    detail = if (state.active) "Cuenta en tu total del mes." else "En pausa: no se registra ni suma.",
                )
        }
        SavedOverlay(state.isSaved, onNavigateBack)
    }
    if (confirmDelete) ConfirmDialog(
        title = "¿Eliminar esta suscripción?",
        message = "Las compras que ya registró se conservan. Si solo la suspendiste, puedes dejarla en pausa.",
        confirmLabel = "Eliminar", destructive = true,
        onConfirm = { confirmDelete = false; viewModel.delete() }, onDismiss = { confirmDelete = false },
    )
    state.error?.let { MessageDialog("Revisa la suscripción", it, viewModel::clearError) }
}
