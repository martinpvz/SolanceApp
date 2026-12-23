package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.SunShape
import com.example.solanceapp.ui.theme.SolBrand
import com.example.solanceapp.ui.theme.SolBrands
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.solBrand
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.SolIcons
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.solanceapp.ui.theme.SolDarkPalette
import com.example.solanceapp.ui.theme.SolLightPalette
import com.example.solanceapp.ui.theme.SolPalette
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import kotlinx.coroutines.launch

@Composable
fun ThemeSettingsScreen(preferencesRepository: UserPreferencesRepository, onNavigateBack: () -> Unit) {
    val mode by preferencesRepository.themeModeFlow.collectAsStateWithLifecycle(null)
    val accent by preferencesRepository.accentColorFlow.collectAsStateWithLifecycle(null)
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
            Eyebrow("Pareja de colores", Modifier.padding(top = 32.dp))
            Column(Modifier.padding(top = 12.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SolBrands.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { brand ->
                            BrandOption(brand, accent == brand.name, Modifier.weight(1f)) { scope.launch { preferencesRepository.setAccentColor(brand.name) } }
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
            val brand = solBrand
            palettes.forEach { palette ->
                Column(Modifier.weight(1f).height(132.dp).background(if (palette.isDark) palette.bg else brand.field)) {
                    Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.fillMaxWidth(.5f).height(6.dp).clip(CircleShape).background(Color.White))
                        Box(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(8.dp)).background(brand.pop))
                    }
                    val shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
                    Box(Modifier.fillMaxWidth().background(SolSun, shape).padding(top = 30.dp)) {
                        Box(Modifier.fillMaxWidth().height(30.dp).background(palette.bg, shape))
                    }
                }
            }
        }
        Text(label, color = if (selected) SolanceDesign.text else SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
    }
}

/** Los dos colores que forman la pareja, tal como se ven juntos en Inicio. */
@Composable
private fun BrandOption(brand: SolBrand, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.border(3.dp, if (selected) SolanceDesign.text else Color.Transparent, RoundedCornerShape(34.dp)).padding(6.dp)
            .clip(RoundedCornerShape(28.dp)).background(brand.field).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Box(Modifier.size(52.dp).background(brand.pop, SunShape), contentAlignment = Alignment.Center) {
            if (selected) Icon(SolIcons.Check, null, Modifier.size(20.dp), tint = SolInk)
        }
        Text(brand.label, color = brand.pop, style = MaterialTheme.typography.headlineSmall)
    }
}
