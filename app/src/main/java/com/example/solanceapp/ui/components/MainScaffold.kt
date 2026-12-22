package com.example.solanceapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Default.CreditCard),
    MOVEMENTS("Movimientos", Icons.AutoMirrored.Filled.ReceiptLong),
    ANALYSIS("Análisis", Icons.Default.PieChart),
    MORE("Más", Icons.Default.MoreHoriz),
}

/** Contenedor de las pantallas principales: la barra permanece quieta mientras cambia el contenido. */
@Composable
fun MainScaffold(currentTab: MainTab?, onTabChange: (MainTab) -> Unit, content: @Composable () -> Unit) {
    // Conserva la última pestaña mientras la barra se oculta, para que el indicador no salte.
    var lastTab by remember { mutableStateOf(currentTab ?: MainTab.HOME) }
    if (currentTab != null && currentTab != lastTab) lastTab = currentTab
    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        content()
        AnimatedVisibility(
            visible = currentTab != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(SolMotion.LONG, easing = SolMotion.Emphasized)) { it } + fadeIn(),
            exit = slideOutVertically(tween(SolMotion.MEDIUM)) { it } + fadeOut(),
        ) {
            FloatingTabBar(lastTab, onTabChange, Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun FloatingTabBar(active: MainTab, onChange: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .shadow(18.dp, CircleShape)
            .clip(CircleShape)
            .background(if (SolanceDesign.isDark) SolanceDesign.surfaceAlt else SolanceDesign.surface)
            .border(1.dp, SolanceDesign.line, CircleShape)
            .padding(6.dp)
            .height(56.dp),
    ) {
        val tabWidth = maxWidth / MainTab.entries.size
        val x by animateDpAsState(tabWidth * active.ordinal, spring(0.78f, 420f), label = "tabIndicator")
        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((x).roundToPx(), 0) }.width(tabWidth).fillMaxHeight().clip(CircleShape).background(LocalAccent.current))
        Row(Modifier.fillMaxSize()) {
            MainTab.entries.forEach { tab ->
                val selected = tab == active
                val tint by animateColorAsState(
                    if (selected) SolanceDesign.onAccent else SolanceDesign.textDim, tween(SolMotion.MEDIUM), label = "tabTint",
                )
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .selectable(selected, role = Role.Tab) { onChange(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Icon(tab.icon, null, Modifier.size(21.dp), tint = tint)
                    Text(tab.label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}
