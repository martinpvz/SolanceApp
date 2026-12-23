package com.example.solanceapp.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.BigAmount
import com.example.solanceapp.ui.components.SunShape
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.fieldColor
import com.example.solanceapp.ui.theme.solBrand
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.lerp
import com.example.solanceapp.ui.theme.actionFill
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.foundation.layout.heightIn
import com.example.solanceapp.ui.components.SolIcons
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CreditCardView
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.rememberDeviceTilt
import com.example.solanceapp.viewmodel.CardWithStats
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private val pages = listOf(
    "Todas tus tarjetas en un solo lugar" to "Saldo, corte y fecha de pago de cada una, sin abrir cinco apps.",
    "Sabes cuánto pagar para no generar intereses" to "Solance separa lo que ya cortó de lo que sigue abierto, meses sin intereses incluidos.",
    "Tu banco avisa, tú confirmas" to "Si lo activas, Solance lee el aviso de compra y te propone el registro. Nada se guarda sin que lo revises.",
    "Tus datos se quedan contigo" to "Todo vive cifrado en este teléfono. Sin cuenta ni nube.",
)

/** Cada página es un cartel de su propio color. */
private class Poster(val field: Color, val title: Color, val ink: Color)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex
    BackHandler(pager.currentPage > 0) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }

    val field = fieldColor
    val pop = solBrand.pop
    val posters = remember(field, pop) {
        listOf(Poster(field, pop, Color.White), Poster(SolLilac, SolInk, SolInk), Poster(Color(0xFFFF9BD8), SolInk, SolInk), Poster(pop, SolInk, SolInk))
    }
    val current = posters[pager.currentPage]
    val ink by animateColorAsState(current.title, tween(SolMotion.MEDIUM), label = "posterInk")
    val fill by animateColorAsState(current.field, tween(SolMotion.MEDIUM), label = "posterFill")
    StatusBarOver(current.field)

    Column(
        Modifier.fillMaxSize().drawBehind {
            // El color cambia con el dedo, no al terminar de deslizar.
            val position = pager.currentPage + pager.currentPageOffsetFraction
            val from = position.toInt().coerceIn(0, posters.lastIndex)
            drawRect(lerp(posters[from].field, posters[(from + 1).coerceAtMost(posters.lastIndex)].field, (position - from).coerceIn(0f, 1f)))
        }.safeDrawingPadding().padding(vertical = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Solance", Modifier.weight(1f), color = ink, style = MaterialTheme.typography.headlineSmall)
            if (!last) TextLink("Saltar", onFinish, color = ink)
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 300.dp).clearAndSetSemantics { }.graphicsLayer {
                        val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        // El dibujo se desplaza más lento que el texto y da profundidad al deslizar.
                        translationX = offset * size.width * 0.35f
                        alpha = 1f - offset.absoluteValue.coerceIn(0f, 1f)
                        val scale = 1f - 0.12f * offset.absoluteValue.coerceIn(0f, 1f)
                        scaleX = scale; scaleY = scale
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    when (page) {
                        0 -> CardStack(active = pager.currentPage == 0)
                        1 -> StatementSample()
                        2 -> DetectionSample()
                        else -> Badge()
                    }
                }
                Text(pages[page].first, color = posters[page].title, style = MaterialTheme.typography.displayMedium.copy(fontSize = 60.sp, lineHeight = 58.sp))
                Text(pages[page].second, Modifier.padding(top = 14.dp), color = posters[page].ink, style = MaterialTheme.typography.titleMedium)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp).clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            pages.indices.forEach { index ->
                val width by animateDpAsState(if (index == pager.currentPage) 28.dp else 8.dp, spring(0.7f, 400f), label = "dot")
                Box(Modifier.width(width).height(8.dp).clip(CircleShape)
                    .background(if (index == pager.currentPage) ink else ink.copy(alpha = .28f)))
            }
        }
        BigButton(if (last) "Empezar" else "Siguiente", {
            if (last) onFinish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
        }, Modifier.fillMaxWidth().padding(horizontal = 24.dp), color = ink, ink = fill)
    }
}

@Composable
private fun CardStack(active: Boolean) {
    val tilt = rememberDeviceTilt(enabled = active)
    fun sample(name: String, bank: BankType, digits: String, gradient: String?, used: Double) = CardWithStats(
        CreditCard(cardNickname = name, cardType = CardType.VISA, bankType = bank, lastFourDigits = digits, creditLimit = 40_000.0,
            cutoffDay = 15, paymentDueDay = 5, customGradientId = gradient),
        used, 40_000 - used, (used / 400).toFloat(),
    )
    Box(contentAlignment = Alignment.Center) {
        CreditCardView(sample("Viajes", BankType.SANTANDER, "5678", com.example.solanceapp.data.model.CardColorPalette.gradients.first().id, 4_300.0),
            Modifier.offset(y = (-44).dp).graphicsLayer { rotationZ = -7f; scaleX = .86f; scaleY = .86f })
        CreditCardView(sample("Diaria", BankType.BBVA, "1234", null, 8_250.0),
            Modifier.offset(y = 28.dp).graphicsLayer { rotationZ = 4f; scaleX = .92f; scaleY = .92f }, tilt = { tilt.value })
    }
}

@Composable
private fun StatementSample() = SolSurface(Modifier.fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Para no generar intereses", color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
        BigAmount("$3,420.50", size = 96.sp, color = SolanceDesign.text)
        MetricLine("Paga antes del", "5 de octubre")
        MetricLine("Mensualidad de tu pantalla", "$1,250.00")
        MetricLine("Compras del mes", "$2,170.50")
    }
}

@Composable
private fun DetectionSample() = SolSurface(Modifier.fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(actionFill), contentAlignment = Alignment.Center) {
                Icon(SolIcons.BellRinging, null, tint = onAction)
            }
            Column {
                Text("¿Registramos esta compra?", color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
                Text("Cafetería Centro · tarjeta 1234", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
            }
        }
        BigAmount("$89", size = 88.sp, color = SolanceDesign.text)
    }
}

@Composable
private fun Badge() = Box(Modifier.size(230.dp).background(SolInk, SunShape), contentAlignment = Alignment.Center) {
    Icon(SolIcons.Lock, null, Modifier.size(84.dp), tint = solBrand.pop)
}
