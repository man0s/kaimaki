package io.github.man0s.kaimaki.scenes

import kotlin.math.exp
import kotlin.math.min

/** Where the camera stands. zoom: larger is closer. view: angle above the table. */
data class Camera(val zoom: Float, val lift: Float, val shift: Float = 0f, val view: Float = 0.3f)

/** The size of the stage in dp, which decides where the camera stands */
data class StageSize(val width: Float = 390f, val height: Float = 844f) {
    val wide get() = width / height > 0.9f
    val small get() = height < 700
}

/** Follows a goal smoothly. The first one is taken at once. */
class Follow {
    private var now: Camera? = null
    fun step(goal: Camera, speed: Float, dt: Float): Camera {
        val from = now ?: goal
        return Camera(
            near(from.zoom, goal.zoom, speed, dt),
            near(from.lift, goal.lift, speed, dt),
            near(from.shift, goal.shift, speed, dt),
            near(from.view, goal.view, speed, dt)
        ).also {
            now =
                it
        }
    }
}

/** Colours of the scenes: a dark bar at night, white porcelain by day. Changing the theme is a sunrise. */
class Light {
    private var day = -1f
    fun set(u: Uniforms, dt: Float) {
        val goal = if (dark) 0f else 1f
        day = if (day < 0 || Motion.calm) goal else near(day, goal, 5f, dt)
        u["day"] = day
        u["deep"] = mix(DARK_DEEP, DAY_DEEP)
        u["glow"] = mix(DARK_GLOW, DAY_GLOW)
        u["accent"] = mix(DARK_ACCENT, DAY_ACCENT)
    }
    private val mixed = FloatArray(3)
    private fun mix(a: FloatArray, b: FloatArray): FloatArray {
        for (i in 0..2) mixed[i] = a[i] + (b[i] - a[i]) * day
        return mixed
    }

    companion object {
        /** Set by the theme */
        @Volatile var dark = false
        private val DARK_DEEP = floatArrayOf(0.118f, 0.086f, 0.067f)
        private val DARK_GLOW = floatArrayOf(0.45f, 0.28f, 0.11f)
        private val DARK_ACCENT = floatArrayOf(0.914f, 0.761f, 0.478f)
        private val DAY_DEEP = floatArrayOf(0.933f, 0.949f, 0.945f)
        private val DAY_GLOW = floatArrayOf(0.812f, 0.89f, 0.886f)
        private val DAY_ACCENT = floatArrayOf(0.043f, 0.431f, 0.471f)
    }
}

/** Coffee swinging in the glass: a damped spring on each axis. */
class Slosh {
    private var x = 0f
    private var z = 0f
    private var speedX = 0f
    private var speedZ = 0f

    @Volatile private var rest = 0f

    /** Pushes the glass, in dp of finger movement. */
    @Synchronized fun push(dx: Float, dy: Float) {
        speedX += (-dx * 0.05f).coerceIn(-0.5f, 0.5f)
        speedZ += (dy * 0.05f).coerceIn(-0.5f, 0.5f)
    }

    /** Keeps the surface level while the phone itself is tilted. */
    fun lean(sideways: Float) {
        rest = sideways.coerceIn(-0.3f, 0.3f)
    }

    @Synchronized fun step(u: Uniforms, dt: Float) {
        // In small steps, or a slow frame would throw the coffee out of the glass
        var left = dt
        while (left > 0) {
            val d = min(left, 0.01f)
            speedX += (-70 * (x - rest) - 2.4f * speedX) * d
            x = (x + speedX * d).coerceIn(-0.36f, 0.36f)
            speedZ += (-70 * z - 2.4f * speedZ) * d
            z = (z + speedZ * d).coerceIn(-0.36f, 0.36f)
            left -= d
        }
        u.set("tilt", x, z)
    }
}

/** Something you turn with a finger. It keeps turning for a while when you let go. */
class Turn(@Volatile var yaw: Float = 0f, private var spin: Float = 0f, private val idle: Float = 0f, private val drag: Float = 1.5f) {
    @Volatile var held = false

    @Volatile var pitch = 0f
    fun by(dx: Float, perDp: Float, kick: Float) {
        yaw += dx * perDp
        spin = (dx * kick).coerceIn(-6f, 6f)
    }
    fun step(dt: Float): Float {
        if (!held) {
            yaw += spin * dt
            val rest = if (Motion.calm) 0f else idle
            spin += (rest - spin) * (1 - exp(-drag * dt))
        }
        return yaw
    }
}

val GLASS = Source("room.glsl", "portafilter.glsl", "glass.frag")
val FREDDO = Source("room.glsl", "portafilter.glsl", "freddo.frag")
val BRIKI = Source("room.glsl", "briki.frag")
val BASKET = Source("grains.glsl", "basket.frag")
val PUCK = Source("grains.glsl", "puck.frag")
val GRIND = Source("grains.glsl", "grind.frag")
val BEAN = Source("bean.frag")
val BACKGROUND = Source("background.frag")
