package com.example.solanceapp.ui.components

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.sp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.shrinkToFit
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
    REFUND("Devolución o cashback", "Dinero que regresó a tu tarjeta", SolIcons.Undo),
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
        // El contenido se desvanece bajo la barra en vez de asomarse por los lados.
        AnimatedVisibility(currentTab != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxWidth().height(SolanceDesign.tabBarSpace + 28.dp + navigationBarInset())
                .background(Brush.verticalGradient(0f to SolanceDesign.bg.copy(alpha = 0f), .7f to SolanceDesign.bg.copy(alpha = .92f), 1f to SolanceDesign.bg)))
        }
        AnimatedVisibility(showMenu, enter = fadeIn(tween(SolMotion.MEDIUM)), exit = fadeOut(tween(SolMotion.MEDIUM))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (SolanceDesign.isDark) .66f else .42f))
                .pointerInput(Unit) { detectTapGestures { menuOpen = false } })
        }
        AnimatedVisibility(
            visible = showMenu,
            modifier = Modifier.align(Alignment.BottomCenter).statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 92.dp),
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

@Composable
private fun AddMenu(onAdd: (AddAction) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Column(
        Modifier.widthIn(max = 360.dp).fillMaxWidth().shadow(24.dp, RoundedCornerShape(30.dp)).clip(RoundedCornerShape(30.dp))
            .background(SolanceDesign.surface).border(1.dp, SolanceDesign.line, RoundedCornerShape(30.dp)).verticalScroll(rememberScrollState()).padding(8.dp),
    ) {
        AddAction.entries.forEachIndexed { index, action ->
            Row(
                Modifier.fillMaxWidth().springTap { haptics.tick(); onAdd(action) }.heightIn(min = 68.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconBadge(action.icon, if (index == 0) LocalAccent.current else SolanceDesign.ink(LocalAccent.current), solid = index == 0)
                Column {
                    Text(action.label, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
                    Text(action.detail, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun FloatingTabBar(
    active: MainTab, onChange: (MainTab) -> Unit, menuOpen: Boolean, onToggleMenu: () -> Unit, modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier.widthIn(max = 480.dp).fillMaxWidth().shadow(18.dp, CircleShape).clip(CircleShape)
            .background(if (SolanceDesign.isDark) SolanceDesign.surfaceAlt else SolanceDesign.surface)
            .border(1.dp, SolanceDesign.line, CircleShape).padding(6.dp).height(56.dp),
    ) {
        val center = 60.dp
        val tabWidth = (maxWidth - center) / MainTab.entries.size
        // El botón central ocupa un hueco entre la segunda y la tercera pestaña.
        val x by animateDpAsState(tabWidth * active.ordinal + if (active.ordinal >= 2) center else 0.dp, spring(.78f, 420f), label = "tabIndicator")
        Box(Modifier.offset { IntOffset(x.roundToPx(), 0) }.width(tabWidth).fillMaxHeight().clip(RoundedCornerShape(26.dp))
            .background(SolanceDesign.ink(LocalAccent.current).copy(alpha = .16f)))
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            MainTab.entries.forEach { tab ->
                if (tab.ordinal == 2) AddButton(menuOpen, { haptics.tick(); onToggleMenu() }, Modifier.width(center))
                val selected = tab == active
                val tint by animateColorAsState(
                    if (selected) SolanceDesign.ink(LocalAccent.current) else SolanceDesign.textDim, tween(SolMotion.MEDIUM), label = "tabTint",
                )
                val scale by animateFloatAsState(if (selected) 1.08f else 1f, spring(.45f, 500f), label = "tabScale")
                Column(
                    Modifier.width(tabWidth).fillMaxHeight().clip(RoundedCornerShape(26.dp))
                        .selectable(selected, role = Role.Tab) { haptics.tick(); onChange(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Icon(if (selected) tab.activeIcon else tab.icon, null, Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale }, tint = tint)
                    CompactText { Text(tab.label, Modifier.padding(horizontal = 2.dp).shrinkToFit(), color = tint, style = MaterialTheme.typography.labelSmall.copy(fontSize = if (tabWidth < 68.dp) 10.sp else 11.sp, letterSpacing = 0.sp), maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}

@Composable
private fun AddButton(open: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val turn by animateFloatAsState(if (open) 135f else 0f, spring(.6f, 380f), label = "plusTurn")
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.springTap(onClick = onClick).size(52.dp).clip(CircleShape).background(LocalAccent.current), contentAlignment = Alignment.Center) {
            Icon(SolIcons.Add, if (open) "Cerrar menú" else "Agregar", Modifier.size(24.dp).graphicsLayer { rotationZ = turn }, tint = SolanceDesign.onAccent)
        }
    }
}
