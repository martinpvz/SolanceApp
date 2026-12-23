package com.example.solanceapp.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolanceDesign

@Composable
fun BiometricLockScreen(onAuthenticate: () -> Unit, errorMessage: String? = null, actionLabel: String = "Desbloquear") {
    Column(
        Modifier.fillMaxSize().background(SolanceDesign.bg).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.padding(bottom = 12.dp).size(96.dp).clip(CircleShape).background(LocalAccent.current), contentAlignment = Alignment.Center) {
                Icon(SolIcons.Lock, null, Modifier.size(40.dp), tint = SolanceDesign.onAccent)
            }
            Text("Solance está bloqueada", color = SolanceDesign.text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(errorMessage ?: "Usa tu huella, tu rostro o el PIN del teléfono para ver tus tarjetas.",
                color = if (errorMessage != null) SolanceDesign.danger else SolanceDesign.textDim,
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        BigButton(actionLabel, onAuthenticate, Modifier.fillMaxWidth(), icon = SolIcons.Fingerprint)
    }
}
