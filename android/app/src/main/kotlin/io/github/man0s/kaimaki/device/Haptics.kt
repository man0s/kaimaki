package io.github.man0s.kaimaki.device

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Things you feel, because at the machine your eyes are on the cup and your hands are full. */
class Haptics(context: Context) {
    private val vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        context.getSystemService(Vibrator::class.java)
    }?.takeIf { it.hasVibrator() }

    /** Crisp ones where the motor can do them, otherwise plain ones with the same rhythm */
    private fun play(fallback: LongArray, vararg parts: Triple<Int, Float, Int>) {
        vibrator ?: return
        val effect = if (Build.VERSION.SDK_INT >= 31 && vibrator.areAllPrimitivesSupported(*parts.map { it.first }.toIntArray())) {
            VibrationEffect.startComposition().apply { for ((id, scale, delay) in parts) addPrimitive(id, scale, delay) }.compose()
        } else {
            VibrationEffect.createWaveform(fallback, -1)
        }
        vibrator.vibrate(effect)
    }

    fun start() = play(longArrayOf(0, 15), Triple(CLICK, 0.8f, 0))
    fun stop() = play(longArrayOf(0, 15, 40, 15), Triple(CLICK, 0.8f, 0), Triple(CLICK, 0.5f, 60))

    /** One notch */
    fun tick() = play(longArrayOf(0, 8), Triple(TICK, 0.5f, 0))

    /** The usual time has come */
    fun soon() = play(longArrayOf(0, 60, 80, 60), Triple(RISE, 0.9f, 0), Triple(CLICK, 1f, 0), Triple(RISE, 0.9f, 90), Triple(CLICK, 1f, 0))

    /** Goes with a bell. Long enough to notice in an apron pocket. */
    fun bell(notes: Int) {
        vibrator?.vibrate(
            VibrationEffect.createWaveform(
                LongArray(notes * 2) {
                    if (it == 0) {
                        0
                    } else if (it % 2 == 0) {
                        90
                    } else {
                        160
                    }
                },
                -1
            )
        )
    }

    @SuppressLint("InlinedApi") // plain numbers, only used where the phone knows them
    private companion object {
        const val CLICK = VibrationEffect.Composition.PRIMITIVE_CLICK
        const val TICK = VibrationEffect.Composition.PRIMITIVE_TICK
        const val RISE = VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
    }
}
