package io.github.man0s.kaimaki.ui.component

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.man0s.kaimaki.scenes.Scene
import io.github.man0s.kaimaki.scenes.SceneCanvas
import io.github.man0s.kaimaki.scenes.Slosh
import io.github.man0s.kaimaki.scenes.StageSize
import io.github.man0s.kaimaki.ui.theme.snappy
import kotlin.math.asin

/** How many stages are on the screen. The background behind them rests. */
val LocalStages = staticCompositionLocalOf { mutableIntStateOf(0) }

/**
 * A picture that fills the screen, with everything you touch in a tray under it, or next to it on a wide screen.
 * @param busy Something is being made: the rest steps back, and the screen stays on.
 * @param side Next to the logo
 */
@Composable
fun Stage(
    scene: Scene,
    contentPadding: PaddingValues,
    busy: Boolean,
    onSize: (StageSize) -> Unit,
    modifier: Modifier = Modifier,
    slosh: Slosh? = null,
    side: @Composable RowScope.() -> Unit = {},
    drinks: @Composable () -> Unit = {},
    tray: @Composable ColumnScope.() -> Unit
) {
    if (slosh != null) Tilt(slosh)
    val stages = LocalStages.current
    DisposableEffect(stages) {
        stages.intValue++
        onDispose { stages.intValue-- }
    }
    BoxWithConstraints(
        modifier.fillMaxSize().then(if (busy) Modifier.keepScreenOn() else Modifier).then(
            if (slosh != null) {
                Modifier.pushes(slosh)
            } else {
                Modifier
            }
        )
    ) {
        val size = StageSize(maxWidth.value, maxHeight.value)
        onSize(size)
        SceneCanvas(scene, Modifier.fillMaxSize())
        // While the navigation is away, the tray takes its place.
        val lower by animateDpAsState(
            if (busy && !size.wide) {
                contentPadding.calculateBottomPadding() - 72.dp
            } else {
                contentPadding.calculateBottomPadding()
            },
            snappy(),
            label = "tray"
        )
        val direction = LocalLayoutDirection.current
        val around = Modifier.padding(
            start = contentPadding.calculateStartPadding(direction),
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(direction)
        )
        val top: @Composable (Modifier) -> Unit = { place ->
            AnimatedVisibility(!busy, place, fadeIn(), fadeOut()) {
                Column(Modifier.padding(horizontal = 8.dp), Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp), Arrangement.spacedBy(16.dp)) {
                        Logo(Modifier.padding(top = 2.dp))
                        side()
                    }
                    drinks()
                }
            }
        }
        if (size.wide) {
            Row(around.fillMaxSize().padding(16.dp, 16.dp, 20.dp, lower + 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Box(Modifier.weight(1f).align(Alignment.Top)) { top(Modifier.widthIn(max = 420.dp)) }
                Tray(Modifier.widthIn(max = 384.dp).weight(1f, fill = false).imePadding(), tray)
            }
        } else {
            Column(around.fillMaxSize().padding(14.dp, 16.dp, 14.dp, lower), horizontalAlignment = Alignment.CenterHorizontally) {
                top(Modifier)
                Box(Modifier.weight(1f).imePadding().padding(top = 8.dp), Alignment.BottomCenter) {
                    Tray(Modifier.widthIn(max = 480.dp), tray)
                }
            }
        }
    }
}

@Composable
private fun Tray(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier.fillMaxWidth().clip(
                shape
            ).background(
                if (dark) Color(0xD61B3239) else Color(0xD9FFFFFF)
            ).border(1.dp, Color.White.copy(alpha = if (dark) 0.08f else 0.6f), shape)
                .verticalScroll(rememberScrollState()).animateContentSize(snappy()).padding(18.dp, 10.dp, 18.dp, 12.dp),
            content = content
        )
    }
}

/** A finger anywhere on the screen moves the coffee, whatever else it does there. */
private fun Modifier.pushes(slosh: Slosh) = pointerInput(slosh) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            for (change in event.changes) {
                val way = change.positionChange()
                slosh.push(way.x.toDp().value * 0.35f, way.y.toDp().value * 0.35f)
            }
        } while (event.changes.any { it.pressed })
    }
}

/** Coffee stays level when you tilt the phone. */
@Composable
private fun Tilt(slosh: Slosh) {
    val context = LocalContext.current
    LifecycleResumeEffect(slosh) {
        val sensors = context.getSystemService(SensorManager::class.java)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val sideways = asin((-event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f))
                slosh.lean(sideways / (Math.PI.toFloat() / 2) * 0.8f)
            }
            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onPauseOrDispose { sensors?.unregisterListener(listener) }
    }
}
