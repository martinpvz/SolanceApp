package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.FlatRow
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.tonePanel
import com.example.solanceapp.ui.theme.SolMint
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.viewmodel.MerchantsViewModel

@Composable
fun MerchantsScreen(viewModel: MerchantsViewModel, onNavigateBack: () -> Unit) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    MerchantsContent(rules, onNavigateBack, viewModel::forget)
}

@Composable
internal fun MerchantsContent(rules: List<MerchantRule>?, onNavigateBack: () -> Unit, onForget: (MerchantRule) -> Unit) {
    ColorScreen("Comercios aprendidos", onNavigateBack, screenTone(SolMint)) {
        when {
            rules == null -> LoadingIndicator()
            rules.isEmpty() -> MessageState("Aún no has corregido ninguno",
                "Cuando cambies el nombre o la categoría de una compra por revisar, Solance puede recordarlo para la próxima.")
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 24.dp, end = 12.dp, bottom = 40.dp + navigationBarInset())) {
                item(key = "intro") {
                    Text("Así llegarán sus próximos avisos. Si borras uno, vuelve a leerse como lo escribe el banco.", Modifier.padding(top = 6.dp, bottom = 20.dp, end = 24.dp),
                        color = toneInk, style = MaterialTheme.typography.titleMedium)
                }
                items(rules, key = { it.key }) { rule ->
                    FlatRow(rule.name, "${rule.category} · el banco dice «${rule.key}»", Modifier.animateItem(), detailLines = 2,
                        leading = { MerchantBadge(rule.name, rule.category, fill = tonePanel) }) {
                        IconBtn(SolIcons.Delete, "Olvidar ${rule.name}", { onForget(rule) }, filled = false)
                    }
                }
            }
        }
    }
}
