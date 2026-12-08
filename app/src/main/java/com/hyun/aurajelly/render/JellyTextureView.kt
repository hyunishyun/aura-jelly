package com.hyun.aurajelly.render

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.util.AttributeSet
import android.util.Log
import android.view.Choreographer
import android.view.TextureView
import com.hyun.aurajelly.data.JellyConfig

/**
 * Translucent OpenGL ES 3.0 TextureView driving JellyGlRenderer on a dedicated Choreographer thread.
 */
class JellyTextureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TextureView(context, attrs), TextureView.SurfaceTextureListener {

    @Volatile
    private var currentConfig: JellyConfig = JellyConfig()

    @Volatile
    private var paused: Boolean = false

    private var renderThread: HandlerThread? = null
    private var renderHandler: Handler? = null
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var renderer: JellyGlRenderer? = null
    private var choreographer: Choreographer? = null
    private var lastFrameNanos: Long = 0L
    private var frameScheduled: Boolean = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            frameScheduled = false
            if (paused || eglSurface == EGL14.EGL_NO_SURFACE) return

            val dt = if (lastFrameNanos == 0L) {
                0.016f
            } else {
                ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat()
            }
            lastFrameNanos = frameTimeNanos

            renderer?.drawFrame(dt, currentConfig)
            EGL14.eglSwapBuffers(eglDisplay, eglSurface)

            scheduleNextFrame()
        }
    }

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    fun setConfig(config: JellyConfig) {
        currentConfig = config
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        renderHandler?.post {
            if (isPaused) {
                lastFrameNanos = 0L
                if (frameScheduled) {
                    choreographer?.removeFrameCallback(frameCallback)
                    frameScheduled = false
                }
            } else if (eglSurface != EGL14.EGL_NO_SURFACE) {
                lastFrameNanos = 0L
                scheduleNextFrame()
            }
        }
    }

    fun release() {
        val thread = renderThread ?: return
        val handler = renderHandler
        renderThread = null
        renderHandler = null
        handler?.post {
            teardownGl()
            thread.quitSafely()
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        val thread = HandlerThread("AuraJellyGL").also { it.start() }
        val handler = Handler(thread.looper)
        renderThread = thread
        renderHandler = handler

        handler.post {
            if (initEgl(surface)) {
                choreographer = Choreographer.getInstance()
                val r = JellyGlRenderer()
                r.init(width, height, currentConfig)
                renderer = r
                lastFrameNanos = 0L
                if (!paused) {
                    scheduleNextFrame()
                }
            }
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderHandler?.post {
            renderer?.resize(width, height)
        }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        release()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private fun scheduleNextFrame() {
        if (!frameScheduled && !paused && eglSurface != EGL14.EGL_NO_SURFACE) {
            frameScheduled = true
            choreographer?.postFrameCallback(frameCallback)
        }
    }

    private fun initEgl(surfaceTexture: SurfaceTexture): Boolean {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            Log.e(TAG, "eglGetDisplay failed")
            return false
        }
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            Log.e(TAG, "eglInitialize failed")
            return false
        }

        val configAttribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 0,
            EGL14.EGL_STENCIL_SIZE, 0,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
            Log.e(TAG, "eglChooseConfig failed")
            return false
        }
        val eglConfig = configs[0] ?: return false

        val ctxAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
            EGL14.EGL_NONE
        )
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            Log.e(TAG, "eglCreateContext failed")
            return false
        }

        val surfAttribs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, surfaceTexture, surfAttribs, 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            Log.e(TAG, "eglCreateWindowSurface failed")
            return false
        }

        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            Log.e(TAG, "eglMakeCurrent failed")
            return false
        }
        EGL14.eglSwapInterval(eglDisplay, 1)
        return true
    }

    private fun teardownGl() {
        if (frameScheduled) {
            choreographer?.removeFrameCallback(frameCallback)
            frameScheduled = false
        }
        choreographer = null
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            if (eglContext != EGL14.EGL_NO_CONTEXT && eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                renderer?.release()
            }
            renderer = null
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
                eglSurface = EGL14.EGL_NO_SURFACE
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                eglContext = EGL14.EGL_NO_CONTEXT
            }
            EGL14.eglTerminate(eglDisplay)
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }
    }

    companion object {
        private const val TAG = "JellyTextureView"
    }
}
