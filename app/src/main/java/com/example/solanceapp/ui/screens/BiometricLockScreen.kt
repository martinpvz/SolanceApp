package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap

@Composable
fun BiometricLockScreen(
    onAuthenticate: () -> Unit,
    errorMessage: String? = null,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = SolanceDesign.bg,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                Brush.radialGradient(
                    colors = listOf(
                        LocalAccent.current.copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    radius = 800f,
                )
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Logo
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(LocalAccent.current, LocalAccent.current.copy(alpha = 0.7f))
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                    Text(
                        text = "S",
                        color = SolanceDesign.onAccent,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-3).sp,
                    )
                }
                Spacer(Modifier.height(28.dp))
                Eyebrow(text = "SOLANCE")
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Bloqueado",
                    color = SolanceDesign.text,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Usa tu huella o Face ID para desbloquear tus tarjetas.",
                    color = SolanceDesign.textDim,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(40.dp))

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = SolanceDesign.danger,
                        fontFamily = SolMono,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                }

                // Fingerprint button
                val accent = LocalAccent.current
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(RoundedCornerShape(55.dp))
                        .background(accent.copy(alpha = 0.10f))
                        .border(
                            1.5.dp,
                            accent.copy(alpha = 0.4f),
                            RoundedCornerShape(55.dp),
                        )
                        .springTap(onClick = onAuthenticate),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Autenticar",
                        tint = accent,
                        modifier = Modifier.size(56.dp),
                    )
                }
                Spacer(Modifier.height(24.dp))
                Eyebrow(text = "TOCA PARA AUTENTICAR")
            }
        }
    }
}
