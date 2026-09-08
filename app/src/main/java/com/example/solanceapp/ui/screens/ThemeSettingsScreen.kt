package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.data.preferences.ThemeMode
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentColorFromName
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Singleton state that survives any recreation. */
private object AccentSelectionState {
    private val _selected = mutableStateOf("LIME")
    var selected: String
        get() = _selected.value
        set(value) { _selected.value = value }
}

@Composable
fun ThemeSettingsScreen(
    preferencesRepository: UserPreferencesRepository,
    onNavigateBack: () -> Unit,
) {
    val currentTheme by preferencesRepository.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        AccentSelectionState.selected = preferencesRepository.accentColorFlow.first()
    }

    Scaffold(
        containerColor = SolanceDesign.bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    onClick = onNavigateBack,
                )
                Spacer(Modifier.padding(start = 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Eyebrow(text = "PERSONALIZACIÓN")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Tema",
                        color = SolanceDesign.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Eyebrow(text = "MODO")
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeTile(
                    label = "Claro",
                    selected = currentTheme == ThemeMode.LIGHT,
                    bg = Brush.linearGradient(listOf(Color(0xFFFAFAFA), Color(0xFFE8E8E8))),
                    fg = Color(0xFF0A0A0B),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            preferencesRepository.setThemeMode(ThemeMode.LIGHT)
                            snackbarHostState.showSnackbar("Tema claro aplicado")
                        }
                    },
                )
                ModeTile(
                    label = "Oscuro",
                    selected = currentTheme == ThemeMode.DARK,
                    bg = Brush.linearGradient(listOf(SolanceDesign.bg, Color(0xFF1C1F26))),
                    fg = Color.White,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            preferencesRepository.setThemeMode(ThemeMode.DARK)
                            snackbarHostState.showSnackbar("Tema oscuro aplicado")
                        }
                    },
                )
                ModeTile(
                    label = "Auto",
                    selected = currentTheme == ThemeMode.SYSTEM,
                    bg = Brush.linearGradient(
                        0f to Color(0xFFFAFAFA),
                        0.5f to Color(0xFFFAFAFA),
                        0.5f to SolanceDesign.bg,
                        1f to SolanceDesign.bg,
                    ),
                    fg = Color(0xFF888888),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            preferencesRepository.setThemeMode(ThemeMode.SYSTEM)
                            snackbarHostState.showSnackbar("Tema automático aplicado")
                        }
                    },
                )
            }

            Spacer(Modifier.height(28.dp))
            Eyebrow(text = "COLOR PRIMARIO")
            Spacer(Modifier.height(12.dp))

            val accents = listOf(
                "Lima"      to "LIME",
                "Magenta"   to "MAGENTA",
                "Cyan"      to "CYAN",
                "Ámbar"     to "AMBER",
                "Violeta"   to "VIOLET",
                "Esmeralda" to "EMERALD",
            )
            val rows = accents.chunked(3)
            rows.forEachIndexed { i, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (name, key) ->
                        AccentTile(
                            name = name,
                            color = accentColorFromName(key),
                            selected = AccentSelectionState.selected == key,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                AccentSelectionState.selected = key
                                scope.launch {
                                    preferencesRepository.setAccentColor(key)
                                }
                            },
                        )
                    }
                    repeat(3 - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                if (i < rows.size - 1) Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ModeTile(
    label: String,
    selected: Boolean,
    bg: Brush,
    fg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    Box(
        modifier = modifier
            .height(78.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else SolanceDesign.line,
                shape = RoundedCornerShape(18.dp),
            )
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun AccentTile(
    name: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) color.copy(alpha = 0.18f) else SolanceDesign.surface)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) color else SolanceDesign.line,
                shape = RoundedCornerShape(16.dp),
            )
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = name,
            color = SolanceDesign.text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
