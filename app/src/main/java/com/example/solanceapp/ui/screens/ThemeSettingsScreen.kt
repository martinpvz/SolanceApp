package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.preferences.ThemeMode
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolDarkPalette
import com.example.solanceapp.ui.theme.SolLightPalette
import com.example.solanceapp.ui.theme.SolPalette
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentColorFromName
import com.example.solanceapp.ui.theme.accentInk
import kotlinx.coroutines.launch

private val accents = listOf(
    "LIME" to "Lima", "CYAN" to "Cian", "VIOLET" to "Violeta", "MAGENTA" to "Magenta", "EMERALD" to "Esmeralda", "AMBER" to "Ámbar",
)

@Composable
fun ThemeSettingsScreen(preferencesRepository: UserPreferencesRepository, onNavigateBack: () -> Unit) {
    val mode by preferencesRepository.themeModeFlow.collectAsState(null)
    val accent by preferencesRepository.accentColorFlow.collectAsState(null)
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).safeDrawingPadding()) {
        SolTopBar("Tema y color", onNavigateBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
            Eyebrow("Modo")
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    Triple(ThemeMode.SYSTEM, "Automático", listOf(SolDarkPalette, SolLightPalette)),
                    Triple(ThemeMode.DARK, "Oscuro", listOf(SolDarkPalette)),
                    Triple(ThemeMode.LIGHT, "Claro", listOf(SolLightPalette)),
                ).forEach { (option, label, palettes) ->
                    ModeTile(label, palettes, mode == option, Modifier.weight(1f)) { scope.launch { preferencesRepository.setThemeMode(option) } }
                }
            }
            Eyebrow("Color de acento", Modifier.padding(top = 32.dp))
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accents.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (key, label) ->
                            AccentOption(label, accentColorFromName(key), accent == key, Modifier.weight(1f)) {
                                scope.launch { preferencesRepository.setAccentColor(key) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Miniatura de Inicio con los colores de cada modo. */
@Composable
private fun ModeTile(label: String, palettes: List<SolPalette>, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(18.dp))
                .border(2.dp, if (selected) accentInk else SolanceDesign.lineStrong, RoundedCornerShape(18.dp)),
        ) {
            palettes.forEach { palette ->
                Column(Modifier.weight(1f).height(132.dp).background(palette.bg).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(.7f).height(8.dp).clip(CircleShape).background(palette.text))
                    Box(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(8.dp)).background(LocalAccent.current))
                    repeat(2) { Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(6.dp)).background(palette.surfaceAlt)) }
                }
            }
        }
        Text(label, color = if (selected) SolanceDesign.text else SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun AccentOption(label: String, color: Color, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(56.dp).border(2.dp, if (selected) SolanceDesign.text else Color.Transparent, CircleShape)
                .padding(6.dp).clip(CircleShape).background(color),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = SolanceDesign.onAccent) }
        Text(label, color = if (selected) SolanceDesign.text else SolanceDesign.textDim, style = MaterialTheme.typography.labelMedium)
    }
}
