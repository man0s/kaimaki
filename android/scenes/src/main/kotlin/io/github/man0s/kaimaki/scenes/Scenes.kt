package io.github.man0s.kaimaki.scenes

import io.github.man0s.kaimaki.domain.FreddoKind
import io.github.man0s.kaimaki.domain.FreddoStep
import io.github.man0s.kaimaki.domain.Lever
import io.github.man0s.kaimaki.domain.Sample
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Runs while a shot does. Scenes read it on the graphics thread, every frame. */
interface Clock {
    val running: Boolean

    /** Seconds since the start, or how long it ran */
    val elapsed: Float
}

private const val FULL = 0.05f
private const val EMPTY = -0.67f

/** Water needs a few seconds to soak the puck before the first drops fall. Beads show on the basket a little earlier. */
private const val SOAK = 5f

/** Seconds to change cups */
private const val SWAP = 0.8f

/**
 * The espresso scene: a bottomless portafilter pouring into a glass, driven by the shot timer.
 * @property swaps Times at which a new cup slides in
 */
class PourScene(private val clock: Clock, private val slosh: Slosh, private val swaps: () -> List<Float> = { emptyList() }) :
    Scene(GLASS, 0.75f) {
    @Volatile var usual = 24f to 34f

    @Volatile var pre = 0f

    @Volatile var goal = Camera(0.9f, 0.13f, 0f, 0.325f)
    private val light = Light()
    private val camera = Follow()
    private var level = if (swaps().isEmpty()) FULL else EMPTY
    private var pour = 0f
    private var wet = 0f
    private var machine = 0f
    private var blond = 0.6f
    private var cup = 0
    private var swap = 1f

    override fun update(u: Uniforms, dt: Float) {
        val on = clock.running
        val seconds = clock.elapsed
        val (from, to) = usual
        val elapsed = max(0f, seconds - pre)
        val cuts = swaps()
        val run = max(0f, elapsed - SOAK)

        var slide = 0f
        var target = min(0.5f, EMPTY + (FULL - EMPTY) * (run / ((from + to) / 2 - SOAK)).pow(0.72f))
        if (cuts.isNotEmpty()) {
            val now = if (on) {
                cuts.count { it <= seconds }
            } else if (seconds > 0) {
                cup
            } else {
                0
            }
            if (now != cup) {
                cup = now
                swap = if (now > 0 && !Motion.calm) 0f else 1f
                if (swap > 0) level = EMPTY
            }
            if (swap < 1) {
                val before = swap
                swap = min(1f, swap + dt / SWAP)
                if (before < 0.5f && swap >= 0.5f) level = EMPTY
                val t = if (swap < 0.5f) swap * 2 else 2 - swap * 2
                slide = 2.8f * t * t * if (swap < 0.5f) 1 else -1
            }
            val since = if (cup > 0) cuts[cup - 1] else SOAK + pre
            target = if (swap < 0.5f) level else EMPTY + 0.45f * (max(0f, seconds - since) / 9).pow(0.72f)
            if (!on) target = if (seconds > 0) level else EMPTY
        } else if (!on) {
            target = FULL
        }

        level = near(level, target, if (on) 7f else 2.5f, dt)
        pour = near(pour, if (on) min(1f, run / 3) else 0f, 6f, dt)
        wet = if (on) ((elapsed - 1.8f) / 4.2f).coerceIn(0f, 1f) else near(wet, 0f, 6f, dt)
        machine = near(machine, if (on) 1f else 0f, 5f, dt)
        blond = near(blond, if (on) min(1f, run / (to * 1.1f - SOAK)) else 0.6f, 4f, dt)
        u.camera(camera.step(goal, if (on) 2.8f else 6f, dt))
        slosh.step(u, dt)
        u["level"] = level
        u["slide"] = slide
        u["mark"] = if (cuts.isEmpty()) FULL else -2f
        u["heat"] = if (cuts.isNotEmpty() && !on) 0f else 0.75f
        u["clear"] = 0f
        u["pour"] = pour
        u["wet"] = wet
        u["machine"] = machine
        u["blond"] = blond
        light.set(u, dt)
    }
}

private fun Uniforms.camera(c: Camera) {
    this["zoom"] = c.zoom
    this["lift"] = c.lift
    this["shift"] = c.shift
    this["view"] = c.view
}

/** What the freddo scene shows. [now] is null when nothing is being made. */
data class FreddoPlan(
    val now: FreddoStep? = null,
    val steps: List<FreddoStep> = emptyList(),
    val kind: FreddoKind = FreddoKind.ESPRESSO,
    val out: Float = 45f,
    val milk: Float = 100f,
    val usual: Pair<Float, Float> = 29f to 41f,
    val pre: Float = 0f,
    val size: StageSize = StageSize()
)

