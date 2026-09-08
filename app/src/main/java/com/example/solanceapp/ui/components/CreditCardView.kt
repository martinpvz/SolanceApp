package com.example.solanceapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.viewmodel.CardWithStats

/**
 * Vibrant credit-card surface — Apple Card / Cash App inspired.
 * Three-stop gradient + orbital pattern overlay + dark text on accent.
 */
@Composable
fun CreditCardView(
    cardWithStats: CardWithStats,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    SolanceCardSurface(
        cardWithStats = cardWithStats,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun SolanceCardSurface(
    cardWithStats: CardWithStats,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val card = cardWithStats.card
    val gradient = resolveCardGradient(card.customGradientId)
    val accent = gradient.first()
    val usage = (cardWithStats.usagePercentage / 100f).coerceIn(0f, 1f)

    val radius = 24.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.65f)
            .clip(RoundedCornerShape(radius))
            .background(brush = Brush.linearGradient(colors = gradient))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(radius))
            .then(if (onClick != null) Modifier.springTap(onClick = onClick) else Modifier),
    ) {
        // Orbital ring overlay
        OrbitOverlay()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // ── Top row: bank + nickname  /  type badge ────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = card.bankType.getDisplayName().uppercase(),
                        color = SolanceDesign.onAccent.copy(alpha = 0.7f),
                        fontFamily = SolMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = card.cardNickname,
                        color = SolanceDesign.onAccent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                    )
                }
                CardTypeBadge(cardType = card.cardType)
            }

            // ── Bottom: USADO/LÍMITE + progress + last4 ────────────
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    DarkStat(
                        label = if (cardWithStats.creditBalance > 0.0) "SALDO A FAVOR" else "USADO",
                        value = FormatUtils.formatCurrency(
                            if (cardWithStats.creditBalance > 0.0) {
                                cardWithStats.creditBalance
                            } else {
                                cardWithStats.outstandingBalance
                            }
                        ),
                        big = true,
                    )
                    DarkStat(
                        label = "LÍMITE",
                        value = if (card.creditLimit > 0) FormatUtils.formatCurrency(card.creditLimit) else "SIN LÍMITE",
                        big = false,
                        alignEnd = true,
                    )
                }
                Spacer(Modifier.height(12.dp))

                // Thin progress bar in dark-on-accent
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.Black.copy(alpha = 0.18f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(usage)
                            .fillMaxSize()
                            .background(SolanceDesign.onAccent),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "•••• ${card.lastFourDigits}",
                        color = SolanceDesign.onAccent,
                        fontFamily = SolMono,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = if (card.creditLimit > 0) "${cardWithStats.usagePercentage.toInt()}%" else "—",
                        color = SolanceDesign.onAccent.copy(alpha = 0.7f),
                        fontFamily = SolMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun OrbitOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width + size.width * 0.05f
        val cy = -size.height * 0.25f
        val rings = listOf(0.55f to 0.22f, 0.78f to 0.16f, 1.05f to 0.10f)
        rings.forEach { (rFactor, alpha) ->
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = size.width * rFactor,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2f),
                blendMode = BlendMode.Overlay,
            )
        }
    }
}

@Composable
private fun DarkStat(
    label: String,
    value: String,
    big: Boolean,
    alignEnd: Boolean = false,
) {
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = label,
            color = SolanceDesign.onAccent.copy(alpha = 0.7f),
            fontFamily = SolMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = SolanceDesign.onAccent,
            fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
            fontSize = if (big) 22.sp else 14.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.6).sp,
        )
    }
}

@Composable
private fun CardTypeBadge(cardType: CardType) {
    val label = when (cardType) {
        CardType.VISA -> "VISA"
        CardType.MASTERCARD -> "MC"
        CardType.AMERICAN_EXPRESS -> "AMEX"
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.18f))
            .padding(
                horizontal = 10.dp,
                vertical = 6.dp,
            ),
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.95f),
            fontFamily = SolMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
    }
}

/**
 * Resolve the 3-stop linear gradient for a card.
 * - If [customGradientId] points to a known palette gradient, build a vibrant
 *   3-stop gradient ending in near-black.
 * - Otherwise fall back to a deterministic accent based on the gradient id
 *   first character so each card stays visually distinct.
 */
internal fun resolveCardGradient(customGradientId: String?): List<Color> {
    if (customGradientId != null) {
        val g = CardColorPalette.getGradientById(customGradientId)
        if (g != null) {
            return listOf(
                Color(g.primaryColor),
                Color(g.secondaryColor),
                Color(0xFF0A0A0B),
            )
        }
    }
    // Default rotation through Solance accent palette
    val palette = listOf(
        SolanceDesign.gradientLime,
        SolanceDesign.gradientMagenta,
        SolanceDesign.gradientCyan,
        SolanceDesign.gradientAmber,
        SolanceDesign.gradientEmerald,
    )
    val idx = customGradientId?.hashCode()?.let { kotlin.math.abs(it) % palette.size } ?: 0
    return palette[idx]
}
