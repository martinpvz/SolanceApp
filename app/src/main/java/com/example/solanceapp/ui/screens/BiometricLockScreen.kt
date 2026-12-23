package com.example.solanceapp.ui.screens

import androidx.compose.ui.graphics.Color
import com.example.solanceapp.ui.components.SunShape
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.fieldColor
import com.example.solanceapp.ui.theme.solBrand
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.components.BigButton

@Composable
fun BiometricLockScreen(onAuthenticate: () -> Unit, errorMessage: String? = null, actionLabel: String = "Desbloquear") {
    val field = fieldColor
    val pop = solBrand.pop
    StatusBarOver(field)
    Column(
        Modifier.fillMaxSize().background(field).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.padding(bottom = 20.dp).size(184.dp).background(SolSun, SunShape), contentAlignment = Alignment.Center) {
                Icon(SolIcons.Lock, null, Modifier.size(64.dp), tint = SolInk)
            }
            Text("Solance está bloqueada", color = pop, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
            Text(errorMessage ?: "Usa tu huella, tu rostro o el PIN del teléfono para ver tus tarjetas.",
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        BigButton(actionLabel, onAuthenticate, Modifier.fillMaxWidth(), icon = SolIcons.Fingerprint, color = pop, ink = SolInk)
    }
}
