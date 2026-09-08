package com.example.solanceapp.ui.screens

import android.Manifest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.viewmodel.CardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    viewModel: CardViewModel = viewModel(),
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val cards by viewModel.allCards.collectAsState(initial = emptyList())
    var showGlobalSettings by remember { mutableStateOf(false) }
    var selectedCard by remember { mutableStateOf<CreditCard?>(null) }
    
    // Estado para configuración global
    var globalEnabled by remember { mutableStateOf(true) }
    var globalNotifyBeforeCutoff by remember { mutableStateOf(true) }
    var globalDaysBeforeCutoff by remember { mutableIntStateOf(3) }
    var globalNotifyBeforePayment by remember { mutableStateOf(true) }
    var globalDaysBeforePayment by remember { mutableIntStateOf(3) }

    Scaffold(
        containerColor = com.example.solanceapp.ui.theme.SolanceDesign.bg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.example.solanceapp.ui.components.IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    onClick = onNavigateBack,
                )
                Spacer(modifier = Modifier.padding(start = 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    com.example.solanceapp.ui.components.Eyebrow(text = "ALERTAS")
                    Spacer(modifier = Modifier.padding(top = 2.dp))
                    Text(
                        text = "Notificaciones",
                        color = com.example.solanceapp.ui.theme.SolanceDesign.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    )
                }
                com.example.solanceapp.ui.components.IconBtn(
                    icon = Icons.Default.Settings,
                    contentDescription = "Configuración global",
                    onClick = { showGlobalSettings = true },
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Solicitar permisos de notificación
            NotificationPermissionCard()
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Lista de tarjetas
            if (cards.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay tarjetas para configurar",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(cards) { card ->
                        CardNotificationItem(
                            card = card,
                            onClick = { selectedCard = card }
                        )
                    }
                }
            }
        }
    }

    // Dialog para configuración global
    if (showGlobalSettings) {
        GlobalNotificationSettingsDialog(
            enabled = globalEnabled,
            notifyBeforeCutoff = globalNotifyBeforeCutoff,
            daysBeforeCutoff = globalDaysBeforeCutoff,
            notifyBeforePayment = globalNotifyBeforePayment,
            daysBeforePayment = globalDaysBeforePayment,
            onDismiss = { showGlobalSettings = false },
            onApply = { enabled, notifyCutoff, daysCutoff, notifyPayment, daysPayment ->
                globalEnabled = enabled
                globalNotifyBeforeCutoff = notifyCutoff
                globalDaysBeforeCutoff = daysCutoff
                globalNotifyBeforePayment = notifyPayment
                globalDaysBeforePayment = daysPayment
                
                // Aplicar a todas las tarjetas
                cards.forEach { card ->
                    val updatedCard = card.copy(
                        notificationsEnabled = enabled,
                        notifyBeforeCutoff = notifyCutoff,
                        daysBeforeCutoff = daysCutoff,
                        notifyBeforePayment = notifyPayment,
                        daysBeforePayment = daysPayment
                    )
                    viewModel.updateCard(updatedCard)
                }
                showGlobalSettings = false
            }
        )
    }

    // Dialog para configuración por tarjeta
    selectedCard?.let { card ->
        CardNotificationSettingsDialog(
            card = card,
            onDismiss = { selectedCard = null },
            onSave = { updatedCard ->
                viewModel.updateCard(updatedCard)
                selectedCard = null
            }
        )
    }
}

@Composable
fun NotificationPermissionCard() {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == 
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
    }

    if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Permiso requerido",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = "Necesitas habilitar las notificaciones",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Button(
                    onClick = {
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                ) {
                    Text("Permitir")
                }
            }
        }
    }
}

@Composable
fun CardNotificationItem(
    card: CreditCard,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CreditCard,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.cardNickname,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (card.notificationsEnabled) {
                        "Notificaciones activas"
                    } else {
                        "Notificaciones desactivadas"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (card.notificationsEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null
            )
        }
    }
}

