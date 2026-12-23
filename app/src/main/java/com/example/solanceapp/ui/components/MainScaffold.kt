package com.example.solanceapp.ui.components

import com.example.solanceapp.ui.theme.SolLime
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolPink
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.requiredSize
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolSun
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap

enum class MainTab(val label: String, val icon: ImageVector, val activeIcon: ImageVector) {
    HOME("Inicio", SolIcons.Home, SolIcons.HomeFill),
    MOVEMENTS("Movimientos", SolIcons.Movements, SolIcons.MovementsFill),
    ANALYSIS("Análisis", SolIcons.Analysis, SolIcons.AnalysisFill),
    SETTINGS("Ajustes", SolIcons.Settings, SolIcons.SettingsFill),
}

/** Lo que se puede dar de alta desde el botón central. */
enum class AddAction(val label: String, val detail: String, val icon: ImageVector) {
    PURCHASE("Compra", "Algo que pagaste con tarjeta", SolIcons.Purchase),
    PAYMENT("Pago", "Un abono a tu tarjeta", SolIcons.Payment),
    REFUND("Devolución o cashback", "Dinero que regresó", SolIcons.Undo),
    SUBSCRIPTION("Suscripción", "Un cargo que se repite", SolIcons.Subscription),
    CARD("Tarjeta", "Otra tarjeta de crédito", SolIcons.Card),
}

/** Contenedor de las pantallas principales: la barra permanece quieta mientras cambia el contenido. */
@Composable
fun MainScaffold(
    currentTab: MainTab?,
    onTabChange: (MainTab) -> Unit,
    onAdd: (AddAction) -> Unit = {},
    content: @Composable () -> Unit,
) {
    // Conserva la última pestaña mientras la barra se oculta, para que el indicador no salte.
    val lastTab = remember { arrayOf(currentTab ?: MainTab.HOME) }
    if (currentTab != null) lastTab[0] = currentTab
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val showMenu = menuOpen && currentTab != null
    BackHandler(showMenu) { menuOpen = false }

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        content()
        AnimatedVisibility(showMenu, enter = fadeIn(tween(SolMotion.MEDIUM)), exit = fadeOut(tween(SolMotion.MEDIUM))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (SolanceDesign.isDark) .66f else .42f))
                .pointerInput(Unit) { detectTapGestures { menuOpen = false } })
        }
        AnimatedVisibility(
            visible = showMenu,
            modifier = Modifier.align(Alignment.BottomCenter).statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 104.dp),
            enter = scaleIn(spring(.78f, 420f), .7f, TransformOrigin(.5f, 1f)) + fadeIn(tween(SolMotion.SHORT)),
            exit = scaleOut(tween(SolMotion.MEDIUM), .8f, TransformOrigin(.5f, 1f)) + fadeOut(tween(SolMotion.SHORT)),
        ) { AddMenu { menuOpen = false; onAdd(it) } }
        AnimatedVisibility(
            visible = currentTab != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(SolMotion.LONG, easing = SolMotion.Emphasized)) { it } + fadeIn(),
            exit = slideOutVertically(tween(SolMotion.MEDIUM)) { it } + fadeOut(),
        ) {
            FloatingTabBar(
                lastTab[0], { menuOpen = false; onTabChange(it) }, menuOpen, { menuOpen = !menuOpen },
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

/** Cada alta tiene su color, para encontrarla sin leer. */
private val AddAction.color: Color
    get() = when (this) {
        AddAction.PURCHASE -> SolLime
        AddAction.PAYMENT -> SolPink
        AddAction.REFUND -> SolSun
        AddAction.SUBSCRIPTION -> SolLilac
        AddAction.CARD -> SolOrange
    }

/** Mosaico de altas: la compra es la más grande porque es la de todos los días. */
@Composable
private fun AddMenu(onAdd: (AddAction) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val add = { action: AddAction -> haptics.tick(); onAdd(action) }
    Column(Modifier.widthIn(max = 400.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AddTile(AddAction.PURCHASE, 156, true, Modifier.fillMaxWidth(), add)
        AddAction.entries.drop(1).chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { AddTile(it, 132, false, Modifier.weight(1f).fillMaxHeight(), add) } }
        }
    }
}

@Composable
private fun AddTile(action: AddAction, height: Int, big: Boolean, modifier: Modifier, onAdd: (AddAction) -> Unit) {
    val tone = litTone(action.color)
    Column(
        modifier.springTap { onAdd(action) }.clip(RoundedCornerShape(36.dp)).background(tone.fill).heightIn(min = height.dp).padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(action.icon, null, Modifier.size(if (big) 44.dp else 32.dp), tint = tone.ink)
        Column(Modifier.padding(top = 12.dp)) {
            Text(action.label, color = tone.ink, style = if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall)
            Text(action.detail, color = tone.ink, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Píldora oscura en ambos modos: flota igual sobre cualquier color de tarjeta. */
@Composable
private fun FloatingTabBar(
    active: MainTab, onChange: (MainTab) -> Unit, menuOpen: Boolean, onToggleMenu: () -> Unit, modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier.widthIn(max = 356.dp).fillMaxWidth().shadow(14.dp, CircleShape).background(if (SolanceDesign.isDark) Color.Black else SolInk, CircleShape)
            .border(1.dp, Color.White.copy(alpha = if (SolanceDesign.isDark) .14f else 0f), CircleShape).padding(8.dp).height(52.dp),
    ) {
        val center = 76.dp
        val tabWidth = (maxWidth - center) / MainTab.entries.size
        // El botón central ocupa un hueco entre la segunda y la tercera pestaña.
        val x by animateDpAsState(tabWidth * active.ordinal + if (active.ordinal >= 2) center else 0.dp, spring(.68f, 380f), label = "tabIndicator")
        Box(Modifier.offset { IntOffset(x.roundToPx(), 0) }.width(tabWidth).fillMaxHeight(), contentAlignment = Alignment.Center) { Box(Modifier.size(52.dp).background(Color.White, CircleShape)) }
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            MainTab.entries.forEach { tab ->
                if (tab.ordinal == 2) AddButton(menuOpen, { haptics.tick(); onToggleMenu() }, Modifier.width(center))
                val selected = tab == active
                val tint by animateColorAsState(if (selected) SolInk else Color.White, tween(SolMotion.MEDIUM), label = "tabTint")
                val scale by animateFloatAsState(if (selected) 1.1f else 1f, spring(.4f, 500f), label = "tabScale")
                Box(
                    Modifier.width(tabWidth).fillMaxHeight().clip(CircleShape)
                        .selectable(selected, role = Role.Tab) { haptics.tick(); onChange(tab) },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (selected) tab.activeIcon else tab.icon, tab.label, Modifier.size(27.dp).graphicsLayer { scaleX = scale; scaleY = scale }, tint = tint) }
            }
        }
    }
}

/** El sol de Solance. Es más grande que la barra a propósito: es lo que más se usa. */
@Composable
private fun AddButton(open: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val turn by animateFloatAsState(if (open) 135f else 0f, spring(.5f, 300f), label = "plusTurn")
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier.requiredSize(72.dp).springTap(onClick = onClick).graphicsLayer { rotationZ = turn }.background(SolSun, SunShape),
            contentAlignment = Alignment.Center,
        ) { Icon(SolIcons.Add, if (open) "Cerrar menú" else "Agregar", Modifier.size(28.dp), tint = SolInk) }
    }
}
