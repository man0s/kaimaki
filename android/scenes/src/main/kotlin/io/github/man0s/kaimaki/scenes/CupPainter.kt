package io.github.man0s.kaimaki.scenes

import android.opengl.GLES30.GL_BLEND
import android.opengl.GLES30.GL_CLAMP_TO_EDGE
import android.opengl.GLES30.GL_COLOR_ATTACHMENT0
import android.opengl.GLES30.GL_FRAMEBUFFER
import android.opengl.GLES30.GL_LINEAR
import android.opengl.GLES30.GL_RGBA16F
import android.opengl.GLES30.GL_TEXTURE0
import android.opengl.GLES30.GL_TEXTURE_2D
import android.opengl.GLES30.GL_TEXTURE_MAG_FILTER
import android.opengl.GLES30.GL_TEXTURE_MIN_FILTER
import android.opengl.GLES30.GL_TEXTURE_WRAP_S
import android.opengl.GLES30.GL_TEXTURE_WRAP_T
import android.opengl.GLES30.GL_TRIANGLES
import android.opengl.GLES30.glActiveTexture
import android.opengl.GLES30.glBindFramebuffer
import android.opengl.GLES30.glBindTexture
import android.opengl.GLES30.glDeleteFramebuffers
import android.opengl.GLES30.glDeleteTextures
import android.opengl.GLES30.glDisable
import android.opengl.GLES30.glDrawArrays
import android.opengl.GLES30.glFramebufferTexture2D
import android.opengl.GLES30.glGenFramebuffers
import android.opengl.GLES30.glGenTextures
import android.opengl.GLES30.glTexParameteri
import android.opengl.GLES30.glTexStorage2D
import android.opengl.GLES30.glUniform1f
import android.opengl.GLES30.glUniform1i
import android.opengl.GLES30.glUniform2f
import android.opengl.GLES30.glUseProgram
import android.opengl.GLES30.glViewport
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private const val SIM = 144
private const val INK = 640
private const val PRESSURE_STEPS = 18

private const val NOISE = """
float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + 1.0), f.x), f.y); }
float fbm(vec2 p) { float v = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { v += a * noise(p); p = mat2(1.6, 1.2, -1.2, 1.6) * p; a *= 0.5; } return v; }
"""

// The same steps as src/gl/fluid.ts. Ink: x is milk, y is how dark the crema is.
private val FILL = Source("fluid.fill") {
    """$NOISE uniform float seed;
void main() { vec2 p = uv * 3.0 + seed; vec2 q = vec2(fbm(p), fbm(p + 4.0)); color = vec4(0, smoothstep(0.3, 0.7, fbm(p + 3.5 * q)), 0, 1); }"""
}
private val CLEAR = Source("fluid.clear") { "void main() { color = vec4(0); }" }
private val PUSH = Source("fluid.push") {
    """uniform sampler2D a; uniform vec2 at, force; uniform float size;
void main() { vec2 d = uv - at; color = texture(a, uv) + vec4(force * exp(-dot(d, d) / size), 0, 0); }"""
}

