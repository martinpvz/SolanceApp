package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.BigTitle
import com.example.solanceapp.ui.components.SunFace
import com.example.solanceapp.ui.components.SunMood
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.Color
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.fieldColor
import com.example.solanceapp.ui.theme.solBrand
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.components.BigButton

@Composable
fun BiometricLockScreen(onAuthenticate: () -> Unit, errorMessage: String? = null, actionLabel: String = "Desbloquear") {
    val field = fieldColor
    val pop = solBrand.pop
    StatusBarOver(field)
    val rise = remember { Animatable(1f) }
    LaunchedEffect(Unit) { rise.animateTo(0f, spring(.62f, 120f)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(field).clipToBounds()) {
        val room = maxHeight
        // El sol espera abajo; el botón va encima, siempre al alcance del pulgar.
        SunFace(SunMood.UP, Modifier.align(Alignment.BottomCenter).requiredSize(460.dp).graphicsLayer { translationY = 40.dp.toPx() + rise.value * size.height; rotationZ = -8f + rise.value * 40f })
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Icon(SolIcons.Lock, null, Modifier.padding(bottom = 18.dp).size(44.dp), tint = pop)
                BigTitle("Solance está", "bloqueada", color = pop, size = if (room < 560.dp) 84 else 128)
                Text(errorMessage ?: "Usa tu huella, tu rostro o el PIN del teléfono para ver tus tarjetas.",
                    Modifier.padding(top = 14.dp, end = 40.dp), color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            BigButton(actionLabel, onAuthenticate, Modifier.fillMaxWidth(), icon = SolIcons.Fingerprint, color = SolInk, ink = Color.White)
        }
    }
}
