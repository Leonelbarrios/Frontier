package com.example.game.render

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLSurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

class FrontlineGLView(
    context: Context,
    val renderer: FrontlineGLRenderer
) : GLSurfaceView(context) {
    private var baseWidth = 0
    private var baseHeight = 0
    private var lastAppliedW = -1
    private var lastAppliedH = -1
    private var pendingScale = 1.0f

    init {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val reqGlEs = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x00020000
        val useEs3 = reqGlEs >= 0x00030000
        renderer.eglRequestedEs3 = useEs3
        setEGLContextClientVersion(if (useEs3) 3 else 2)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && (w != lastAppliedW || h != lastAppliedH)) {
            if (w >= h || baseWidth == 0) {
                baseWidth = w
                baseHeight = h
                if (pendingScale < 0.99f) {
                    applyDynamicScale(pendingScale)
                }
            }
        }
    }

    fun applyDynamicScale(scale: Float) {
        val s = scale.coerceIn(0.45f, 1.0f)
        pendingScale = s
        if (baseWidth <= 0 || baseHeight <= 0) return
        val tw = (baseWidth * s).toInt().coerceAtLeast(320)
        val th = (baseHeight * s).toInt().coerceAtLeast(240)
        if (tw == lastAppliedW && th == lastAppliedH) return
        lastAppliedW = tw
        lastAppliedH = th
        post {
            try {
                holder.setFixedSize(tw, th)
            } catch (_: Throwable) {
            }
        }
    }
}

@Composable
fun FrontlineViewport3D(
    glView: FrontlineGLView,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}
