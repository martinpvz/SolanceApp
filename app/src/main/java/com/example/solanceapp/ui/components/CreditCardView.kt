package com.example.solanceapp.ui.components

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import android.graphics.BitmapFactory
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.ColorFilter
import com.example.solanceapp.R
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

/** Nombre de quien usa la app, para escribirlo en sus tarjetas. */
val LocalHolderName = staticCompositionLocalOf { "" }

/** Cara de una tarjeta: metal líquido de su color o, si es holográfica, su propia textura. */
@Composable
internal fun Modifier.cardFace(gradientId: String?, fill: Color = cardColor(gradientId)): Modifier {
    val texture = CardColorPalette.texture(gradientId)
    // La textura cromada, multiplicada por el color, da reflejos del mismo tono.
    return background(fill).paint(painterResource(texture ?: R.drawable.holo_chrome), contentScale = ContentScale.Crop,
        colorFilter = if (texture == null) remember(fill) { metal(fill) } else null)
}

/** Muestras de textura para los círculos de color: se leen una vez y ocupan muy poco. */
private val swatches = ConcurrentHashMap<Int, ImageBitmap>()

/** La misma cara de la tarjeta en un círculo pequeño, sin cargar la textura completa por cada color. */
@Composable
internal fun Modifier.cardSwatch(gradientId: String?): Modifier {
    val fill = cardColor(gradientId)
    val texture = CardColorPalette.texture(gradientId)
    val resources = LocalContext.current.resources
    val id = texture ?: R.drawable.holo_chrome
    val painter = remember(id) {
        BitmapPainter(swatches.getOrPut(id) { BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inSampleSize = 4; inScaled = false }).asImageBitmap() })
    }
    return background(fill).paint(painter, contentScale = ContentScale.Crop, colorFilter = if (texture == null) remember(fill) { metal(fill) } else null)
}

private fun metal(fill: Color) = ColorFilter.tint(lerp(fill, Color.White, .12f), BlendMode.Modulate)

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
    /** El nombre va en la tarjeta solo donde no está ya escrito arriba. */
    showName: Boolean = true,
) = CompactText { CardFront(cardWithStats, modifier, tilt, hint, showName) }

@Composable
private fun CardFront(cardWithStats: CardWithStats, modifier: Modifier, tilt: () -> Offset, hint: Boolean, showName: Boolean) {
    val card = cardWithStats.card
    val fill = cardFill(card)
    val top = if (fill.luminance() > .2f) SolInk else Color.White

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
            .cardFace(card.customGradientId, fill)
            .cardFinish(tilt, top)
            .border(2.dp, Color.White.copy(alpha = .5f), CardShape)
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).background(top, SunShape))
            Spacer(Modifier.weight(1f))
            if (hint) Icon(SolIcons.Flip, null, Modifier.padding(end = 14.dp).size(22.dp), tint = top)
            NetworkMark(card.cardType, top)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                if (showName) Text(card.cardNickname, color = Color.White, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (showName) card.bankType.getDisplayName() else LocalHolderName.current.ifBlank { card.bankType.getDisplayName() }, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("•• ${card.lastFourDigits}", color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
    }
}

private val CardShape = RoundedCornerShape(30.dp)

/**
 * Reflejo que se desplaza con la inclinación, la sombra que deja leer lo escrito abajo y una luz arriba para que
 * las marcas de color [ink] no se pierdan en las zonas oscuras de la textura (o claras, si la tinta es blanca).
 */
private fun Modifier.cardFinish(tilt: () -> Offset, ink: Color) = drawWithCache {
    val light = if (ink == Color.White) Color(0xFF1A0420) else Color.White
    val veil = Brush.verticalGradient(0f to light.copy(alpha = .42f), .3f to light.copy(alpha = .38f), .52f to light.copy(alpha = 0f))
    val shade = Brush.verticalGradient(.45f to Color.Transparent, 1f to Color(0xE61A0420))
    // El reflejo es siempre el mismo y solo se recorre: no hace falta crearlo en cada cuadro.
    val gloss = Brush.linearGradient(
        0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.20f), 1f to Color.Transparent,
        start = Offset(-size.width * 0.3f, 0f), end = Offset(size.width * 0.3f, size.height),
    )
    var hue = Int.MIN_VALUE
    var hologram: Brush = gloss
    onDrawWithContent {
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
        drawRect(veil)
        drawRect(shade)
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
        if (front) CreditCardView(cardWithStats, tilt = { tilt.value }, hint = true, showName = false)
        else CompactText { CardBack(cardWithStats, Modifier.graphicsLayer { rotationY = 180f }) }
    }
}

@Composable
private fun CardBack(cardWithStats: CardWithStats, modifier: Modifier) {
    val card = cardWithStats.card
    val tone = cardTone(card).let { it.copy(fill = it.pale(.4f)) }
    val ink = tone.ink
    val soft = ink
    Column(
        modifier.fillMaxWidth().aspectRatio(1.62f).clip(CardShape).background(tone.fill).border(2.dp, Color.White.copy(alpha = .5f), CardShape).padding(vertical = 20.dp),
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