/** The freddo cup with hot coffee and the frother, then the glass with fresh ice, and milk on top. */
class FreddoScene(private val clock: Clock, private val slosh: Slosh) : Scene(FREDDO, 0.75f) {
    @Volatile var plan = FreddoPlan()
    private val light = Light()
    private val camera = Follow()
    private var fill = 0.8f
    private var foam = 0.36f
    private var milk = 0f
    private var ice = 1f
    private var shake = 0f
    private var white = 0f
    private var whisk = 0f
    private var stand = 0f
    private var tip = 0f
    private var flow = 0f
    private var view = 0.3f
    private var straw = 0f
    private var machine = 0f
    private var wet = 0f
    private var pour = 0f
    private var blond = 0f
    private var since = 0f
    private var before: FreddoStep? = null

    override fun update(u: Uniforms, dt: Float) {
        val (now, steps, kind, out, milkMl, usual, pre, size) = plan
        fun near(value: Float, goal: Float, speed: Float) = near(value, goal, speed, dt)
        since = if (now == before) since + dt else 0f
        before = now
        val frappe = kind == FreddoKind.FRAPPE
        val at = if (now != null) steps.indexOf(now) else steps.size
        val on = clock.running
        val part = if (on) clock.elapsed else 0f
        val straining = now == FreddoStep.STRAIN
        val filling = now == FreddoStep.FILL
        val iced = now == null || if (frappe) at >= 2 else at >= steps.indexOf(FreddoStep.STRAIN)
        val topping = when {
            kind != FreddoKind.CAPPUCCINO -> 0f
            now == null || at > steps.indexOf(FreddoStep.MILK) -> 1f
            now == FreddoStep.MILK -> min(1f, part / now.seconds!!)
            else -> 0f
        }
        white = near(white, topping, 2.5f)
        milk = near(milk, if (white > 0.02f) 1f else 0f, 4f)

        // Fresh glass, fresh ice: the coffee is still in the other cup for a moment.
        if (straining && since == 0f) {
            fill = 0f
            foam = 0f
            ice = 0f
        }
        // A frappé is made in its own glass: a little coffee, a lot of foam, then ice and water.
        if (filling && since == 0f) ice = 0f
        val poured = if (filling) min(1f, max(0f, since - 1.2f) / 3.5f) else 1f
        val beaten = when (now) {
            FreddoStep.FROTH -> min(1f, part / now.seconds!!)
            FreddoStep.MIX -> 0f
            else -> 1f
        }
        // The picture follows the amounts you chose, within what the glass can hold.
        val more = (out - 50).coerceIn(-25f, 20f)
        val topped = milkMl.coerceIn(50f, if (more > 5) 90f else 130f)
        val through = if (straining) min(1f, max(0f, since - 1.6f) / STRAINING) else 1f
        val pulling = now == FreddoStep.PULL
        val run = if (pulling && on) max(0f, part - pre - SOAK) else 0f
        val hot = if (pulling) min(1f, run / ((usual.first + usual.second) / 2 - pre - SOAK)) else 1f
        val froth = if (now == FreddoStep.SHAKE) min(1f, part / now.seconds!!) else 0f
        fill = near(
            fill,
            when {
                frappe -> 0.07f + 0.29f * beaten + if (iced) 0.55f * poured else 0f
                iced -> (0.80f + 0.003f * more) * through + 0.0012f * topped * white
                else -> (0.17f + 0.002f * more) * hot + 0.17f * froth
            },
            4f
        )
        foam =
            near(
                foam,
                if (frappe) {
                    0.02f + 0.44f * beaten
                } else if (iced) {
                    0.36f * through + 0.0014f * topped * white
                } else {
                    0.02f * hot +
                        0.22f * froth
                },
                4f
            )
        ice = if (iced || now == FreddoStep.SHAKE) min(1f, ice + dt * 1.1f) else 0f
        shake = near(shake, if ((now == FreddoStep.SHAKE || now == FreddoStep.FROTH) && on) 1f else 0f, 6f)
        straw = near(straw, if (frappe && (now == null || now == FreddoStep.SIP)) 1f else 0f, 4f)
        whisk = near(whisk, if (now == FreddoStep.SHAKE || now == FreddoStep.FROTH) 1f else 0f, 5f)
        machine = near(machine, if (pulling) 1f else 0f, 5f)
        wet = near(wet, if (pulling && on) ((part - pre - 1.8f) / 4.2f).coerceIn(0f, 1f) else 0f, 8f)
        pour = near(pour, min(1f, run / 3), 6f)
        blond = near(blond, min(1f, run / ((usual.second - pre) * 1.1f - SOAK)), 4f)
        stand = if (frappe) 0f else near(stand, if (iced) 0f else 1f, 6f)
        tip = near(tip, if (straining && since < STRAINING + 2.4f) 1f else 0f, 4f)
        view = near(
            view,
            if (frappe && !iced) {
                0.42f
            } else if (iced) {
                0.3f
            } else {
                0.66f
            },
            4f
        )
        flow = near(flow, if (straining && since > 1.4f && through < 1) 1f else 0f, 8f)

        val small = size.small
        val goal = when {
            size.wide -> Camera(if (straining) 0.62f else 0.8f, if (straining) -0.18f else -0.04f)
            (pulling || now == FreddoStep.SHAKE) && small -> Camera(0.4f, 0.56f)
            straining -> Camera(if (small) 0.32f else 0.48f, if (small) 0.33f else 0.2f)
            iced || frappe -> Camera(if (small) 0.42f else 0.7f, if (small) 0.36f else 0.28f)
            else -> Camera(if (small) 0.46f else 0.7f, if (small) 0.42f else 0.36f)
        }
        u.camera(camera.step(goal, 4f, dt).copy(shift = if (size.wide) -0.42f else 0f, view = view))
        slosh.step(u, dt)
        u["stand"] = stand
        u["tip"] = tip
        u["straw"] = straw
        u["machine"] = machine
        u["wet"] = wet
        u["pour"] = pour
        u["blond"] = blond
        u["fill"] = fill
        u["foam"] = foam
        u["milk"] = milk
        u["ice"] = ice
        u["cubesIn"] = if (iced) 9f else 3f
        u["shake"] = shake
        u["whisk"] = whisk
        u["flow"] = flow
        light.set(u, dt)
    }
    private companion object {
        /** Seconds to pour through the strainer */
        const val STRAINING = 5f
    }
}

