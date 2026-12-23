package com.example.solanceapp.ui.components

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.rememberDeviceTilt
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.viewmodel.CardWithStats
import kotlin.math.roundToInt

/** Cara de una tarjeta: su degradado o, si es holográfica, su textura. */
@Composable
internal fun Modifier.cardFace(gradientId: String?): Modifier {
    val texture = CardColorPalette.texture(gradientId) ?: return background(cardBrush(gradientId))
    return paint(painterResource(texture), contentScale = ContentScale.Crop)
}

/**
 * Tarjeta de crédito: solo lo que dice una tarjeta de verdad. Los montos van fuera, enormes.
 *
 * [tilt] entre -1 y 1 inclina la tarjeta y mueve su reflejo con el movimiento del teléfono. Es una
 * función para que el cambio de cada cuadro se dibuje sin recomponer la tarjeta.
 */
@Composable
fun CreditCardView(
    cardWithStats: CardWithStats,
    modifier: Modifier = Modifier,
    tilt: () -> Offset = { Offset.Zero },
    /** Señala que la tarjeta se puede voltear. */
    hint: Boolean = false,
) = CompactText { CardFront(cardWithStats, modifier, tilt, hint) }

@Composable
private fun CardFront(cardWithStats: CardWithStats, modifier: Modifier, tilt: () -> Offset, hint: Boolean) {
    val card = cardWithStats.card
    val holo = CardColorPalette.texture(card.customGradientId) != null
    val top = if (holo) SolInk else cardContentColor(card.customGradientId)
    val bottom = if (holo) Color.White else top

    Column(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.62f)
            .graphicsLayer {
                val t = tilt()
                rotationY = -t.x * 9f
                rotationX = t.y * 7f
                cameraDistance = 14f * density
            }
            .clip(CardShape)
            .cardFace(card.customGradientId)
            .cardFinish(tilt, holo)
            .border(2.dp, Color.White.copy(alpha = .5f), CardShape)
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(top, SunShape))
            Spacer(Modifier.weight(1f))
            if (hint) Icon(SolIcons.Flip, null, Modifier.padding(end = 14.dp).size(22.dp), tint = top)
            NetworkMark(card.cardType, top)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(card.bankType.getDisplayName(), color = bottom, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                Text(card.cardNickname, color = bottom, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("•• ${card.lastFourDigits}", color = bottom, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        }
    }
}

private val CardShape = RoundedCornerShape(30.dp)

/** Pétalos grandes en relieve y reflejo que se desplaza con la inclinación. En las holográficas, la sombra que deja leer el nombre. */
private fun Modifier.cardFinish(tilt: () -> Offset, holo: Boolean) = drawWithCache {
    val petals = if (holo) null else petalPath(Offset(size.width * .9f, size.height * .94f), size.width * .40f)
    val inner = if (holo) null else petalPath(Offset(size.width * .9f, size.height * .94f), size.width * .22f)
    val shade = Brush.verticalGradient(.45f to Color.Transparent, 1f to Color(0xE61A0420))
    // El reflejo es siempre el mismo y solo se recorre: no hace falta crearlo en cada cuadro.
    val gloss = Brush.linearGradient(
        0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.20f), 1f to Color.Transparent,
        start = Offset(-size.width * 0.3f, 0f), end = Offset(size.width * 0.3f, size.height),
    )
    var hue = Int.MIN_VALUE
    var hologram: Brush = gloss
    onDrawWithContent {
        if (petals != null && inner != null) {
            drawPath(petals, Color.White.copy(alpha = .13f)); drawPath(inner, Color.White.copy(alpha = .13f))
        }
        val t = tilt()
        val x = size.width * (0.28f + t.x * 0.75f)
        // Destello tornasol: los colores corren con la inclinación, como un holograma, en pasos que no se notan.
        val step = ((t.x * 140f + t.y * 90f) / HUE_STEP).roundToInt()
        if (step != hue) {
            hue = step
            hologram = Brush.linearGradient(
                List(6) { Color.hsv((step * HUE_STEP + it * 62f + 720f) % 360f, .55f, 1f, alpha = if (it == 0 || it == 5) 0f else .13f) },
                start = Offset(-size.width * .42f, size.height), end = Offset(size.width * .42f, 0f),
            )
        }
        translate(left = x) {
            drawRect(gloss, Offset(-x, 0f))
            drawRect(hologram, Offset(-x, 0f), blendMode = BlendMode.Plus)
        }
        if (holo) drawRect(shade)
        drawContent()
    }
}

