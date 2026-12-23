package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.fillMaxHeight
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.BigTitle
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.TileShape
import com.example.solanceapp.ui.components.toneAction
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.toneOnAction
import com.example.solanceapp.ui.components.tonePanel
import com.example.solanceapp.ui.theme.SolPink
import com.example.solanceapp.ui.theme.fieldColor
import com.example.solanceapp.ui.theme.navigationBarInset
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import com.example.solanceapp.ui.theme.SolDarkPalette
import com.example.solanceapp.ui.theme.SolLightPalette
import com.example.solanceapp.ui.theme.SolPalette
import kotlinx.coroutines.launch

@Composable
fun ThemeSettingsScreen(preferencesRepository: UserPreferencesRepository, onNavigateBack: () -> Unit) {
    val mode by preferencesRepository.themeModeFlow.collectAsStateWithLifecycle(null)
    val accent by preferencesRepository.accentColorFlow.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()

    // La pantalla misma va cambiando con lo que se elige.
    ColorScreen("Tema y color", onNavigateBack, CardTone(fieldColor, Color.White)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 32.dp + navigationBarInset())) {
            BigTitle("Ponle", "tu color", modifier = Modifier.padding(horizontal = 10.dp), color = solBrand.pop, size = 128)
            Text("Pareja de colores", Modifier.padding(horizontal = 10.dp).padding(top = 22.dp, bottom = 12.dp).semantics { heading() }, color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SolBrands.chunked(2).forEach { row ->
                    TileRow {
                        row.forEach { brand ->
                            BrandOption(brand, accent == brand.name, Modifier.weight(1f).fillMaxHeight()) { scope.launch { preferencesRepository.setAccentColor(brand.name) } }
                        }
                    }
                }
            }
            Text("Modo", Modifier.padding(horizontal = 10.dp).padding(top = 26.dp, bottom = 12.dp).semantics { heading() }, color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple(ThemeMode.SYSTEM, "Automático", listOf(SolDarkPalette, SolLightPalette)),
                    Triple(ThemeMode.DARK, "Oscuro", listOf(SolDarkPalette)),
                    Triple(ThemeMode.LIGHT, "Claro", listOf(SolLightPalette)),
                ).forEach { (option, label, palettes) ->
                    ModeTile(label, palettes, mode == option, Modifier.weight(1f)) { scope.launch { preferencesRepository.setThemeMode(option) } }
                }
            }
        }
    }
}

/** Miniatura de Inicio con los colores de cada modo. */
@Composable
private fun ModeTile(label: String, palettes: List<SolPalette>, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(30.dp)).background(if (selected) toneAction else tonePanel).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(23.dp))) {
            val brand = solBrand
            palettes.forEach { palette ->
                Column(Modifier.weight(1f).height(148.dp).background(if (palette.isDark) palette.bg else brand.field)) {
                    Box(Modifier.padding(start = 10.dp, end = 10.dp, top = 22.dp).fillMaxWidth().height(28.dp).clip(RoundedCornerShape(9.dp)).background(brand.pop))
                    Box(Modifier.weight(1f))
                    // Dos placas y la hoja, como en Inicio.
                    val shape = RoundedCornerShape(topStart = 15.dp, topEnd = 15.dp)
                    Box(Modifier.fillMaxWidth().background(SolSun, shape).padding(top = 24.dp)) {
                        Box(Modifier.fillMaxWidth().background(SolPink, shape).padding(top = 24.dp)) { Box(Modifier.fillMaxWidth().height(22.dp).background(palette.bg, shape)) }
                    }
                }
            }
        }
        Text(label, Modifier.padding(bottom = 4.dp), color = if (selected) toneOnAction else toneInk, style = MaterialTheme.typography.titleSmall, maxLines = 1)
    }
}

/** Los dos colores que forman la pareja, tal como se ven juntos en Inicio. */
@Composable
private fun BrandOption(brand: SolBrand, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(TileShape).background(brand.field).border(4.dp, if (selected) Color.White else Color.White.copy(alpha = .16f), TileShape).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.padding(bottom = 22.dp).size(72.dp).background(brand.pop, SunShape), contentAlignment = Alignment.Center) {
            if (selected) Icon(SolIcons.Check, null, Modifier.size(30.dp), tint = SolInk)
        }
        Text(brand.label, color = brand.pop, style = MaterialTheme.typography.headlineSmall)
    }
}