enum class GreekStep { MIX, HEAT, POUR, SETTLE, ENJOY }

/** @property rose Seconds until the foam rose last time */
data class GreekPlan(val now: GreekStep? = null, val sand: Boolean = false, val rose: Float? = null, val size: StageSize = StageSize())

/** A copper briki on the flame or in hot sand, then the cup */
class GreekScene(private val clock: Clock) : Scene(BRIKI, 0.75f) {
    @Volatile var plan = GreekPlan()
    private val light = Light()
    private var close = 1f
    private var rise = 0.15f
    private var fire = 0f
    private var heat = 0f
    private var serve = 0f
    private var stir = 0f
    private var tip = 0f
    private var zoom = 0f
    private var sandy = -1f

    override fun update(u: Uniforms, dt: Float) {
        val (now, sand, rose, size) = plan
        val heating = now == GreekStep.HEAT && clock.running
        // Foam closes over most of the usual time, and climbs only near the end.
        val part = if (heating) clock.elapsed / (rose ?: if (sand) 210f else 150f) else 0f
        close = near(
            close,
            when {
                now == null -> 1f
                now == GreekStep.MIX -> 0f
                heating -> ((part - 0.15f) / 0.7f).coerceIn(0f, 1f)
                now == GreekStep.HEAT -> 0f
                else -> 1f
            },
            3f,
            dt
        )
        rise = near(
            rise,
            if (now == null) {
                0.15f
            } else if (heating) {
                min(0.9f, max(0f, part - 0.72f) * 2.6f)
            } else {
                0f
            },
            2f,
            dt
        )
        fire = near(fire, if (!sand && (heating || now == null)) 1f else 0f, 5f, dt)
        heat = near(heat, if (sand && now != GreekStep.MIX) 1f else 0f, 2f, dt)
        serve = near(serve, if (now == GreekStep.SETTLE || now == GreekStep.ENJOY) 1f else 0f, 4f, dt)
        stir = near(stir, if (now == GreekStep.MIX) 1f else 0f, 4f, dt)
        val pouring = now == GreekStep.POUR
        tip = near(tip, if (pouring) 1f else 0f, 3f, dt)
        val goal = if (size.wide) {
            (if (pouring) 0.62f else 0.72f)
        } else if (size.small) {
            (if (pouring) 0.36f else 0.43f)
        } else if (pouring) {
            0.52f
        } else {
            0.68f
        }
        zoom = if (zoom == 0f) goal else near(zoom, goal, 4f, dt)
        sandy = if (sand) 1f else 0f
        u.camera(
            Camera(
                zoom,
                if (size.wide) {
                    0f
                } else if (size.small) {
                    0.38f
                } else {
                    0.32f
                },
                if (size.wide) -0.42f else 0f,
                0.6f
            )
        )
        u["close"] = close
        u["rise"] = rise
        u["fire"] = fire
        u["sand"] = sandy
        u["heat"] = heat
        u["serve"] = serve
        u["stir"] = stir
        u["tip"] = tip
        light.set(u, dt)
    }
}

