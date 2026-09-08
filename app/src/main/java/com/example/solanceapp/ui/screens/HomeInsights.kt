package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.solanceapp.utils.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConsumptionSheet(summary: DashboardSummary, onDismiss: () -> Unit, onMovements: () -> Unit) {
    ModalBottomSheet(containerColor = com.example.solanceapp.ui.theme.SolanceDesign.surface, onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Tu consumo", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Compras de este mes", style = MaterialTheme.typography.labelLarge)
            Text(FormatUtils.formatCurrency(summary.monthTotal), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text("Mes anterior: ${FormatUtils.formatCurrency(summary.previousMonthTotal)}")
            Text("Meses calendario en la zona horaria de tu teléfono. Las compras MSI cuentan una sola vez por su importe total; los pagos no son consumo.", style = MaterialTheme.typography.bodySmall)
            Text("Últimos seis meses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            ConsumptionBars(summary.months)
            HorizontalDivider()
            Text("Categorías de este mes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (summary.categories.isEmpty()) Text("Aún no hay compras este mes.") else ConsumptionBars(summary.categories)
            Button(onClick = onMovements, modifier = Modifier.fillMaxWidth()) { Text("Explorar movimientos") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ConsumptionBars(buckets: List<ConsumptionBucket>) {
    val maximum = buckets.maxOfOrNull { it.amount } ?: 0.0
    buckets.forEach { bucket ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(bucket.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(FormatUtils.formatCurrency(bucket.amount), style = MaterialTheme.typography.bodySmall)
            }
            LinearProgressIndicator(progress = { if (maximum > 0) (bucket.amount / maximum).toFloat().coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().height(12.dp))
        }
    }
}
