package com.example.solanceapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.CardAdvice
import com.example.solanceapp.utils.ForeignCurrency
import com.example.solanceapp.viewmodel.AddTransactionUiState
import com.example.solanceapp.viewmodel.AddTransactionViewModel

/** Qué tarjeta conviene para esta compra. Tocarlo la elige; si ya está elegida, solo lo confirma. */
@Composable
fun AdviceHint(best: CardAdvice, selected: Boolean, category: String, modifier: Modifier = Modifier, onUse: () -> Unit) {
    if (!best.fits) return
    Row(
        modifier.fillMaxWidth().then(if (selected) Modifier else Modifier.springTap(onClickLabel = "Usar esta tarjeta", onClick = onUse))
            .clip(RoundedCornerShape(18.dp)).background(SolanceDesign.surface).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(if (selected) SolIcons.Check else SolIcons.Sparkle, null, Modifier.size(20.dp), tint = accentInk)
        Column(Modifier.weight(1f)) {
            Text(if (selected) "Buena elección" else "Te conviene ${best.card.cardNickname} · ${best.card.lastFourDigits}",
                color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
            Text(best.reason(category), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
        if (!selected) Text("Usar", color = accentInk, style = MaterialTheme.typography.labelLarge)
    }
}

/** Etiquetas, reembolso y divisa: útiles a veces, así que esperan plegadas hasta que alguna se usa. */
@Composable
fun MoreDetails(state: AddTransactionUiState, viewModel: AddTransactionViewModel, modifier: Modifier) {
    val used = state.tags.isNotEmpty() || state.reimbursable || state.foreignCurrency != null
    var open by rememberSaveable { mutableStateOf(false) }
    if (!open && !used) {
        FormRow("Etiquetas, reembolso u otra divisa", "Más detalles", modifier, "Mostrar más detalles",
            leading = { Icon(SolIcons.Add, null, Modifier.size(20.dp), tint = SolanceDesign.textDim) }) { open = true }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TagsField(state.tags, state.knownTags, viewModel::addTag, viewModel::removeTag, modifier)
        FormSwitch("Me lo van a pagar", state.reimbursable, viewModel::setReimbursable, SolIcons.User, modifier,
            detail = "Queda en «Por cobrar» hasta que te lo paguen")
        FormSwitch("Pagué en otra divisa", state.foreignCurrency != null, { viewModel.updateForeignCurrency(if (it) "USD" else null) }, SolIcons.Travel, modifier,
            detail = state.foreignLabel?.let { "$it, además del importe en pesos" })
        AnimatedVisibility(state.foreignCurrency != null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val codes = (listOfNotNull(state.foreignCurrency) + ForeignCurrency.common).distinct()
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(codes.sortedBy { code -> ForeignCurrency.common.indexOf(code) }, key = { it }) { code ->
                        SolChip(code, state.foreignCurrency == code, { viewModel.updateForeignCurrency(code) })
                    }
                }
                SolField(state.foreignAmount, viewModel::updateForeignAmount, "Importe en ${state.foreignCurrency ?: "la otra divisa"}", modifier,
                    placeholder = "0.00", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsField(tags: List<String>, known: List<String>, onAdd: (String) -> Unit, onRemove: (String) -> Unit, modifier: Modifier) {
    var draft by remember { mutableStateOf("") }
    val suggestions = known.filter { it !in tags && (draft.isBlank() || it.startsWith(draft.trim().trimStart('#').lowercase())) }.take(6)
    fun commit(text: String) { onAdd(text); draft = "" }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Un espacio o una coma cierran la etiqueta; también guardar el teclado.
        SolField(draft, { if (it.endsWith(' ') || it.endsWith(',')) commit(it) else draft = it }, "Etiquetas", placeholder = "Ej. viaje-oaxaca",
            icon = SolIcons.General, imeAction = ImeAction.Done, onDone = { if (draft.isNotBlank()) commit(draft) })
        if (tags.isNotEmpty() || suggestions.isNotEmpty() || draft.isNotBlank()) FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tags.forEach { SolChip("#$it", true, { onRemove(it) }, icon = SolIcons.Close) }
            if (draft.isNotBlank()) SolChip("Agregar", false, { commit(draft) }, icon = SolIcons.Add)
            suggestions.forEach { SolChip("#$it", false, { commit(it) }) }
        }
    }
}
