package com.example.solanceapp.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.LayoutModifier
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch

/** Duraciones y curvas compartidas, para que toda la app se mueva igual. */
object SolMotion {
    const val SHORT = 120
    const val MEDIUM = 240
    const val LONG = 420
    const val CHART = 800
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/** Si la lista ya se había mostrado: lo que se crea después se descubrió al deslizar y debe estar ya en su lugar. */
fun LazyListState.alreadyLaidOut(): Boolean = Snapshot.withoutReadObservation { layoutInfo.totalItemsCount > 0 }

/**
 * Entrada escalonada: aparece y sube la primera vez que se muestra. Dentro de una lista se pasa [list]:
 * lo que se descubre al deslizar aparece de inmediato, porque esperar su turno se ve como un hueco.
 */
fun Modifier.appear(index: Int = 0, list: LazyListState? = null): Modifier = composed {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown || list?.alreadyLaidOut() == true) 1f else 0f) }
    LaunchedEffect(Unit) {
        shown = true
        if (progress.value < 1f) progress.animateTo(1f, tween(SolMotion.LONG, delayMillis = index * 45, easing = SolMotion.Emphasized))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 22.dp.toPx()
    }
}

/** Fondo que pasa de un color a otro. Solo se vuelve a dibujar: la pantalla no se compone en cada cuadro. */
@Composable
fun Modifier.fadingBackground(color: Color): Modifier {
    val shown = animateColorAsState(color, tween(SolMotion.MEDIUM), label = "field")
    return drawBehind { drawRect(shown.value) }
}

/** Avance de 0 a 1 para dibujar gráficas. Se repite cuando cambia [key], no al volver a pasar por la gráfica. */
@Composable
fun rememberChartProgress(key: Any?): State<Float> {
    var drawn by rememberSaveable { mutableStateOf(false) }
    val restored = remember { booleanArrayOf(drawn) }
    val progress = remember(key) { Animatable(if (restored[0]) 1f else 0f).also { restored[0] = false } }
    LaunchedEffect(key) {
        drawn = true
        if (progress.value < 1f) progress.animateTo(1f, tween(SolMotion.CHART, easing = SolMotion.Emphasized))
    }
    return progress.asState()
}

/** Pulsación con rebote. No cuesta nada hasta el primer toque, así las listas largas se desplazan sin trabas. */
fun Modifier.springTap(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = clickable(
    interactionSource = null, indication = SpringIndication, enabled = enabled, onClickLabel = onClickLabel, role = role, onClick = onClick,
)

private object SpringIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = SpringNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = System.identityHashCode(this)
}

private class SpringNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val scale = Animatable(1f)

    override fun onAttach() {
        coroutineScope.launch {
            val pressed = mutableSetOf<PressInteraction.Press>()
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressed += interaction
                    is PressInteraction.Release -> pressed -= interaction.press
                    is PressInteraction.Cancel -> pressed -= interaction.press
                    else -> return@collect
                }
                val target = if (pressed.isEmpty()) 1f else .97f
                launch { scale.animateTo(target, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val value = scale.value
        if (value == 1f) drawContent() else scale(value) { this@draw.drawContent() }
    }
}

/** Espacio de arriba y de los lados: barra de estado, cámara y, de lado, los botones de Android. */
@Composable
fun Modifier.screenInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))

/** Alto de la barra de navegación de Android, para que lo último de una lista no quede debajo. */
@Composable
fun navigationBarInset(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Reduce el contenido lo justo para que quepa, en lugar de cortarlo. Nunca lo agranda. */
fun Modifier.shrinkToFit(): Modifier = this then ShrinkToFit

private object ShrinkToFit : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val content = measurable.measure(Constraints())
        val fit = minOf(
            1f,
            if (constraints.hasBoundedWidth && content.width > 0) constraints.maxWidth / content.width.toFloat() else 1f,
            if (constraints.hasBoundedHeight && content.height > 0) constraints.maxHeight / content.height.toFloat() else 1f,
        )
        val width = (content.width * fit).toInt().coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (content.height * fit).toInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            // Si el espacio mínimo es más alto que el contenido, queda centrado y no pegado arriba.
            content.placeWithLayer(0, ((height - content.height * fit) / 2).toInt().coerceAtLeast(0)) {
                scaleX = fit; scaleY = fit
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }

    // Para igualar la altura de dos mosaicos se pregunta cuánto mide esto sin dibujarlo.
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = height(measurable, width)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = height(measurable, width)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = measurable.maxIntrinsicWidth(Constraints.Infinity)
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = 0

    private fun height(measurable: IntrinsicMeasurable, width: Int): Int {
        val content = measurable.maxIntrinsicWidth(Constraints.Infinity).coerceAtLeast(1)
        return kotlin.math.ceil(measurable.maxIntrinsicHeight(Constraints.Infinity) * minOf(1f, width / content.toFloat())).toInt()
    }
}

/**
 * Inclinación del teléfono entre -1 y 1. Solo escucha el sensor con la pantalla activa y
 * respeta la opción del sistema de quitar animaciones.
 */
@Composable
fun rememberDeviceTilt(enabled: Boolean = true): State<Offset> {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(context, owner, enabled) {
        // Sin sensor la pieza queda derecha, no en la última inclinación.
        if (!enabled) tilt.value = Offset.Zero
        val animationsOff = Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) == 0f
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = if (animationsOff || !enabled) null else manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val target = Offset(
                    (event.values[0] / 5f).coerceIn(-1f, 1f),
                    ((event.values[1] - 6f) / 5f).coerceIn(-1f, 1f),
                )
                val next = tilt.value + (target - tilt.value) * 0.12f
                if ((next - tilt.value).getDistance() > 0.002f) tilt.value = next
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sensor?.let {
                    manager?.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
                }
                Lifecycle.Event.ON_PAUSE -> manager?.unregisterListener(listener)
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            manager?.unregisterListener(listener)
        }
    }
    return tilt
}