private const val HUE_STEP = 4f

/** Tarjeta que se voltea al tocarla: detrás están las fechas y el límite. */
@Composable
fun FlippableCreditCard(cardWithStats: CardWithStats, modifier: Modifier = Modifier) {
    var flipped by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    // El sensor solo trabaja mientras se ve el frente; al salir de la lista también se apaga.
    val tilt = rememberDeviceTilt(enabled = !flipped)
    val turn = animateFloatAsState(if (flipped) 180f else 0f, spring(.72f, 180f), label = "cardFlip")
    val front by remember { derivedStateOf { turn.value <= 90f } }
    Box(
        modifier.springTap(onClickLabel = if (flipped) "Ver el frente" else "Ver fechas y límite") { haptics.tick(); flipped = !flipped }
            .graphicsLayer { rotationY = turn.value; cameraDistance = 16f * density },
    ) {
        if (front) CreditCardView(cardWithStats, tilt = { tilt.value }, hint = true)
        else CompactText { CardBack(cardWithStats, Modifier.graphicsLayer { rotationY = 180f }) }
    }
}

@Composable
private fun CardBack(cardWithStats: CardWithStats, modifier: Modifier) {
    val card = cardWithStats.card
    val ink = cardContentColor(card.customGradientId)
    val soft = cardSoftColor(card.customGradientId)
    Column(
        modifier.fillMaxWidth().aspectRatio(1.62f).clip(CardShape).background(cardBrush(card.customGradientId)).border(2.dp, Color.White.copy(alpha = .5f), CardShape).padding(vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.fillMaxWidth().height(38.dp).background(Color.Black.copy(alpha = .55f)))
        Row(Modifier.padding(horizontal = 22.dp)) {
            listOf("Corta" to "Día ${card.cutoffDay}", "Se paga" to "Día ${card.paymentDueDay}").forEach { (label, value) ->
                Column(Modifier.weight(1f)) {
                    Text(label, color = soft, style = MaterialTheme.typography.bodySmall)
                    Text(value, color = ink, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Row(Modifier.padding(horizontal = 22.dp)) {
            listOf("Límite" to money(card.creditLimit), "Disponible" to money(cardWithStats.availableCredit)).forEach { (label, value) ->
                Column(Modifier.weight(1f)) {
                    Text(label, color = soft, style = MaterialTheme.typography.bodySmall)
                    Text(value, Modifier.shrinkToFit(), color = ink, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun NetworkMark(type: CardType, ink: Color) {
    when (type) {
        CardType.MASTERCARD -> Canvas(Modifier.padding(top = 2.dp).size(width = 40.dp, height = 25.dp)) {
            val r = size.height / 2
            drawCircle(ink.copy(alpha = 0.92f), r, Offset(r, r))
            drawCircle(ink.copy(alpha = 0.45f), r, Offset(size.width - r, r))
        }
        CardType.VISA -> Text(
            "VISA", color = ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic,
        )
        CardType.AMERICAN_EXPRESS -> Text("AMEX", color = ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** Miniatura de una tarjeta para listas y selectores. */
@Composable
fun CardThumb(gradientId: String?, modifier: Modifier = Modifier) {
    val ink = cardContentColor(gradientId)
    Canvas(modifier.size(width = 46.dp, height = 30.dp).clip(RoundedCornerShape(9.dp)).cardFace(gradientId)) {
        drawRect(ink.copy(alpha = 0.35f), Offset(0f, size.height * 0.26f), Size(size.width, size.height * 0.16f))
        drawCircle(ink.copy(alpha = 0.7f), size.height * 0.11f, Offset(size.width * 0.8f, size.height * 0.74f))
    }
}
