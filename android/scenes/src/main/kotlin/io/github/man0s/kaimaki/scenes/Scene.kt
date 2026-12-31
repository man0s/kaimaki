package io.github.man0s.kaimaki.scenes

import android.opengl.GLES30.GL_BLEND
import android.opengl.GLES30.GL_COLOR_ATTACHMENT0
import android.opengl.GLES30.GL_FRAMEBUFFER
import android.opengl.GLES30.GL_NEAREST
import android.opengl.GLES30.GL_RGB10_A2
import android.opengl.GLES30.GL_TEXTURE0
import android.opengl.GLES30.GL_TEXTURE_2D
import android.opengl.GLES30.GL_TEXTURE_MAG_FILTER
import android.opengl.GLES30.GL_TEXTURE_MIN_FILTER
import android.opengl.GLES30.GL_TRIANGLES
import android.opengl.GLES30.glActiveTexture
import android.opengl.GLES30.glBindFramebuffer
import android.opengl.GLES30.glBindTexture
import android.opengl.GLES30.glDeleteFramebuffers
import android.opengl.GLES30.glDeleteTextures
import android.opengl.GLES30.glDisable
import android.opengl.GLES30.glDrawArrays
import android.opengl.GLES30.glFinish
import android.opengl.GLES30.glFramebufferTexture2D
import android.opengl.GLES30.glGenFramebuffers
import android.opengl.GLES30.glGenTextures
import android.opengl.GLES30.glTexParameteri
import android.opengl.GLES30.glTexStorage2D
import android.opengl.GLES30.glUniform1f
import android.opengl.GLES30.glUniform1i
import android.opengl.GLES30.glUniform2f
import android.opengl.GLES30.glUniform2fv
import android.opengl.GLES30.glUniform3fv
import android.opengl.GLES30.glUseProgram
import android.opengl.GLES30.glViewport
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/** Named numbers for a shader. The arrays are reused, so a running scene makes no garbage. */
class Uniforms {
    private val values = LinkedHashMap<String, FloatArray>()
    private fun at(name: String, size: Int) = values[name]?.takeIf { it.size == size } ?: FloatArray(size).also { values[name] = it }

    operator fun set(name: String, value: Float) {
        at(name, 1)[0] = value
    }
    fun set(name: String, x: Float, y: Float) = at(name, 2).let {
        it[0] = x
        it[1] = y
    }

    /** A vec3, or an array of them */
    operator fun set(name: String, value: FloatArray) {
        value.copyInto(at(name, value.size))
    }

    fun send(program: Program) {
        glUseProgram(program.id)
        for ((name, value) in values) {
            val place = program.place(name)
            if (place >= 0) {
                when (value.size) {
                    1 -> glUniform1f(place, value[0])
                    2 -> glUniform2fv(place, 1, value, 0)
                    else -> glUniform3fv(place, value.size / 3, value, 0)
                }
            }
        }
    }

    private var before = FloatArray(0)

    /** True when a number is different from the last time something moved */
    fun moved(): Boolean {
        val count = values.values.sumOf { it.size }
        var moved = count != before.size
        if (moved) before = FloatArray(count)
        if (!moved) {
            var i = 0
            for (value in values.values) for (v in value) if (abs(v - before[i++]) > 0.002f) moved = true
        }
        if (moved) {
            var i = 0
            for (value in values.values) for (v in value) before[i++] = v
        }
        return moved
    }
}

/** Moves towards a goal, quickly at first. The same at any frame rate. */
fun near(value: Float, goal: Float, speed: Float, dt: Float) = value + (goal - value) * (1 - exp(-speed * dt))

/**
 * Finds the resolution that this device can draw smoothly. Now and then a frame is timed until the graphics chip is done with it.
 * The speed of the frames says nothing: a chip that falls behind just drops some of them.
 * A fast phone gets every pixel of its display, a slow one fewer. While coffee runs a frame costs more, and then it can be fewer too.
 */
private class Pace(private val key: String) {
    @Volatile var scale = learned[key] ?: 1f
        private set
    private var known = learned.containsKey(key)
    private val costs = FloatArray(5)
    private var count = 0
    private var frames = 0

