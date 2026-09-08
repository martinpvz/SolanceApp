package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.Donut
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap

private data class OnboardStep(
    val eyebrow: String,
    val title: String,
    val sub: String,
    val color: Color,
    val visual: String, // "logo" | "detect" | "chart" | "lock"
)

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
) {
    val accent = LocalAccent.current
    val steps = remember(accent) {
        listOf(
            OnboardStep(
                "BIENVENIDO", "Solance",
                "Tus tarjetas, sin desorden.",
                accent, "logo",
            ),
            OnboardStep(
                "01 / FEATURE", "Detección automática",
                "Lee notificaciones de BBVA y AMEX. Cada compra se registra sola.",
                accent, "detect",
            ),
            OnboardStep(
                "02 / FEATURE", "Saldo en tiempo real",
                "Mira tu uso de crédito de un vistazo. Sin esperar al corte.",
                accent, "chart",
            ),
            OnboardStep(
                "03 / READY", "Empieza a usarla.",
                "Solo tú. 100% local. Sin nube, sin servidor.",
                accent, "lock",
            ),
        )
    }

    var stepIdx by remember { mutableIntStateOf(0) }
    val s = steps[stepIdx]

    Scaffold(
        containerColor = SolanceDesign.bg,
        bottomBar = {
            Column(
                modifier = Modifier
                    .background(SolanceDesign.bg)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp, bottom = 24.dp),
            ) {
                BigButton(
                    text = if (stepIdx < steps.size - 1) "Siguiente" else "Entrar a Solance",
                    onClick = {
                        if (stepIdx < steps.size - 1) stepIdx++ else onFinish()
                    },
                    color = s.color,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (stepIdx < steps.size - 1) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .springTap(onClick = onFinish)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Saltar",
                            color = SolanceDesign.textFaint,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            // Progress dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                steps.forEachIndexed { i, _ ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                if (i <= stepIdx) s.color
                                else Color.White.copy(alpha = 0.08f)
                            ),
                    )
                }
            }

            // Visual area — fixed height so the CTA is always visible
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (s.visual) {
                    "logo" -> Box(
                        modifier = Modifier
                            .size(180.dp)
                            .clip(RoundedCornerShape(50.dp))
                            .background(
                                Brush.radialGradient(
                                    listOf(s.color, s.color.copy(alpha = 0.4f), Color.Transparent)
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "S",
                            color = SolanceDesign.onAccent,
                            fontSize = 96.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-6).sp,
                        )
                    }
                    "detect" -> Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(
                            "BBVA · Compra \$450 OXXO",
                            "AMEX · Compra \$1,290 Apple",
                            "BBVA · Compra \$89 Starbucks",
                        ).forEach { text ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SolanceDesign.surface)
                                    .border(1.dp, SolanceDesign.line, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(s.color),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        null,
                                        tint = SolanceDesign.onAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = text,
                                    color = SolanceDesign.textDim,
                                    fontFamily = SolMono,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                    "chart" -> Box(contentAlignment = Alignment.Center) {
                        Donut(
                            progress = 0.67f,
                            color = s.color,
                            strokeWidth = 20.dp,
                            modifier = Modifier.size(200.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "67%",
                                    color = SolanceDesign.text,
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = 48.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-2).sp,
                                )
                                Eyebrow(text = "USO")
                            }
                        }
                    }
                    "lock" -> Box(
                        modifier = Modifier
                            .size(160.dp)
                            .clip(RoundedCornerShape(50.dp))
                            .background(s.color.copy(alpha = 0.12f))
                            .border(1.5.dp, s.color, RoundedCornerShape(50.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Shield,
                            null,
                            tint = s.color,
                            modifier = Modifier.size(80.dp),
                        )
                    }
                }
            }

            // Text block
            Eyebrow(text = s.eyebrow, color = s.color)
            Spacer(Modifier.height(12.dp))
            Text(
                text = s.title,
                color = SolanceDesign.text,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.6).sp,
                lineHeight = 42.sp,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = s.sub,
                color = SolanceDesign.textDim,
                fontSize = 16.sp,
                lineHeight = 22.sp,
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}
