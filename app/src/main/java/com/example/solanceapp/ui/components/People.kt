package com.example.solanceapp.ui.components

import androidx.compose.ui.semantics.semantics
import com.example.solanceapp.data.model.FrequentPeople
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.AdditionalCard
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Share
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.MoneyMath
import java.util.Locale

internal fun initialOf(name: String): String = if (name.isEmpty()) "Tú" else name.take(1).uppercase(Locale.ROOT)

/** Lo tuyo se distingue de lo de los demás en barras y círculos. */
@androidx.compose.runtime.Immutable
internal class PeopleColors(val mine: Color, val onMine: Color, val other: Color, val onOther: Color) {
    companion object {
        /** Los de la pantalla: tinta sobre el color de la tarjeta, o la acción sobre una hoja. */
        @Composable
        fun current() = PeopleColors(toneAction, toneOnAction, LocalTone.current?.fill ?: SolanceDesign.surfaceAlt, toneInk)

        /** Sobre la hoja, con el color de la tarjeta. */
        @Composable
        fun of(tone: CardTone) = PeopleColors(tone.fill, tone.ink, tone.fill.copy(alpha = if (SolanceDesign.isDark) .22f else .34f).compositeOver(SolanceDesign.bg), SolanceDesign.text)
    }
}

/**
 * Distintivo de una compra que no es solo tuya: la inicial si es de una persona, o un pastel con tu
 * rebanada llena si se reparte.
 */
@Composable
internal fun PersonMark(split: String, size: Dp, ink: Color, hole: Color, modifier: Modifier = Modifier) {
    val shares = remember(split) { Split.parse(split).filter { it.weight > 0 } }
    val mine = shares.any { it.isYou }
    if (shares.none { !it.isYou }) return
    if (mine) {
        val total = shares.sumOf { it.weight }.toFloat()
        Canvas(modifier.size(size)) {
            val gap = 1.4.dp.toPx()
            var start = -90f
            shares.forEach { share ->
                val sweep = share.weight / total * 360f
                drawArc(if (share.isYou) ink else ink.copy(alpha = .42f), start, sweep, true)
                drawArc(hole, start, sweep, true, style = Stroke(gap))
                start += sweep
            }
        }
    } else Box(modifier.size(size).background(ink, CircleShape), contentAlignment = Alignment.Center) {
        Text(if (shares.size == 1) initialOf(shares.single().name) else "${shares.size}", color = hole,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = with(LocalDensity.current) { (size * .52f).toSp() }, lineHeight = with(LocalDensity.current) { size.toSp() }))
    }
}

/** El distintivo en la esquina del icono de una compra. */
@Composable
internal fun SharedBadge(split: String, content: @Composable () -> Unit) {
    if (split.isEmpty()) return content()
    Box {
        content()
        Box(Modifier.align(Alignment.BottomEnd).offset(6.dp, 6.dp).background(LocalTone.current?.fill ?: SolanceDesign.bg, CircleShape).padding(3.dp)) {
            PersonMark(split, 20.dp, toneInk, LocalTone.current?.fill ?: SolanceDesign.bg)
        }
    }
}

@Composable
internal fun PersonAvatar(name: String, colors: PeopleColors, modifier: Modifier = Modifier) {
    val mine = name.isEmpty()
    Box(modifier.size(42.dp).background(if (mine) colors.mine else colors.other, CircleShape), contentAlignment = Alignment.Center) {
        val size = with(LocalDensity.current) { 17.dp.toSp() }
        Text(initialOf(name), Modifier.clearAndSetSemantics {}, color = if (mine) colors.onMine else colors.onOther, style = MaterialTheme.typography.titleMedium.copy(fontSize = size))
    }
}