// A drop moves everything around it outward without squeezing it, the way ink does in paper marbling.
private val DROP = Source("fluid.drop") {
    """uniform sampler2D a; uniform vec2 at; uniform float size;
void main() { vec2 d = uv - at; float l = dot(d, d), r = size * size;
  vec4 moved = texture(a, at + d * sqrt(max(0.0, 1.0 - r / max(l, 1e-6))));
  color = mix(vec4(1, 0, 0, 1), moved, smoothstep(r * 0.8, r * 1.1, l)); }"""
}
private val MOVE = Source("fluid.move") {
    """float inCup(vec2 p) { return 1.0 - smoothstep(0.46, 0.495, length(p - 0.5)); }
uniform sampler2D a, b; uniform float dt, keep, wall;
void main() { vec4 c = texture(a, uv - dt * texture(b, uv).xy) * keep; color = c * mix(1.0, inCup(uv), wall); }"""
}
private val SPREAD = Source("fluid.spread") {
    """uniform sampler2D b; uniform float px;
void main() { color = vec4(0.5 * (texture(b, uv + vec2(px, 0)).x - texture(b, uv - vec2(px, 0)).x + texture(b, uv + vec2(0, px)).y - texture(b, uv - vec2(0, px)).y), 0, 0, 1); }"""
}
private val PRESS = Source("fluid.press") {
    """uniform sampler2D a, b; uniform float px;
void main() { color = vec4((texture(a, uv + vec2(px, 0)).x + texture(a, uv - vec2(px, 0)).x + texture(a, uv + vec2(0, px)).x + texture(a, uv - vec2(0, px)).x - texture(b, uv).x) * 0.25, 0, 0, 1); }"""
}
private val SETTLE = Source("fluid.settle") {
    """uniform sampler2D a, b; uniform float px;
void main() { color = texture(b, uv) - 0.5 * vec4(texture(a, uv + vec2(px, 0)).x - texture(a, uv - vec2(px, 0)).x, texture(a, uv + vec2(0, px)).x - texture(a, uv - vec2(0, px)).x, 0, 0); }"""
}
private val LOOK = Source("fluid.look") {
    """$NOISE uniform sampler2D a; uniform float px;
void main() {
  vec4 c = texture(a, uv);
  float height = c.x + 0.35 * c.y;
  vec4 r = texture(a, uv + vec2(px, 0)), t = texture(a, uv + vec2(0, px));
  vec2 slope = vec2(r.x + 0.35 * r.y, t.x + 0.35 * t.y) - height;
  vec3 crema = mix(vec3(0.87, 0.62, 0.34), vec3(0.42, 0.21, 0.09), smoothstep(0.05, 0.95, c.y));
  crema *= 0.94 + 0.10 * noise(uv * 240.0);
  vec3 k = mix(crema, vec3(0.985, 0.955, 0.90), smoothstep(0.25, 0.7, c.x));
  k += dot(slope, vec2(-0.7, 0.8)) * 0.9;
  float l = length(uv - 0.5) * 2.0;
  k *= 1.0 - 0.45 * smoothstep(0.78, 1.0, l);
  k += 0.10 * exp(-dot(uv - vec2(0.33, 0.72), uv - vec2(0.33, 0.72)) * 26.0);
  float edge = 1.0 - smoothstep(0.985, 1.0, l);
  color = vec4(k * edge, edge);
}"""
}
private val STEPS = listOf(FILL, CLEAR, PUSH, DROP, MOVE, SPREAD, PRESS, SETTLE, LOOK)