    /**
     * Draws a frame.
     * @return true when the size has to change
     */
    inline fun measure(most: Float, draw: () -> Unit): Boolean {
        // The first frames include start-up. After that they are timed in a row until the speed is known, and then rarely.
        if (++frames < 5 || (known && frames % 12 != 0)) {
            draw()
            return false
        }
        glFinish()
        val from = System.nanoTime()
        draw()
        glFinish()
        costs[count++] = (System.nanoTime() - from) / 1e6f
        if (count < costs.size) return false
        count = 0
        costs.sort()
        return fit(costs[costs.size / 2].coerceAtLeast(0.01f), most)
    }

    /** @param cost Milliseconds for a frame at this size */
    private fun fit(cost: Float, most: Float): Boolean {
        val best = (scale * sqrt(GOAL / cost)).coerceIn(0.5f, most)
        // Every change is a small jump in the picture, so there has to be a reason for it.
        if (known && cost < LIMIT && best < scale * 1.35f) return false
        if (!known) learned[key] = best
        known = true
        val changed = abs(best / scale - 1) > 0.05f
        scale = best
        frames = 0
        return changed
    }

    private companion object {
        /** Milliseconds for a frame. There are 16, and the rest of the screen needs some of them. */
        const val GOAL = 6f
        const val LIMIT = 8.5f

        /** What was found, so that a scene is sharp at once the next time */
        val learned = ConcurrentHashMap<String, Float>()
    }
}

/**
 * A picture made by one fragment shader.
 * @property still The user prefers no motion: time stands still
 */
abstract class Scene(private val source: Source, override val quality: Float = 1f, smooth: Boolean = quality > 0.5f) : Painter() {
    private val uniforms = Uniforms()
    private val pace = Pace(source.key)
    private val smoother = if (smooth) Smoother() else null
    private var time = 0f
    private var still = 0f
    private var skipped = 0f
    private var lastWidth = 0

    /** More than 1 on a fast device, less on a slow one */
    override val scale get() = pace.scale

    /** Asks the view for another number of pixels */
    @Volatile var onPace: (() -> Unit)? = null

    /** Sets everything that can change */
    protected abstract fun update(u: Uniforms, dt: Float)

    final override fun draw(width: Int, height: Int, dt: Float): Boolean {
        val program = Engine.program(source) ?: return false
        if (smoother?.ready() == false) return false
        if (!Motion.calm) time += dt
        update(uniforms, dt)
        // When only steam and light still move, half the frames are enough. That saves battery.
        if (uniforms.moved() || width != lastWidth) still = 0f else still += dt
        lastWidth = width
        skipped += dt
        if (still > 2 && skipped < 0.03f) return false
        skipped = 0f
        glDisable(GL_BLEND)
        if (smoother == null) {
            // Small or blurred: it costs next to nothing, and more pixels would not show.
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
            glViewport(0, 0, width, height)
            shade(program, width, height, 0f, 0f, 0f)
            return true
        }
        val resize = pace.measure(most) {
            smoother.draw(width, height, still) { x, y, seed -> shade(program, width, height, x, y, seed) }
        }
        if (resize) onPace?.invoke()
        return true
    }
    private fun shade(program: Program, width: Int, height: Int, x: Float, y: Float, seed: Float) {
        uniforms.send(program)
        glUniform2f(program.place("res"), width.toFloat(), height.toFloat())
        glUniform2f(program.place("jitter"), x, y)
        glUniform1f(program.place("time"), time)
        glUniform1f(program.place("seed"), seed)
        glDrawArrays(GL_TRIANGLES, 0, 3)
    }
    override fun lost() {
        smoother?.lost()
    }
    override fun release() {
        smoother?.release()
    }
}

/** Set from the system: true when the user turned animations off */
object Motion {
    @Volatile var calm = false
}

