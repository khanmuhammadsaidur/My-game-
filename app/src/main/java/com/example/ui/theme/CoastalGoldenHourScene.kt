package com.example.ui.theme

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Interactive tilt + finger-drag parallax state for the full-screen coastal hero scene.
 */
class CoastalParallaxState {
    var tiltX by mutableFloatStateOf(0f)
    var tiltY by mutableFloatStateOf(0f)
    var dragX by mutableFloatStateOf(0f)
    var dragY by mutableFloatStateOf(0f)
    var isDragging = false

    val offsetX: Float
        get() = (tiltX * 0.55f + dragX * 0.85f).coerceIn(-1f, 1f)

    val offsetY: Float
        get() = (tiltY * 0.45f + dragY * 0.70f).coerceIn(-1f, 1f)
}

@Composable
fun rememberCoastalParallaxState(): CoastalParallaxState {
    val state = remember { CoastalParallaxState() }
    val context = LocalContext.current

    // Gentle hardware tilt parallax (accelerometer needs no runtime permission)
    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nx = (-event.values[0] / 4.2f).coerceIn(-1f, 1f)
                val ny = ((event.values[1] - 4.8f) / 4.5f).coerceIn(-1f, 1f)
                state.tiltX += (nx - state.tiltX) * 0.08f
                state.tiltY += (ny - state.tiltY) * 0.08f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensorManager != null && accel != null) {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    // Spring-back decay for finger-drag parallax when released
    LaunchedEffect(Unit) {
        while (true) {
            delay(16L)
            if (!state.isDragging) {
                state.dragX *= 0.91f
                state.dragY *= 0.91f
                if (abs(state.dragX) < 0.002f) state.dragX = 0f
                if (abs(state.dragY) < 0.002f) state.dragY = 0f
            }
        }
    }

    return state
}

fun Modifier.coastalParallaxDrag(state: CoastalParallaxState): Modifier =
    this.pointerInput(state) {
        detectDragGestures(
            onDragStart = { state.isDragging = true },
            onDragEnd = { state.isDragging = false },
            onDragCancel = { state.isDragging = false },
            onDrag = { change, dragAmount ->
                change.consume()
                state.dragX = (state.dragX + dragAmount.x / 260f).coerceIn(-1f, 1f)
                state.dragY = (state.dragY + dragAmount.y / 260f).coerceIn(-1f, 1f)
            }
        )
    }
