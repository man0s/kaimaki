package io.github.man0s.kaimaki.scenes

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES30.GL_FRAGMENT_SHADER
import android.opengl.GLES30.GL_LINK_STATUS
import android.opengl.GLES30.GL_VERTEX_SHADER
import android.opengl.GLES30.glAttachShader
import android.opengl.GLES30.glCompileShader
import android.opengl.GLES30.glCreateProgram
import android.opengl.GLES30.glCreateShader
import android.opengl.GLES30.glDeleteShader
import android.opengl.GLES30.glFinish
import android.opengl.GLES30.glGetError
import android.opengl.GLES30.glGetProgramInfoLog
import android.opengl.GLES30.glGetProgramiv
import android.opengl.GLES30.glGetUniformLocation
import android.opengl.GLES30.glLinkProgram
import android.opengl.GLES30.glShaderSource
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import android.view.Choreographer
import java.util.concurrent.CopyOnWriteArraySet

private const val TAG = "Kaimaki"

/** Draws a view. Everything here runs on the graphics thread. */
abstract class Painter {
    /** Part of the pixels to draw, 0.1 to 1. The rest is scaled up. */
    open val quality get() = 1f

    /** More than 1 on a fast device, less on a slow one */
    open val scale get() = 1f

    /** The largest [scale] that this display can show */
    @Volatile var most = 1f

    /** Draws one frame, or returns false to leave the picture as it is. */
    abstract fun draw(width: Int, height: Int, dt: Float): Boolean

    /** The graphics context is gone, and everything made with it. */
    open fun lost() {}
    open fun release() {}
}

/** A linked shader program. It knows where its uniforms are. */
class Program(val id: Int) {
    private val places = HashMap<String, Int>()
    fun place(name: String) = places.getOrPut(name) { glGetUniformLocation(id, name) }
}

/**
 * One graphics thread and one context for all scenes, so a program is built once and textures never cross contexts.
 * Programs are built on a second thread. The first frame waits for its program, but nothing on screen ever does.
 */