/** A cup of crema that behaves like a liquid. */
class CupPainter : Painter() {
    private class Layer(val size: Int) {
        val texture = IntArray(1)
        val buffer = IntArray(1)
        init {
            glGenTextures(1, texture, 0)
            glBindTexture(GL_TEXTURE_2D, texture[0])
            glTexStorage2D(GL_TEXTURE_2D, 1, GL_RGBA16F, size, size)
            for ((key, value) in listOf(
                GL_TEXTURE_MIN_FILTER to GL_LINEAR,
                GL_TEXTURE_MAG_FILTER to GL_LINEAR,
                GL_TEXTURE_WRAP_S to GL_CLAMP_TO_EDGE,
                GL_TEXTURE_WRAP_T to GL_CLAMP_TO_EDGE
            )) {
                glTexParameteri(GL_TEXTURE_2D, key, value)
            }
            glGenFramebuffers(1, buffer, 0)
            glBindFramebuffer(GL_FRAMEBUFFER, buffer[0])
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture[0], 0)
        }
        fun delete() {
            glDeleteTextures(1, texture, 0)
            glDeleteFramebuffers(1, buffer, 0)
        }
    }
    private class Pair(size: Int) {
        var now = Layer(size)
        var next = Layer(size)
        fun swap() {
            now = next.also { next = now }
        }
        fun delete() {
            now.delete()
            next.delete()
        }
    }
    private class Liquid {
        val velocity = Pair(SIM)
        val pressure = Pair(SIM)
        val divergence = Layer(SIM)
        val ink = Pair(INK)
        fun delete() {
            velocity.delete()
            pressure.delete()
            divergence.delete()
            ink.delete()
        }
    }
    private var liquid: Liquid? = null
    private val todo = ConcurrentLinkedQueue<Liquid.() -> Unit>()

    @Volatile private var pouring: FloatArray? = null
    private var width = 0
    private var height = 0

    fun push(x: Float, y: Float, fx: Float, fy: Float) {
        todo += { stir(x, y, fx, fy) }
    }

    /** Milk runs in here, or stops with null */
    fun pourAt(x: Float, y: Float) {
        pouring = floatArrayOf(x, y)
    }
    fun stopPouring() {
        pouring = null
    }
    fun reset() {
        todo += { fill() }
    }

    private inline fun run(source: Source, to: Layer?, a: Layer? = null, b: Layer? = null, set: Program.() -> Unit = {}) {
        val program = Engine.program(source)!!
        glBindFramebuffer(GL_FRAMEBUFFER, to?.buffer?.get(0) ?: 0)
        glViewport(0, 0, to?.size ?: width, to?.size ?: height)
        glUseProgram(program.id)
        for ((unit, name, layer) in arrayOf(Triple(0, "a", a), Triple(1, "b", b))) {
            if (layer != null) {
                glActiveTexture(GL_TEXTURE0 + unit)
                glBindTexture(GL_TEXTURE_2D, layer.texture[0])
                glUniform1i(program.place(name), unit)
            }
        }
        program.set()
        glDrawArrays(GL_TRIANGLES, 0, 3)
    }
    private fun Program.set(name: String, value: Float) = glUniform1f(place(name), value)
    private fun Program.set(name: String, x: Float, y: Float) = glUniform2f(place(name), x, y)

    private fun Liquid.stir(x: Float, y: Float, fx: Float, fy: Float) {
        run(PUSH, velocity.next, velocity.now) {
            set("at", x, y)
            set("force", fx, fy)
            set("size", 0.0035f)
        }
        velocity.swap()
    }
    private fun Liquid.fill() {
        run(FILL, ink.now) { set("seed", Random.nextFloat() * 50) }
        run(CLEAR, velocity.now)
        run(CLEAR, pressure.now)
        // Half a turn of the spoon, so the first look is already moving.
        for (i in 0..5) {
            val a = i / 6f * 2 * PI.toFloat()
            stir(0.5f + 0.24f * cos(a), 0.5f + 0.24f * sin(a), -0.35f * sin(a), 0.35f * cos(a))
        }
    }
    private fun Liquid.step(dt: Float) {
        val px = 1f / SIM
        run(MOVE, velocity.next, velocity.now, velocity.now) {
            set("dt", dt)
            set("keep", exp(-0.7f * dt))
            set("wall", 1f)
        }
        velocity.swap()
        run(SPREAD, divergence, b = velocity.now) { set("px", px) }
        repeat(PRESSURE_STEPS) {
            run(PRESS, pressure.next, pressure.now, divergence) { set("px", px) }
            pressure.swap()
        }
        run(SETTLE, velocity.next, pressure.now, velocity.now) { set("px", px) }
        velocity.swap()
        run(MOVE, ink.next, ink.now, velocity.now) {
            set("dt", dt)
            set("keep", 1f)
            set("wall", 0f)
        }
        ink.swap()
    }

    override fun draw(width: Int, height: Int, dt: Float): Boolean {
        if (STEPS.count { Engine.program(it) == null } > 0) return false
        this.width = width
        this.height = height
        glDisable(GL_BLEND)
        val cup = liquid ?: Liquid().also {
            liquid = it
            it.fill()
        }
        while (true) (todo.poll() ?: break)(cup)
        pouring?.let { (x, y) ->
            cup.run {
                run(DROP, ink.next, ink.now) {
                    set("at", x, y)
                    set("size", 0.026f)
                }
                ink.swap()
            }
        }
        cup.step(minOf(dt, 0.033f))
        run(LOOK, null, cup.ink.now) { set("px", 1.5f / INK) }
        return true
    }
    override fun lost() {
        liquid = null
    }
    override fun release() {
        liquid?.delete()
        liquid = null
    }
}
