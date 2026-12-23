package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.RowGroup
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.viewmodel.MerchantsViewModel

@Composable
fun MerchantsScreen(viewModel: MerchantsViewModel, onNavigateBack: () -> Unit) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    MerchantsContent(rules, onNavigateBack, viewModel::forget)
}

@Composable
internal fun MerchantsContent(rules: List<MerchantRule>?, onNavigateBack: () -> Unit, onForget: (MerchantRule) -> Unit) {
    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).screenInsets()) {
        SolTopBar("Comercios aprendidos", onNavigateBack)
        when {
            rules == null -> LoadingIndicator()
            rules.isEmpty() -> MessageState("Aún no has corregido ninguno",
                "Cuando cambies el nombre o la categoría de una compra por revisar, Solance puede recordarlo para la próxima.", icon = SolIcons.Store)
            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp + navigationBarInset())) {
                Text("Así llegarán sus próximos avisos. Si borras uno, vuelve a leerse como lo escribe el banco.", Modifier.padding(vertical = 12.dp),
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
                RowGroup(rules) { rule ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        MerchantBadge(rule.name, rule.category)
                        Column(Modifier.weight(1f)) {
                            Text(rule.name, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${rule.category} · el banco dice «${rule.key}»", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconBtn(SolIcons.Delete, "Olvidar ${rule.name}", { onForget(rule) }, filled = false, tint = SolanceDesign.textDim)
                    }
                }
            }
        }
    }
}