/** A glass of lemon water, cocoa or tea */
class SampleScene(private val slosh: Slosh) : Scene(GLASS) {
    @Volatile var sample = Sample.SOUR
    private val light = Light()
    private val tint = TINT.getValue(Sample.SOUR).copyOf()
    override fun update(u: Uniforms, dt: Float) {
        val goal = TINT.getValue(sample)
        for (i in 0..2) tint[i] = near(tint[i], goal[i], 3f, dt)
        u.camera(Camera(1f, 0.02f, 0f, 0.325f))
        slosh.step(u, dt)
        u["level"] = 0.08f
        u["mark"] = -2f
        u["clear"] = 1f
        u["tint"] = tint
        u["blond"] = 0.6f
        light.set(u, dt)
    }
    private companion object {
        /** What each drink takes out of the light: cloudy lemon, dark cocoa, amber tea */
        val TINT = mapOf(
            Sample.SOUR to floatArrayOf(0.12f, 0.2f, 0.95f),
            Sample.BITTER to floatArrayOf(1.7f, 3f, 5.5f),
            Sample.DRYING to floatArrayOf(0.35f, 1.5f, 4.2f)
        )
    }
}

/** This shot turning into the next one, as a glass. [at] goes from 0 to 1. */
class CompareGlassScene(private val lever: Lever, private val from: Float, private val to: Float, private val slosh: Slosh) : Scene(GLASS) {
    @Volatile var at = 0f
    val turn = Turn(spin = 0.25f, drag = 2f)
    private val light = Light()
    private var shown = 0f
    override fun update(u: Uniforms, dt: Float) {
        shown = near(shown, at, 9f, dt)
        fun mix(a: Float, b: Float) = a + (b - a) * shown

        // Larger than the real difference, or a few grams would be hard to see.
        fun height(grams: Float) = max(-0.45f, 0.16f - 1.7f * (1 - grams / max(from, to)))
        u.camera(Camera(1.05f, 0.02f, 0f, 0.325f))
        slosh.step(u, dt)
        u["level"] = height(mix(from, to))
        u["mark"] = if (from != to) height(to) else -2f
        u["heat"] = when (lever) {
            Lever.HOTTER -> mix(0.3f, 1f)
            Lever.COOLER -> mix(1f, 0.3f)
            Lever.WATER -> 0f
            else -> 0.5f
        }
        u["clear"] = if (lever == Lever.WATER) 1f else 0f
        u["tint"] = TINT
        u["spin"] = turn.step(dt)
        u["blond"] = 0.6f
        light.set(u, dt)
    }
    private companion object {
        val TINT = floatArrayOf(0.5f, 0.12f, 0.08f)
    }
}

private val NO_CLUMPS = FloatArray(36)

/** This grind turning into the next one, in the basket */
class CompareGrindScene(private val finer: Boolean) : Scene(BASKET, 0.8f, smooth = false) {
    @Volatile var at = 0f
    val turn = Turn(spin = 0.25f, idle = 0.12f)
    private var shown = 0f
    override fun update(u: Uniforms, dt: Float) {
        shown = near(shown, at, 9f, dt)
        u.set("view", turn.step(dt), 0.8f)
        u["fine"] = 0.42f + ((if (finer) 0.95f else 0f) - 0.42f) * shown
        u["clumps"] = NO_CLUMPS
    }
}

/** Clumps to stir out with needles, and then a tamper. Touches come from the main thread. */
class BasketScene : Scene(BASKET, 0.8f, smooth = false) {
    private class Clump(val x: Float, val z: Float, var size: Float)
    private var clumps = scatter()
    private val flat = FloatArray(COUNT * 3)
    private var toolX = 0f
    private var toolZ = 0f
    private var goalX = 0f
    private var goalZ = 0f
    private var needle = 0.35f
    private var press = 0f

    @Volatile var holding = false

    @Volatile private var tamping = false

