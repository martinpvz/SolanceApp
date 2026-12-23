package com.example.solanceapp.ui.components

import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.actionFill
import com.example.solanceapp.ui.theme.onAction
import com.example.solanceapp.ui.theme.solBrand
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.TransactionCategories
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.springTap
import kotlinx.coroutines.delay

/*
 * Jerarquía de botones de toda la app:
 *  - BigButton: la acción principal de una pantalla. Solo una.
 *  - PillButton: la acción de una fila (Pagar, Guardar, Agregar).
 *  - TextLink: ir a ver más de lo que ya se muestra.
 *  - IconBtn: herramientas de la barra superior.
 * Tocar una fila siempre abre su detalle; nunca ejecuta la acción.
 */

/** Acción de una fila. Se ve de 36 dp, pero se toca en 48. */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, tonal: Boolean = false) {
    val haptics = LocalHapticFeedback.current
    Box(modifier.heightIn(min = 48.dp).springTap { haptics.tick(); onClick() }, contentAlignment = Alignment.Center) {
        Row(
            Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (tonal) SolanceDesign.surfaceAlt else actionFill)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val fg = if (tonal) SolanceDesign.text else onAction
            if (icon != null) Icon(icon, null, Modifier.size(15.dp), tint = fg)
            Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Dos o tres vistas de lo mismo. El fondo se desliza hasta la elegida. */
@Composable
fun <T> SegmentedControl(options: List<T>, selected: T, onSelect: (T) -> Unit, label: (T) -> String, modifier: Modifier = Modifier, tone: CardTone? = null) {
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(tone?.panel ?: SolanceDesign.surfaceAlt).padding(4.dp),
    ) {
        val width = maxWidth / options.size
        val x by animateDpAsState(width * options.indexOf(selected).coerceAtLeast(0), spring(.8f, 480f), label = "segment")
        Box(Modifier.offset { IntOffset(x.roundToPx(), 0) }.width(width).fillMaxHeight().clip(CircleShape).background(tone?.ink ?: actionFill))
        Row(Modifier.fillMaxSize()) {
            options.forEach { option ->
                val active = option == selected
                val color by animateColorAsState(if (active) tone?.fill ?: onAction else tone?.ink ?: SolanceDesign.textDim, tween(SolMotion.MEDIUM), label = "segmentText")
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(active, role = Role.Tab) {
                        if (!active) { haptics.tick(); onSelect(option) }
                    },
                    contentAlignment = Alignment.Center,
                ) { CompactText { Text(label(option), Modifier.shrinkToFit(), color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1) } }
            }
        }
    }
}

/** Anterior y siguiente alrededor de un mes. */
@Composable
fun MonthSwitcher(label: String, onPrevious: (() -> Unit)?, onNext: (() -> Unit)?, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    // El mes entra por el lado hacia el que se avanza.
    var side by remember { mutableIntStateOf(1) }
    Row(modifier.clip(CircleShape).background(SolanceDesign.surfaceAlt), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(SolIcons.Previous, "Mes anterior", { onPrevious?.let { haptics.tick(); side = -1; it() } }, filled = false, enabled = onPrevious != null)
        AnimatedContent(
            label, Modifier.widthIn(min = 92.dp),
            transitionSpec = { (slideInHorizontally { side * it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -side * it / 3 } + fadeOut()) },
            contentAlignment = Alignment.Center, label = "month",
        ) { Text(it, color = SolanceDesign.text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1) }
        IconBtn(SolIcons.Next, "Mes siguiente", { onNext?.let { haptics.tick(); side = 1; it() } }, filled = false, enabled = onNext != null)
    }
}

/** Tarjetas para elegir en un formulario; igual en compras, pagos y suscripciones. */
@Composable
fun CardChips(cards: List<CreditCard>, selectedId: Long?, onSelect: (CreditCard) -> Unit, modifier: Modifier = Modifier) {
    val state = rememberLazyListState()
    val selectedIndex = cards.indexOfFirst { it.id == selectedId }
    // Una tarjeta elegida sola (por un aviso del banco) debe quedar a la vista.
    LaunchedEffect(selectedIndex) { if (selectedIndex > 0) state.animateScrollToItem(selectedIndex) }
    LazyRow(modifier, state, PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(cards, key = { it.id }) { card ->
            SolChip("${card.bankType.getDisplayName()} · ${card.lastFourDigits}", selectedId == card.id, { onSelect(card) },
                dot = cardDot(card))
        }
    }
}