private val BLEND = Source("blend") {
    """
uniform sampler2D texNow, texBefore;
uniform float part;
void main() {
  ivec2 at = ivec2(gl_FragCoord.xy), end = textureSize(texNow, 0) - 1;
  vec3 now = texelFetch(texNow, at, 0).rgb, mean = vec3(0), square = vec3(0);
  for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
    vec3 c = texelFetch(texNow, clamp(at + ivec2(x, y), ivec2(0), end), 0).rgb;
    mean += c; square += c * c;
  }
  mean /= 9.0;
  // Anything the pixels around it cannot explain has moved, and must not leave a trail.
  vec3 spread = sqrt(max(square / 9.0 - mean * mean, 0.0)) * 1.25 + 0.004;
  vec3 before = clamp(texelFetch(texBefore, at, 0).rgb, mean - spread, mean + spread);
  color = vec4(mix(before, now, part), 1);
}"""
}
private val SHOW = Source("show") {
    """
uniform sampler2D texNow;
float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
void main() {
  ivec2 at = ivec2(gl_FragCoord.xy), end = textureSize(texNow, 0) - 1;
  vec3 c = texelFetch(texNow, at, 0).rgb;
  vec3 around = texelFetch(texNow, min(at + ivec2(1, 0), end), 0).rgb + texelFetch(texNow, max(at - ivec2(1, 0), ivec2(0)), 0).rgb
    + texelFetch(texNow, min(at + ivec2(0, 1), end), 0).rgb + texelFetch(texNow, max(at - ivec2(0, 1), ivec2(0)), 0).rgb;
  // A little crisper, and a trace of grain against bands in dark areas
  color = vec4(clamp(c + (c - around * 0.25) * 0.35, 0.0, 1.0) + (hash(gl_FragCoord.xy) - 0.5) / 200.0, 1);
}"""
}

/**
 * Each frame looks at a slightly different spot inside every pixel, and the frames are averaged.
 * The longer nothing moves, the more of them, until even the finest grain is gone.
 * That gives smooth edges and soft reflections for the price of one simple extra pass.
 */
private class Smoother {
    private val textures = IntArray(3)
    private val buffers = IntArray(3)
    private var width = 0
    private var height = 0
    private var frame = 0
    private var fresh = true

    fun ready(): Boolean {
        val blend = Engine.program(BLEND)
        return Engine.program(SHOW) != null && blend != null
    }

    private fun resize(w: Int, h: Int) {
        release()
        width = w
        height = h
        fresh = true
        glGenTextures(3, textures, 0)
        glGenFramebuffers(3, buffers, 0)
        for (i in 0..2) {
            glBindTexture(GL_TEXTURE_2D, textures[i])
            glTexStorage2D(GL_TEXTURE_2D, 1, GL_RGB10_A2, w, h)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST)
            glBindFramebuffer(GL_FRAMEBUFFER, buffers[i])
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, textures[i], 0)
        }
    }
    private fun use(unit: Int, layer: Int) {
        glActiveTexture(GL_TEXTURE0 + unit)
        glBindTexture(GL_TEXTURE_2D, textures[layer])
    }

    inline fun draw(w: Int, h: Int, still: Float, shade: (Float, Float, Float) -> Unit) {
        val blend = Engine.program(BLEND)!!
        val show = Engine.program(SHOW)!!
        glActiveTexture(GL_TEXTURE0)
        if (w != width || h != height) resize(w, h)
        frame++
        val spot = frame % 8 + 1
        val to = 1 + frame % 2
        glViewport(0, 0, w, h)

        glBindFramebuffer(GL_FRAMEBUFFER, buffers[0])
        shade(halton(spot, 2) / w, halton(spot, 3) / h, (frame % 64).toFloat())

        glBindFramebuffer(GL_FRAMEBUFFER, buffers[to])
        use(0, 0)
        use(1, 3 - to)
        glUseProgram(blend.id)
        glUniform1i(blend.place("texNow"), 0)
        glUniform1i(blend.place("texBefore"), 1)
        glUniform1f(blend.place("part"), if (fresh) 1f else (0.12f - still * 0.05f).coerceAtLeast(0.04f))
        glDrawArrays(GL_TRIANGLES, 0, 3)

        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        use(0, to)
        glUseProgram(show.id)
        glUniform1i(show.place("texNow"), 0)
        glDrawArrays(GL_TRIANGLES, 0, 3)
        fresh = false
    }
    fun lost() {
        width = 0
        textures.fill(0)
        buffers.fill(0)
    }
    fun release() {
        if (width == 0) return
        glDeleteTextures(3, textures, 0)
        glDeleteFramebuffers(3, buffers, 0)
        lost()
    }
}

/** A spot between -0.5 and 0.5. Following ones fill the space evenly. */
private fun halton(index: Int, base: Int): Float {
    var n = index
    var f = 1f
    var r = 0f
    while (n > 0) {
        f /= base
        r += f * (n % base)
        n /= base
    }
    return r - 0.5f
}