    /** Called on the graphics thread when the tamper is up again */
    @Volatile var onTamped: () -> Unit = {}

    private fun scatter() = List(COUNT) { i ->
        val a = i * 2.4f + Random.nextFloat()
        val r = 0.8f * sqrt((i + 0.5f) / COUNT)
        Clump(r * cos(a), r * sin(a), 0.16f + Random.nextFloat() * 0.16f)
    }

    /**
     * Moves the needles to a point of the view and returns how many clumps are left.
     * The camera is the one in basket.frag.
     */
    @Synchronized fun stir(px: Float, py: Float, width: Float, height: Float): Int {
        val sx = (px / width * 2 - 1) * (width / height)
        val sy = 1 - py / height * 2
        val sin = sin(PITCH)
        val cos = cos(PITCH)
        val far = -4.2f * sin / (sy * cos - 2.9f * sin)
        var x = sx * far
        var z = -4.2f * cos + (sy * sin + 2.9f * cos) * far
        val r = hypot(x, z)
        if (r > 0.88f) {
            x = x / r * 0.88f
            z = z / r * 0.88f
        }
        val moved = hypot(x - goalX, z - goalZ)
        goalX = x
        goalZ = z
        if (holding) {
            for (c in clumps) {
                val near = Math.exp(-((c.x - x) * (c.x - x) + (c.z - z) * (c.z - z)) / 0.05).toFloat()
                c.size = max(0f, c.size - near * moved * 0.55f)
                if (c.size < 0.035f) c.size = 0f
            }
        }
        return clumps.count { it.size > 0 }
    }

    @Synchronized fun tamp() {
        for (c in clumps) c.size = 0f
        tamping = true
    }

    @Synchronized fun again() {
        clumps = scatter()
        press = 0f
        tamping = false
    }

    @Synchronized override fun update(u: Uniforms, dt: Float) {
        toolX = near(toolX, goalX, 14f, dt)
        toolZ = near(toolZ, goalZ, 14f, dt)
        needle = near(
            needle,
            if (tamping) {
                0f
            } else if (holding) {
                1f
            } else {
                0.35f
            },
            14f,
            dt
        )
        if (tamping && press < 1) {
            press = if (Motion.calm) 1f else min(1f, press + dt / 1.8f)
            if (press == 1f) onTamped()
        }
        clumps.forEachIndexed { i, c ->
            flat[i * 3] = c.x
            flat[i * 3 + 1] = c.z
            flat[i * 3 + 2] = c.size
        }
        u.set("view", 0f, PITCH)
        u.set("tool", toolX, toolZ)
        u["fine"] = 0.65f
        u["needle"] = needle
        u["press"] = press
        u["clumps"] = flat
    }
    companion object {
        const val COUNT = 12
        private const val PITCH = 0.95f
    }
}

/** A picture with one number to play with */
class SliderScene(source: Source, private val name: String, @Volatile var value: Float, val opaque: Boolean = false) :
    Scene(source, smooth = false) {
    override fun update(u: Uniforms, dt: Float) {
        u[name] = value
    }
}

class BeanScene : Scene(BEAN, smooth = false) {
    @Volatile var roast = 0.5f
    val turn = Turn(yaw = -0.5f, spin = 0.35f, idle = 0.35f, drag = 1.2f).apply { pitch = 0.5f }
    override fun update(u: Uniforms, dt: Float) {
        u["roast"] = roast
        u.set("turn", turn.step(dt) % (2 * PI.toFloat()), turn.pitch)
    }
}

/** Crema drifting behind the app */
class BackgroundScene : Scene(BACKGROUND, 0.35f) {
    private var day = -1f
    private val base = FloatArray(3)
    private val warm = FloatArray(3)
    override fun update(u: Uniforms, dt: Float) {
        val goal = if (Light.dark) 0f else 1f
        day = if (day < 0) goal else near(day, goal, 5f, dt)
        for (i in 0..2) {
            base[i] = NIGHT[i] + (DAY[i] - NIGHT[i]) * day
            warm[i] = NIGHT_WARM[i] + (DAY_WARM[i] - NIGHT_WARM[i]) * day
        }
        u["base"] = base
        u["warm"] = warm
    }
    private companion object {
        val NIGHT = floatArrayOf(0.118f, 0.086f, 0.067f)
        val DAY = floatArrayOf(0.933f, 0.949f, 0.945f)
        val NIGHT_WARM = floatArrayOf(0.17f, 0.125f, 0.085f)
        val DAY_WARM = floatArrayOf(0.82f, 0.9f, 0.9f)
    }
}
