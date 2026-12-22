package com.example.solanceapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk

/** Hoja inferior con el estilo de la app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = SolanceDesign.surface,
        contentColor = SolanceDesign.text,
        scrimColor = Color.Black.copy(alpha = 0.6f),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                title,
                Modifier.padding(bottom = 12.dp).semantics { heading() },
                color = SolanceDesign.text,
                style = MaterialTheme.typography.headlineMedium,
            )
            content()
        }
    }
}

/** Grupo de opciones con título dentro de una hoja de filtros. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipGroup(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Eyebrow(title)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

/** Hoja para elegir una opción de una lista. */
@Composable
fun <T> SelectSheet(
    title: String,
    items: List<T>,
    selectedItem: T?,
    onItemSelected: (T) -> Unit,
    onDismiss: () -> Unit,
    itemLabel: (T) -> String,
    itemDetail: (T) -> String? = { null },
    leading: @Composable ((T) -> Unit)? = null,
) {
    SolSheet(title, onDismiss) {
        items.forEach { item ->
            val selected = item == selectedItem
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected, role = Role.RadioButton) { onItemSelected(item); onDismiss() }
                    .heightIn(min = 60.dp)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                leading?.invoke(item)
                Column(Modifier.weight(1f)) {
                    Text(
                        itemLabel(item),
                        color = if (selected) accentInk else SolanceDesign.text,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    itemDetail(item)?.let {
                        Text(it, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (selected) Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = accentInk)
            }
        }
    }
}
