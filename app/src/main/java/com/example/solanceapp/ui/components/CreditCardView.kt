package com.example.solanceapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.viewmodel.CardWithStats

/**
 * Tarjeta de crédito.
 *
 * [tilt] entre -1 y 1 inclina la tarjeta y mueve su reflejo: en Inicio lo da el deslizamiento
 * del carrusel y en el detalle, el movimiento del teléfono. Es una función para que el cambio
 * de cada cuadro se dibuje sin recomponer la tarjeta.
 */
@Composable
fun CreditCardView(
    cardWithStats: CardWithStats,
    modifier: Modifier = Modifier,
    tilt: () -> Offset = { Offset.Zero },
    onClick: (() -> Unit)? = null,
) {
    val card = cardWithStats.card
    val ink = cardContentColor(card.customGradientId)
    val soft = ink.copy(alpha = 0.78f)
    val hasCredit = cardWithStats.creditBalance > 0.0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .then(if (onClick != null) Modifier.springTap(onClickLabel = "Ver tarjeta", onClick = onClick) else Modifier)
            .graphicsLayer {
                val t = tilt()
                rotationY = -t.x * 9f
                rotationX = t.y * 7f
                cameraDistance = 14f * density
            }
            .clip(RoundedCornerShape(24.dp))
            .background(cardBrush(card.customGradientId))
            .cardFinish(tilt)
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    card.cardNickname, color = ink, style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(card.bankType.getDisplayName(), color = soft, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            NetworkMark(card.cardType, ink)
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                Text(if (hasCredit) "Saldo a favor" else "Saldo", color = soft, style = MaterialTheme.typography.bodySmall)
                Text(
                    money(if (hasCredit) cardWithStats.creditBalance else cardWithStats.outstandingBalance),
                    color = ink, style = MaterialTheme.typography.headlineLarge, maxLines = 1,
                )
            }
            if (card.creditLimit > 0) ProgressBar(
                progress = cardWithStats.usagePercentage / 100f,
                color = ink, track = ink.copy(alpha = 0.24f), height = 5.dp,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("•••• ${card.lastFourDigits}", color = ink, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (card.creditLimit > 0) "${formatPercent(cardWithStats.usagePercentage.toDouble())} de ${money(card.creditLimit)}"
                    else "Sin límite registrado",
                    color = soft, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** Relieve de anillos y reflejo que se desplaza con la inclinación. */
private fun Modifier.cardFinish(tilt: () -> Offset) = drawWithContent {
    val center = Offset(size.width * 0.96f, size.height * 1.02f)
    repeat(4) { ring ->
        drawCircle(
            color = Color.White.copy(alpha = 0.10f - ring * 0.018f),
            radius = size.width * (0.24f + ring * 0.14f),
            center = center,
            style = Stroke(width = 18.dp.toPx()),
        )
    }
    val x = size.width * (0.28f + tilt().x * 0.75f)
    drawRect(
        Brush.linearGradient(
            0f to Color.Transparent,
            0.5f to Color.White.copy(alpha = 0.20f),
            1f to Color.Transparent,
            start = Offset(x - size.width * 0.3f, 0f),
            end = Offset(x + size.width * 0.3f, size.height),
        )
    )
    drawContent()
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
    Canvas(modifier.size(width = 46.dp, height = 30.dp).clip(RoundedCornerShape(8.dp)).background(cardBrush(gradientId))) {
        drawRect(ink.copy(alpha = 0.35f), Offset(0f, size.height * 0.26f), Size(size.width, size.height * 0.16f))
        drawCircle(ink.copy(alpha = 0.7f), size.height * 0.11f, Offset(size.width * 0.8f, size.height * 0.74f))
    }
}