/** Una parte por persona, del ancho que le toca. */
@Composable
internal fun ShareBar(parts: List<Pair<String, Int>>, colors: PeopleColors, modifier: Modifier = Modifier) {
    val spoken = parts.joinToString { (name, percent) -> "${name.ifEmpty { "Tú" }} $percent%" }
    Row(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        parts.forEach { (name, percent) ->
            val mine = name.isEmpty()
            Box(Modifier.weight(percent.coerceAtLeast(5).toFloat()).heightIn(min = 46.dp).clip(RoundedCornerShape(16.dp)).background(if (mine) colors.mine else colors.other), contentAlignment = Alignment.Center) {
                if (percent >= 12) Text("$percent%", color = if (mine) colors.onMine else colors.onOther, style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** De quién es la compra del formulario. */
@Composable
internal fun SplitField(split: String, amount: Double, known: List<String>, locked: Set<String>, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    FormRow("¿De quién es?", if (split.isEmpty()) "Solo tuya" else remember(split) { Split.describe(split) }, modifier, "Repartir la compra",
        leading = { Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (split.isEmpty()) androidx.compose.material3.Icon(SolIcons.User, null, Modifier.size(24.dp), tint = toneInk)
            else PersonMark(split, 24.dp, toneInk, LocalTone.current?.fill ?: SolanceDesign.surfaceAlt)
        } }) { open = true }
    if (open) SplitSheet(split, amount, known, locked, { onChange(it); open = false }, { open = false })
}

/** Da o quita a [index] de cinco en cinco; los demás ceden o reciben según lo que tenían. Nadie baja de su [floor]. */
internal fun stepPercent(percents: List<Int>, index: Int, up: Boolean, floor: List<Int> = percents.map { 0 }): List<Int> {
    if (percents.size < 2) return percents
    val held = floor.sum() - floor[index]
    val now = percents[index]
    val next = (if (up) now / 5 * 5 + 5 else (now + 4) / 5 * 5 - 5).coerceIn(floor[index], 100 - held)
    val others = percents.indices.filter { it != index }
    val rest = others.map { (percents[it] - floor[it]).coerceAtLeast(0) }
    val shared = Split.portions((100 - next - held).toLong(), if (rest.sum() > 0) rest else rest.map { 1 })
    return percents.toMutableList().apply { this[index] = next; others.forEachIndexed { i, other -> this[other] = shared[i].toInt() + floor[other] } }
}

/** Las personas que se ofrecen al repartir y cómo se guardan. Sin nada guardado están las de siempre. */
internal class PeopleBook(val people: FrequentPeople = FrequentPeople(), val onEdit: ((FrequentPeople) -> FrequentPeople) -> Unit = {})

internal val LocalPeopleBook = staticCompositionLocalOf { PeopleBook() }

/** Elige de quién es una compra y en qué proporción. [locked] ya puso dinero: no se puede quitar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SplitSheet(split: String, amount: Double, known: List<String>, locked: Set<String>, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val initial = remember(split) { Split.parse(split).filter { it.weight > 0 }.ifEmpty { listOf(Share("", 1)) } }
    var names by rememberSaveable { mutableStateOf(initial.map { it.name }) }
    var percents by rememberSaveable { mutableStateOf(Split.percents(initial)) }
    var equal by rememberSaveable { mutableStateOf(initial.distinctBy { it.weight }.size == 1) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }

    var editing by rememberSaveable { mutableStateOf(false) }
    val book = LocalPeopleBook.current
    val suggestions = remember(book.people, known) { book.people.suggestions(known) }
    val floor = names.map { name -> if (locked.any { Split.same(it, name) }) 1 else 0 }

    fun people(list: List<String>) {
        names = list.sortedBy { it.isNotEmpty() }
        equal = true
        percents = Split.percents(names.map { Share(it, 1) })
        notice = null
    }
    fun toggle(name: String) {
        when {
            // Lo más común: tú la compraste, pero es toda de alguien más. Tocar «Tú» después la reparte.
            names == listOf("") && name.isNotEmpty() -> people(listOf(name))
            names.none { Split.same(it, name) } -> if (names.size < Split.MAX_PEOPLE) people(names + name) else notice = "Son muchas personas para una compra."
            locked.any { Split.same(it, name) } -> notice = "$name ya puso dinero para esta compra. Para quitar a esa persona, primero elimina su pago."
            // Sin nadie más, vuelve a ser tuya.
            else -> people((names.filterNot { Split.same(it, name) }).ifEmpty { listOf("") })
        }
    }
    /** Falso si no cupo: lo escrito se queda para poder quitar a alguien antes. */
    fun add(): Boolean {
        val name = Split.cleanName(draft)
        if (name.isEmpty()) { notice = "Escribe el nombre de la otra persona."; return false }
        val who = (names + suggestions).firstOrNull { Split.same(it, name) } ?: name
        if (names.none { Split.same(it, who) }) toggle(who)
        if (names.none { Split.same(it, who) }) return false
        // Para no volver a escribirlo.
        if (suggestions.none { Split.same(it, who) }) book.onEdit { it.with(who) }
        draft = ""; adding = false
        return true
    }

    SolSheet("¿De quién es?", onDismiss) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(when {
                editing -> "Toca a quien ya no quieras ver aquí. Sus compras no cambian."
                names == listOf("") -> "Elige quién la va a pagar. En la tarjeta sigue siendo una sola compra."
                names.size == 1 -> "Toda es de ${names.single()}. Si tú pones una parte, toca «Tú»."
                else -> "Es para llevar la cuenta: en la tarjeta sigue siendo una sola compra."
            }, Modifier.weight(1f).padding(end = 8.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
            if (!editing && suggestions.isNotEmpty()) IconBtn(SolIcons.Edit, "Editar la lista", { editing = true; adding = false; notice = null }, filled = false, tint = SolanceDesign.textDim)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (editing) {
                suggestions.forEach { name ->
                    SolChip(name, false, { book.onEdit { it.without(name) } }, Modifier.semantics { contentDescription = "Quitar a $name de la lista" }, SolIcons.Close)
                }
                SolChip("Terminar", true, { editing = false }, icon = SolIcons.Check)
            } else {
                (listOf("") + suggestions + names).distinctBy(Split::key).forEach { name ->
                    SolChip(name.ifEmpty { "Tú" }, names.any { Split.same(it, name) }, { toggle(name) })
                }
                if (!adding) SolChip("Persona", false, { adding = true }, icon = SolIcons.Add)
            }
        }
        if (adding) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SolField(draft, { draft = it.take(24) }, "Nombre", Modifier.weight(1f), placeholder = "Ej. Luis", imeAction = ImeAction.Done, onDone = { add() })
            PillButton("Agregar", { add() })
        }
        notice?.let { Text(it, Modifier.padding(top = 12.dp), color = SolanceDesign.warning, style = MaterialTheme.typography.titleSmall) }
        val colors = PeopleColors.current()
        if (names.size > 1) ShareBar(names.zip(percents).filter { it.second > 0 }, colors, Modifier.padding(top = 18.dp, bottom = 6.dp))
        val amounts = Split.portions(MoneyMath.toMinor(amount), if (equal) names.map { 1 } else percents)
        val roomy = LocalDensity.current.fontScale > 1.25f && names.size > 1
        names.forEachIndexed { index, name ->
            // Con letra grande los botones van abajo: junto al nombre ya no le dejarían lugar.
            val controls: @Composable () -> Unit = {
                if (names.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                    val who = name.ifEmpty { "tu parte" }
                    IconBtn(SolIcons.Remove, "Bajar $who", { percents = stepPercent(percents, index, false, floor); equal = false }, enabled = percents[index] > floor[index])
                    Text("${percents[index]}%", Modifier.padding(horizontal = 4.dp).widthIn(min = 52.dp), color = SolanceDesign.text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, maxLines = 1)
                    IconBtn(SolIcons.Add, "Subir $who", { percents = stepPercent(percents, index, true, floor); equal = false }, enabled = percents[index] < 100 - floor.sum() + floor[index])
                } else Text("100%", color = SolanceDesign.text, style = MaterialTheme.typography.headlineMedium)
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.End) {
                Row(Modifier.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PersonAvatar(name, colors)
                    Column(Modifier.weight(1f)) {
                        Text(name.ifEmpty { "Tu parte" }, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (amount > 0) Text(money(MoneyMath.fromMinor(amounts[index])), Modifier.shrinkToFit(), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                    }
                    if (!roomy) controls()
                }
                if (roomy) controls()
            }
        }
        if (names.size > 1) Row(
            Modifier.fillMaxWidth().toggleable(equal, role = Role.Switch) { if (it) people(names) else equal = false }.heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Partes iguales", Modifier.weight(1f), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
            SolToggle(equal)
        }
        BigButton("Listo", {
            // Un nombre a medio escribir también cuenta; si no sirve, se avisa en lugar de perderlo.
            if (adding && draft.isNotBlank() && !add()) return@BigButton
            val before = Split.parse(split)
            onSave(Split.format(names.mapIndexed { index, name ->
                Share(name, if (equal) 1 else percents[index], before.firstOrNull { it.isYou == name.isEmpty() && Split.same(it.name, name) }?.receipts.orEmpty())
            }))
        }, Modifier.fillMaxWidth().padding(top = 14.dp))
    }
}

/** Las adicionales de una tarjeta: se agregan, se corrigen y se quitan aquí. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdditionalsSheet(card: CreditCard, onSave: (AdditionalCard?, AdditionalCard) -> Unit, onDelete: (AdditionalCard) -> Unit, onDismiss: () -> Unit) {
    val cards = card.additionalCards
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var digits by rememberSaveable { mutableStateOf("") }
    val previous = cards.firstOrNull { it.digits == editing }
    fun clear() { editing = null; name = ""; digits = "" }
    SolSheet("Tarjetas adicionales", onDismiss) {
        Text("Cargan a esta misma cuenta. Lo que se compre con una se anota a nombre de quien la trae.",
            Modifier.padding(bottom = 14.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
        val colors = PeopleColors.of(cardTone(card))
        cards.forEach { item ->
            FlatRow(item.name, "•• ${item.digits}", onClick = { editing = item.digits; name = item.name; digits = item.digits }, onClickLabel = "Editar",
                leading = { PersonAvatar(item.name, colors) }) {
                IconBtn(SolIcons.Delete, "Quitar la de ${item.name}", { onDelete(item); clear() }, filled = false, tint = SolanceDesign.textDim)
            }
        }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val book = LocalPeopleBook.current
            val used = cards.map { it.name }
            FlowRow(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                remember(book.people, used) { book.people.suggestions(used) }.forEach { person -> SolChip(person, Split.same(person, name.trim()), { name = person }) }
            }
            SolField(name, { name = it.take(24) }, "¿Quién la trae?", placeholder = "Ej. Luis", icon = SolIcons.User)
            SolField(digits, { value -> digits = value.filter(Char::isDigit).take(4) }, "Últimos 4 dígitos", placeholder = "0000", icon = SolIcons.Card, keyboardType = KeyboardType.Number, imeAction = ImeAction.Done)
        }
        val cleaned = Split.cleanName(name)
        val taken = digits == card.lastFourDigits || cards.any { it.digits == digits && it != previous }
        if (digits.length == 4 && taken) Text("Esa terminación ya está en esta tarjeta.", Modifier.padding(top = 10.dp), color = SolanceDesign.warning, style = MaterialTheme.typography.titleSmall)
        BigButton(if (previous != null) "Guardar cambios" else "Agregar adicional", { onSave(previous, AdditionalCard(cleaned, digits)); clear() },
            Modifier.fillMaxWidth().padding(top = 16.dp), enabled = cleaned.isNotEmpty() && digits.length == 4 && !taken)
    }
}