object Engine {
    private val display by lazy {
        EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY).also { EGL14.eglInitialize(it, IntArray(2), 0, IntArray(2), 1) }
    }
    private val config: EGLConfig by lazy {
        val found = arrayOfNulls<EGLConfig>(1)
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE
        )
        EGL14.eglChooseConfig(display, wanted, 0, found, 0, 1, IntArray(1), 0)
        checkNotNull(found[0]) { "No OpenGL ES 3" }
    }

    private class Worker(name: String, priority: Int) {
        val handler = Handler(HandlerThread(name, priority).apply { start() }.looper)
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var idle: EGLSurface = EGL14.EGL_NO_SURFACE

        fun open(share: EGLContext) {
            context = EGL14.eglCreateContext(display, config, share, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            check(context != EGL14.EGL_NO_CONTEXT) { "No context: ${EGL14.eglGetError()}" }
            idle = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            EGL14.eglMakeCurrent(display, idle, idle, context)
        }
        fun close() {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, idle)
            EGL14.eglDestroyContext(display, context)
        }
    }
    private val drawing by lazy { Worker("Scenes", Process.THREAD_PRIORITY_DISPLAY) }
    private val building by lazy { Worker("Shaders", Process.THREAD_PRIORITY_DEFAULT) }

    /** False on a device that cannot draw the scenes. The app works without them. */
    @Volatile private var works = true
    private var open = false
    private lateinit var assets: Context
    private val screens = ArrayList<Screen>()
    private val programs = HashMap<String, Program?>()
    private var generation = 0

    fun init(context: Context) {
        assets = context.applicationContext
    }
    private fun post(work: () -> Unit) = drawing.handler.post {
        if (works) {
            try {
                if (!open) {
                    drawing.open(EGL14.EGL_NO_CONTEXT)
                    open = true
                    val share = drawing.context
                    building.handler.post { building.open(share) }
                }
                work()
            } catch (e: RuntimeException) {
                Log.e(TAG, "The scenes cannot be drawn", e)
                works = false
            }
        }
    }

    /** The files in src/gl, one after the other */
    fun read(vararg files: String) = files.joinToString("") { name -> assets.assets.open(name).bufferedReader().use { it.readText() } }

    private val built = CopyOnWriteArraySet<String>()

    /** True when a scene can appear at once, or never will. Ask from any thread. */
    fun isReady(source: Source) = !works || source.key in built

    /** Builds programs before they are needed, one at a time, when there is nothing else to do. */
    fun prepare(sources: List<Source>) = post { sources.forEach { program(it) } }

    /** The program, or null while it is still being built. Graphics thread only. */
    fun program(source: Source): Program? {
        if (source.key in programs) return programs[source.key]
        programs[source.key] = null
        val from = generation
        building.handler.post {
            val id = build(source)
            drawing.handler.post {
                if (from == generation && id != 0) {
                    programs[source.key] = Program(id)
                    built += source.key
                }
            }
        }
        return null
    }

    private fun build(source: Source): Int {
        val program = glCreateProgram()
        for ((type, text) in listOf(GL_VERTEX_SHADER to VERTEX, GL_FRAGMENT_SHADER to HEAD + source.text())) {
            val shader = glCreateShader(type)
            glShaderSource(shader, text)
            glCompileShader(shader)
            glAttachShader(program, shader)
            glDeleteShader(shader)
        }
        glLinkProgram(program)
        val linked = IntArray(1)
        glGetProgramiv(program, GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            Log.e(TAG, "Shader ${source.key} failed: ${glGetProgramInfoLog(program)}${glGetError()}")
            return 0
        }
        glFinish() // the other thread may use it only after this one is done with it
        return program
    }

    /** One view that is being drawn */
    class Screen internal constructor(private val texture: SurfaceTexture, val painter: Painter, private val onFirst: () -> Unit) {
        internal var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        internal var visible = false
        internal var last = 0L
        private var width = 0
        private var height = 0
        private var shown = false
        private val size = IntArray(1)

        internal fun open() {
            surface = EGL14.eglCreateWindowSurface(display, config, texture, intArrayOf(EGL14.EGL_NONE), 0)
        }
        internal fun close() {
            painter.release()
            EGL14.eglMakeCurrent(display, drawing.idle, drawing.idle, drawing.context)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            surface = EGL14.EGL_NO_SURFACE
            texture.release()
        }

        /** False when the context was lost */
        internal fun frame(dt: Float): Boolean {
            if (surface == EGL14.EGL_NO_SURFACE) return true
            if (!EGL14.eglMakeCurrent(display, surface, surface, drawing.context)) return EGL14.eglGetError() != EGL14.EGL_CONTEXT_LOST
            EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, size, 0)
            width = size[0]
            EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, size, 0)
            height = size[0]
            if (width < 2 || height < 2) return true
            if (!painter.draw(width, height, dt)) return true
            if (!EGL14.eglSwapBuffers(display, surface)) return EGL14.eglGetError() != EGL14.EGL_CONTEXT_LOST
            if (!shown) {
                shown = true
                onFirst()
            }
            return true
        }
    }

    fun open(texture: SurfaceTexture, painter: Painter, onFirst: () -> Unit): Screen {
        val screen = Screen(texture, painter, onFirst)
        post {
            screen.open()
            screens += screen
        }
        return screen
    }
    fun close(screen: Screen) = drawing.handler.post {
        screens -= screen
        screen.close()
    }
    fun show(screen: Screen, visible: Boolean) = post {
        screen.visible = visible
        screen.last = 0
        if (visible) beat()
    }

    private var beating = false
    private val tick = Choreographer.FrameCallback(::frame)
    private fun beat() {
        if (beating) return
        beating = true
        Choreographer.getInstance().postFrameCallback(tick)
    }
    private fun frame(now: Long) {
        beating = false
        var lost = false
        for (screen in screens) {
            if (!screen.visible) continue
            beat()
            // Sixty times a second is smooth for coffee. A faster display only takes more battery.
            if (now - screen.last < 15_000_000) continue
            val dt = if (screen.last == 0L) 0f else ((now - screen.last) / 1e9f).coerceIn(0f, 0.05f)
            screen.last = now
            if (!screen.frame(dt)) lost = true
        }
        if (lost) recover()
    }

    /** The system can take the graphics away, for example after a long sleep. */
    private fun recover() {
        generation++
        programs.clear()
        for (screen in screens) {
            screen.painter.lost()
            EGL14.eglDestroySurface(display, screen.surface)
        }
        building.handler.post { building.close() }
        drawing.close()
        drawing.open(EGL14.EGL_NO_CONTEXT)
        val share = drawing.context
        building.handler.post { building.open(share) }
        for (screen in screens) screen.open()
    }
}

/** A fragment shader: its name, and where its text comes from */
class Source(val key: String, val text: () -> String) {
    constructor(vararg files: String) : this(files.joinToString("+"), { Engine.read(*files) })
}

internal const val VERTEX = """#version 300 es
uniform vec2 jitter;
out vec2 uv;
void main() { uv = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2.0; gl_Position = vec4(uv * 2.0 - 1.0, 0, 1); uv += jitter; }"""
internal const val HEAD = """#version 300 es
precision highp float;
precision highp int;
in vec2 uv;
out vec4 color;
"""