/** Fila de formulario que abre algo: mismo tamaño y forma que un campo de texto. */
@Composable
fun FormRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    enabled: Boolean = true,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val tone = LocalTone.current
    Row(
        modifier.fillMaxWidth().springTap(enabled = enabled, onClickLabel = onClickLabel, onClick = onClick)
            .heightIn(min = 64.dp).clip(RoundedCornerShape(18.dp)).background(tone?.panel ?: SolanceDesign.surface).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(label, color = tone?.ink ?: SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
            Text(value, color = tone?.ink ?: if (enabled) SolanceDesign.text else SolanceDesign.textDim, style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        if (enabled) Icon(SolIcons.Next, null, Modifier.size(16.dp), tint = tone?.ink ?: SolanceDesign.textFaint)
    }
}

/** Interruptor de formulario con icono y explicación. */
@Composable
fun FormSwitch(label: String, on: Boolean, onChange: (Boolean) -> Unit, icon: ImageVector, modifier: Modifier = Modifier, detail: String? = null,
    enabled: Boolean = true, highlightDetail: Boolean = false) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SolanceDesign.surface)
            .toggleable(on, enabled, Role.Switch, onChange).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = SolanceDesign.textDim)
        Column(Modifier.weight(1f)) {
            Text(label, color = SolanceDesign.text, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, color = if (highlightDetail) accentInk else SolanceDesign.textDim,
                style = if (highlightDetail) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall)
        }
        SolToggle(on)
    }
}

/** Categoría de un formulario: muestra la elegida y abre la cuadrícula. */
@Composable
fun CategoryField(category: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    AnimatedContent(category, modifier, transitionSpec = { fadeIn(tween(SolMotion.MEDIUM)) togetherWith fadeOut(tween(SolMotion.SHORT)) }, label = "category") {
        FormRow("Categoría", it, onClickLabel = "Cambiar categoría", leading = { CategoryBadge(it, size = 36.dp) }) { open = true }
    }
    if (open) CategorySheet("Categoría", category, { onChange(it); open = false }, { open = false })
}

@Composable
fun CategorySheet(
    title: String,
    selected: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    categories: List<String> = TransactionCategories.categories,
) {
    val haptics = LocalHapticFeedback.current
    SolSheet(title, onDismiss) {
        BoxWithConstraints {
            // "Entretenimiento" debe caber en un renglón también en pantallas angostas o con letra grande.
            val columns = if (maxWidth / LocalDensity.current.fontScale < 330.dp) 3 else 4
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                categories.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        row.forEach { category ->
                            CategoryTile(category, category == selected, Modifier.weight(1f)) { haptics.tick(); onSelect(category) }
                        }
                        repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(category: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(if (active) categoryAccent(category).copy(alpha = .16f) else Color.Transparent)
            .selectable(active, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 104.dp).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        CategoryBadge(category, size = 50.dp, solid = active)
        Text(category, color = if (active) SolanceDesign.text else SolanceDesign.textDim,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp), textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** Grupo de filas con el mismo fondo; separa cada una con una línea fina. */
@Composable
fun <T> RowGroup(items: List<T>, modifier: Modifier = Modifier, dividerStart: Int = 58, row: @Composable ColumnScope.(T) -> Unit) {
    SolSurface(modifier.fillMaxWidth(), padded = false) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            items.forEachIndexed { index, item ->
                if (index > 0) SolDivider(Modifier.padding(start = dividerStart.dp))
                row(item)
            }
        }
    }
}

/** Confirma lo que se acaba de hacer y permite deshacerlo durante unos segundos. */
@Composable
fun UndoBar(message: String?, onUndo: () -> Unit, onTimeout: () -> Unit, modifier: Modifier = Modifier, id: Any? = message) {
    val timeout by rememberUpdatedState(onTimeout)
    // Dos avisos seguidos pueden decir lo mismo: con [id], cada uno tiene su tiempo completo.
    LaunchedEffect(id) { if (message != null) { delay(UNDO_MILLIS); timeout() } }
    // Conserva el texto mientras la barra sale.
    val last = remember { arrayOf("") }
    if (message != null) last[0] = message
    AnimatedVisibility(message != null, modifier, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        Row(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().shadow(14.dp, CircleShape).clip(CircleShape)
                .background(if (SolanceDesign.isDark) SolanceDesign.surfaceAlt else SolInk).padding(start = 20.dp, end = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(last[0], Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextLink("Deshacer", onUndo, Modifier.padding(end = 12.dp), color = solBrand.pop)
        }
    }
}

private const val UNDO_MILLIS = 6_000L

/** Base de los formularios con teclado propio: el botón principal siempre queda a la vista. */
@Composable
fun FormFooter(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(SlabShape).background(SolanceDesign.surface)
        .imePadding().navigationBarsPadding().padding(horizontal = 18.dp).padding(top = 18.dp, bottom = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
)
