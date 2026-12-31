package io.github.man0s.kaimaki.scenes

import android.content.Context
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.min
import kotlin.math.roundToInt

/** Shows a [Painter]. It draws only while it is on screen, and appears with a short fade when the first frame is there. */
private class SceneView(context: Context, private val painter: Painter, opaque: Boolean) :
    TextureView(context),
    TextureView.SurfaceTextureListener {
    private var screen: Engine.Screen? = null
    private var inside = true
    private var covered = false

    init {
        isOpaque = opaque
        alpha = 0f
        surfaceTextureListener = this
        (painter as? Scene)?.onPace = { post { surfaceTexture?.let { resize(it, width, height) } } }
    }

    /** Starts at two pixels per dp. The scene then asks for more or fewer. More than the display has would be wasted. */
    private fun resize(texture: SurfaceTexture, width: Int, height: Int) {
        val density = resources.displayMetrics.density
        val usual = min(density, 2f) / density * painter.quality
        painter.most = min(1f, 3f / density) / usual
        val scale = usual * painter.scale.coerceAtMost(painter.most)
        texture.setDefaultBufferSize((width * scale).roundToInt().coerceAtLeast(2), (height * scale).roundToInt().coerceAtLeast(2))
    }
    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        resize(texture, width, height)
        screen = Engine.open(texture, painter) { post { animate().alpha(1f).setDuration(350) } }
        update()
    }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = resize(texture, width, height)
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        screen?.let(Engine::close)
        screen = null
        alpha = 0f
        return false // the graphics thread lets go of it when it is done
    }
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {}
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        update()
    }
    fun setInside(value: Boolean) {
        if (inside == value) return
        inside = value
        update()
    }
    fun setCovered(value: Boolean) {
        if (covered == value) return
        covered = value
        update()
    }
    private fun update() {
        screen?.let { Engine.show(it, inside && !covered && windowVisibility == VISIBLE) }
    }
}

/**
 * @param opaque False when the shader leaves parts of the picture empty
 * @param covered Something is in front of all of it, so it does not have to move
 */
@Composable
fun SceneCanvas(painter: Painter, modifier: Modifier = Modifier, opaque: Boolean = true, covered: Boolean = false) {
    val view = remember { arrayOfNulls<SceneView>(1) }
    AndroidView(
        factory = { SceneView(it, painter, opaque) },
        modifier = modifier.onGloballyPositioned { place ->
            view[0]?.setInside(place.boundsInWindow() != Rect.Zero && !place.boundsInWindow().isEmpty)
        },
        update = {
            view[0] = it
            it.setCovered(covered)
        }
    )
}