@Composable
fun GlobalNotificationSettingsDialog(
    enabled: Boolean,
    notifyBeforeCutoff: Boolean,
    daysBeforeCutoff: Int,
    notifyBeforePayment: Boolean,
    daysBeforePayment: Int,
    onDismiss: () -> Unit,
    onApply: (Boolean, Boolean, Int, Boolean, Int) -> Unit
) {
    var tempEnabled by remember { mutableStateOf(enabled) }
    var tempNotifyBeforeCutoff by remember { mutableStateOf(notifyBeforeCutoff) }
    var tempDaysBeforeCutoff by remember { mutableIntStateOf(daysBeforeCutoff) }
    var tempNotifyBeforePayment by remember { mutableStateOf(notifyBeforePayment) }
    var tempDaysBeforePayment by remember { mutableIntStateOf(daysBeforePayment) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configuración Global") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Esta configuración se aplicará a todas las tarjetas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                NotificationSettingsContent(
                    enabled = tempEnabled,
                    notifyBeforeCutoff = tempNotifyBeforeCutoff,
                    daysBeforeCutoff = tempDaysBeforeCutoff,
                    notifyBeforePayment = tempNotifyBeforePayment,
                    daysBeforePayment = tempDaysBeforePayment,
                    onEnabledChange = { tempEnabled = it },
                    onNotifyBeforeCutoffChange = { tempNotifyBeforeCutoff = it },
                    onDaysBeforeCutoffChange = { tempDaysBeforeCutoff = it },
                    onNotifyBeforePaymentChange = { tempNotifyBeforePayment = it },
                    onDaysBeforePaymentChange = { tempDaysBeforePayment = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(
                        tempEnabled,
                        tempNotifyBeforeCutoff,
                        tempDaysBeforeCutoff,
                        tempNotifyBeforePayment,
                        tempDaysBeforePayment
                    )
                }
            ) {
                Text("Aplicar a todas")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun CardNotificationSettingsDialog(
    card: CreditCard,
    onDismiss: () -> Unit,
    onSave: (CreditCard) -> Unit
) {
    var enabled by remember { mutableStateOf(card.notificationsEnabled) }
    var notifyBeforeCutoff by remember { mutableStateOf(card.notifyBeforeCutoff) }
    var daysBeforeCutoff by remember { mutableIntStateOf(card.daysBeforeCutoff) }
    var notifyBeforePayment by remember { mutableStateOf(card.notifyBeforePayment) }
    var daysBeforePayment by remember { mutableIntStateOf(card.daysBeforePayment) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(card.cardNickname) },
        text = {
            NotificationSettingsContent(
                enabled = enabled,
                notifyBeforeCutoff = notifyBeforeCutoff,
                daysBeforeCutoff = daysBeforeCutoff,
                notifyBeforePayment = notifyBeforePayment,
                daysBeforePayment = daysBeforePayment,
                onEnabledChange = { enabled = it },
                onNotifyBeforeCutoffChange = { notifyBeforeCutoff = it },
                onDaysBeforeCutoffChange = { daysBeforeCutoff = it },
                onNotifyBeforePaymentChange = { notifyBeforePayment = it },
                onDaysBeforePaymentChange = { daysBeforePayment = it }
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        card.copy(
                            notificationsEnabled = enabled,
                            notifyBeforeCutoff = notifyBeforeCutoff,
                            daysBeforeCutoff = daysBeforeCutoff,
                            notifyBeforePayment = notifyBeforePayment,
                            daysBeforePayment = daysBeforePayment
                        )
                    )
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun NotificationSettingsContent(
    enabled: Boolean,
    notifyBeforeCutoff: Boolean,
    daysBeforeCutoff: Int,
    notifyBeforePayment: Boolean,
    daysBeforePayment: Int,
    onEnabledChange: (Boolean) -> Unit,
    onNotifyBeforeCutoffChange: (Boolean) -> Unit,
    onDaysBeforeCutoffChange: (Int) -> Unit,
    onNotifyBeforePaymentChange: (Boolean) -> Unit,
    onDaysBeforePaymentChange: (Int) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Activar/desactivar notificaciones
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Notificaciones activas")
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChange
            )
        }

        if (enabled) {
            HorizontalDivider()

            // Notificación de día de corte
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notificar antes del corte")
                    Switch(
                        checked = notifyBeforeCutoff,
                        onCheckedChange = onNotifyBeforeCutoffChange
                    )
                }

                if (notifyBeforeCutoff) {
                    Spacer(modifier = Modifier.height(8.dp))
                    DaysSelector(
                        label = "Días antes del corte",
                        days = daysBeforeCutoff,
                        onDaysChange = onDaysBeforeCutoffChange
                    )
                }
            }

            HorizontalDivider()

            // Notificación de día de pago
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notificar antes del pago")
                    Switch(
                        checked = notifyBeforePayment,
                        onCheckedChange = onNotifyBeforePaymentChange
                    )
                }

                if (notifyBeforePayment) {
                    Spacer(modifier = Modifier.height(8.dp))
                    DaysSelector(
                        label = "Días antes del pago",
                        days = daysBeforePayment,
                        onDaysChange = onDaysBeforePaymentChange
                    )
                }
            }
        }
    }
}

@Composable
fun DaysSelector(
    label: String,
    days: Int,
    onDaysChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (days > 1) onDaysChange(days - 1) },
                enabled = days > 1
            ) {
                Icon(Icons.Default.Remove, "Restar día")
            }
            Text(
                text = "$days días",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.widthIn(min = 60.dp)
            )
            IconButton(
                onClick = { if (days < 15) onDaysChange(days + 1) },
                enabled = days < 15
            ) {
                Icon(Icons.Default.Add, "Agregar día")
            }
        }
    }
}
