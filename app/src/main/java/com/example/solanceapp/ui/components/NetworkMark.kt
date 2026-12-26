package com.example.solanceapp.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard

/** Logotipo de Visa, de Simple Icons (CC0). Solo identifica la red de una tarjeta; la marca es de su dueño. */
internal val visa: ImageVector by lazy {
    ImageVector.Builder("Network.visa", 24.dp, 8.dp, 24f, 8f).addGroup(translationY = -8f)
        .addPath(addPathNodes("M9.112 8.262L5.97 15.758H3.92L2.374 9.775c-.094-.368-.175-.503-.461-.658C1.447 8.864.677 8.627 0 8.479l.046-.217h3.3a.904 .904 0 0 1 .894 .764l.817 4.338 2.018-5.102zm8.033 5.049c.008-1.979-2.736-2.088-2.717-2.972.006-.269.262-.555.822-.628a3.66 3.66 0 0 1 1.913 .336l.34-1.59a5.207 5.207 0 0 0 -1.814 -.333c-1.917 0-3.266 1.02-3.278 2.479-.012 1.079.963 1.68 1.698 2.04.756.367 1.01.603 1.006.931-.005.504-.602.725-1.16.734-.975.015-1.54-.263-1.992-.473l-.351 1.642c.453.208 1.289.39 2.156.398 2.037 0 3.37-1.006 3.377-2.564m5.061 2.447H24l-1.565-7.496h-1.656a.883 .883 0 0 0 -.826 .55l-2.909 6.946h2.036l.405-1.12h2.488zm-2.163-2.656l1.02-2.815.588 2.815zm-8.16-4.84l-1.603 7.496H8.34l1.605-7.496z"), fill = SolidColor(Color.Black)).clearGroup().build()
}

/** Red de la tarjeta, en un solo color y de la altura [size]: acompaña al nombre sin competir con él. Crece con la letra. */
@Composable
internal fun NetworkMark(type: CardType, size: TextUnit, color: Color, modifier: Modifier = Modifier) {
    val height = with(LocalDensity.current) { size.toDp() }
    val name = type.getDisplayName()
    when (type) {
        CardType.VISA -> Icon(visa, name, modifier.size(height * 2.58f, height * .86f), tint = color)
        CardType.MASTERCARD -> Spacer(modifier.size(height * 1.58f, height).semantics { contentDescription = name }.drawWithCache {
            val r = this.size.height / 2
            val left = Path().apply { addOval(Rect(Offset(r, r), r)) }
            val right = Path().apply { addOval(Rect(Offset(this@drawWithCache.size.width - r, r), r)) }
            val sides = Path.combine(PathOperation.Xor, left, right)
            val middle = Path.combine(PathOperation.Intersect, left, right)
            onDrawBehind { drawPath(sides, color, alpha = .62f); drawPath(middle, color) }
        })
        CardType.AMERICAN_EXPRESS -> Text("AMEX", modifier.clearAndSetSemantics { contentDescription = name }, color = color, maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = size, lineHeight = size, fontWeight = FontWeight.Black, letterSpacing = (-.02).em))
    }
}

/** Nombre de la tarjeta con su red al lado, para las placas de Inicio. Un nombre largo se encoge un poco antes de cortarse. */
@Composable
internal fun CardHeading(card: CreditCard, color: Color, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val name = remember(card.cardNickname, style, density) { measurer.measure(card.cardNickname, style, maxLines = 1, softWrap = false).size.width }
        // La red más ancha mide unas tres veces su alto.
        val side = with(density) { MARK.toPx() * 3 + 12.dp.toPx() }
        val withMark = (constraints.maxWidth - side) / name.coerceAtLeast(1)
        val shown = withMark >= SMALLEST
        val fit = (if (shown) withMark else constraints.maxWidth / name.coerceAtLeast(1).toFloat()).times(.99f).coerceIn(SMALLEST, 1f)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(card.cardNickname, Modifier.weight(1f, fill = false), color = color, style = style.copy(fontSize = style.fontSize * fit), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (shown) NetworkMark(card.cardType, MARK, color)
        }
    }
}

private val MARK = 15.sp
private const val SMALLEST = .7f
