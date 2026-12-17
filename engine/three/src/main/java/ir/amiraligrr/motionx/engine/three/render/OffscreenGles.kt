package ir.amiraligrr.motionx.engine.three.render

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.view.Surface

/** Minimal EGL14 offscreen context helper (GLES 3.0) for final frame/video export. */
class OffscreenGles {

    val display: EGLDisplay
    val context: EGLContext
    val config: EGLConfig
    private var pbuffer: EGLSurface = EGL14.EGL_NO_SURFACE

    init {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) throw IllegalStateException("Unable to get EGL display")
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
            throw IllegalStateException("Unable to initialize EGL")
        }
        EGL14.eglBindAPI(0x30A0) // EGL_OPENGL_ES_API
        config = chooseConfig(recordable = true) ?: throw IllegalStateException("No suitable EGL config")
        val ctxAttrs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
            EGL14.EGL_NONE,
        )
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttrs, 0)
        if (context == EGL14.EGL_NO_CONTEXT) throw IllegalStateException("Unable to create EGL context")
        makeCurrentWithPbuffer(16, 16)
    }

    private fun chooseConfig(recordable: Boolean): EGLConfig? {
        fun tryConfig(surfaceType: Int, addRecordable: Boolean): EGLConfig? {
            val attrs = ArrayList<Int>()
            attrs += EGL14.EGL_RED_SIZE; attrs += 8
            attrs += EGL14.EGL_GREEN_SIZE; attrs += 8
            attrs += EGL14.EGL_BLUE_SIZE; attrs += 8
            attrs += EGL14.EGL_ALPHA_SIZE; attrs += 8
            attrs += EGL14.EGL_DEPTH_SIZE; attrs += 0
            attrs += EGL14.EGL_RENDERABLE_TYPE; attrs += 0x40 // EGL_OPENGL_ES3_BIT_KHR
            attrs += EGL14.EGL_SURFACE_TYPE; attrs += surfaceType
            if (addRecordable) {
                attrs += 0x3142 // EGL_RECORDABLE_ANDROID
                attrs += 1
            }
            attrs += EGL14.EGL_NONE
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            val ok = EGL14.eglChooseConfig(display, attrs.toIntArray(), 0, configs, 0, 1, num, 0)
            return if (ok && num[0] > 0) configs[0] else null
        }
        val surface = EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT
        return tryConfig(surface, recordable) ?: tryConfig(surface, false) ?: tryConfig(EGL14.EGL_PBUFFER_BIT, false)
    }

    private fun makeCurrentWithPbuffer(width: Int, height: Int) {
        if (pbuffer != EGL14.EGL_NO_SURFACE) {
            EGL14.eglDestroySurface(display, pbuffer)
            pbuffer = EGL14.EGL_NO_SURFACE
        }
        val attrs = intArrayOf(
            EGL14.EGL_WIDTH, width.coerceAtLeast(1),
            EGL14.EGL_HEIGHT, height.coerceAtLeast(1),
            EGL14.EGL_NONE,
        )
        pbuffer = EGL14.eglCreatePbufferSurface(display, config, attrs, 0)
        if (pbuffer == EGL14.EGL_NO_SURFACE) throw IllegalStateException("Unable to create EGL pbuffer")
        if (!EGL14.eglMakeCurrent(display, pbuffer, pbuffer, context)) {
            throw IllegalStateException("eglMakeCurrent failed")
        }
    }

    /** Creates a recordable window surface for MediaCodec input surfaces. */
    fun createWindowSurface(surface: Surface): EGLSurface {
        val attrs = intArrayOf(EGL14.EGL_NONE)
        val eglSurface = EGL14.eglCreateWindowSurface(display, config, surface, attrs, 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) throw IllegalStateException("eglCreateWindowSurface failed")
        return eglSurface
    }

    fun makeCurrent(surface: EGLSurface) {
        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
            throw IllegalStateException("eglMakeCurrent(surface) failed")
        }
        this.currentSurface = surface
    }

    private var currentSurface: EGLSurface? = null

    fun swapBuffers(surface: EGLSurface): Boolean = EGL14.eglSwapBuffers(display, surface)

    fun setPresentationTime(surface: EGLSurface, nanos: Long) {
        try {
            android.opengl.EGLExt.eglPresentationTimeANDROID(display, surface, nanos)
        } catch (_: Throwable) {
            // Optional extension; encoder still uses system timestamps when unavailable.
        }
    }

    fun makePbufferCurrent() {
        if (pbuffer != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(display, pbuffer, pbuffer, context)
            currentSurface = pbuffer
        }
    }

    fun destroySurface(surface: EGLSurface?) {
        if (surface != null && surface != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, surface)
        }
    }

    fun release() {
        if (pbuffer != EGL14.EGL_NO_SURFACE) {
            EGL14.eglDestroySurface(display, pbuffer)
            pbuffer = EGL14.EGL_NO_SURFACE
        }
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglTerminate(display)
        currentSurface = null
    }
}
