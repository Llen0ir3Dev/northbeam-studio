package dev.northbeam.compositor

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.view.Surface
import dev.northbeam.model.Layer
import dev.northbeam.model.Scene
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Single OpenGL ES 3.0 EGL compositor. Camera and overlay layers are rendered
 * once into an offscreen FBO; the resulting texture is blitted to both the
 * preview window surface and the MediaCodec encoder input surface.
 */
class EglCompositor(
    private val width: Int,
    private val height: Int,
) {
    private var display = EGL14.EGL_NO_DISPLAY
    private var config: EGLConfig? = null
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var previewSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var encoderSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var pbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var fbo = 0
    private var fboTexture = 0
    private var quadVbo = 0
    private var cameraTexture = 0
    private var cameraSurfaceTexture: SurfaceTexture? = null
    private var cameraOutputSurface: Surface? = null
    private var programOes = 0
    private var program2d = 0
    private var programColor = 0

    private var frameAvailable = false
    private var cameraRotationDeg = 0f
    private var cameraMirror = false
    /** Preview blit mode: cover-crop (FILL) vs letterbox (FIT), without distorting the FBO. */
    @Volatile
    private var previewCover = true
    private val texMatrix = FloatArray(16)
    private val mvp = FloatArray(16)
    private var running = false
    private val lock = Any()

    val cameraSurface: Surface? get() = cameraOutputSurface
    val cameraTextureSurface: SurfaceTexture? get() = cameraSurfaceTexture

    /** Camera rotation (degrees) and mirror flag applied when sampling the external texture. */
    fun setCameraTransform(rotationDeg: Float, mirror: Boolean) {
        synchronized(lock) {
            cameraRotationDeg = rotationDeg
            cameraMirror = mirror
        }
    }

    fun setCameraBufferSize(width: Int, height: Int) {
        synchronized(lock) { cameraSurfaceTexture?.setDefaultBufferSize(width, height) }
    }

    /** FILL cover-crops the FBO to the preview surface; FIT preserves it with letterbox bars. */
    fun setPreviewCover(cover: Boolean) {
        previewCover = cover
    }

    fun start(preview: Surface?) {
        synchronized(lock) {
            if (running) return
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display != EGL14.EGL_NO_DISPLAY) { "eglGetDisplay failed" }
            val version = IntArray(2)
            check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize failed" }

            config = chooseConfig(EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT)
            context = EGL14.eglCreateContext(
                display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0,
            )
            check(context != EGL14.EGL_NO_CONTEXT) { "eglCreateContext ES3 failed" }

            pbufferSurface = EGL14.eglCreatePbufferSurface(
                display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
            )
            check(pbufferSurface != EGL14.EGL_NO_SURFACE) { "eglCreatePbufferSurface failed" }
            check(EGL14.eglMakeCurrent(display, pbufferSurface, pbufferSurface, context)) { "eglMakeCurrent failed" }

            previewSurface = preview?.let { createWindowSurface(it) } ?: EGL14.EGL_NO_SURFACE
            initGl()
            running = true
        }
    }

    fun setEncoderSurface(surface: Surface?) {
        synchronized(lock) {
            if (!running) return
            if (encoderSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(display, encoderSurface)
                encoderSurface = EGL14.EGL_NO_SURFACE
            }
            if (surface != null) encoderSurface = createWindowSurface(surface)
        }
    }

    fun setPreviewSurface(surface: Surface?) {
        synchronized(lock) {
            if (!running) return
            if (previewSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(display, previewSurface)
                previewSurface = EGL14.EGL_NO_SURFACE
            }
            if (surface != null) previewSurface = createWindowSurface(surface)
        }
    }

    fun onCameraFrame() {
        synchronized(lock) { frameAvailable = true }
    }

    fun render(scene: Scene, imageTextures: Map<String, Int> = emptyMap(), maxTextureSize: Int = 2048) {
        synchronized(lock) {
            if (!running) return
            EGL14.eglMakeCurrent(display, pbufferSurface, pbufferSurface, context)
            val st = cameraSurfaceTexture
            if (st != null && frameAvailable) {
                runCatching {
                    st.updateTexImage()
                    st.getTransformMatrix(texMatrix)
                }
                frameAvailable = false
            }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
            GLES30.glViewport(0, 0, width, height)
            GLES30.glClearColor(0f, 0f, 0f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

            scene.layers.filter { it.transform.visible }.forEach { layer ->
                drawLayer(layer, imageTextures)
            }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)

            listOf(previewSurface, encoderSurface).filter { it != EGL14.EGL_NO_SURFACE }.forEachIndexed { index, target ->
                if (EGL14.eglMakeCurrent(display, target, target, context)) {
                    val dims = IntArray(1)
                    val okW = EGL14.eglQuerySurface(display, target, EGL14.EGL_WIDTH, dims, 0)
                    val sw = if (okW && dims[0] > 0) dims[0] else width
                    val okH = EGL14.eglQuerySurface(display, target, EGL14.EGL_HEIGHT, dims, 0)
                    val sh = if (okH && dims[0] > 0) dims[0] else height
                    // The encoder always matches the FBO aspect; preview follows FIT/FILL.
                    val cover = index == 1 || previewCover
                    val scale = if (cover) maxOf(sw.toFloat() / width, sh.toFloat() / height)
                                else minOf(sw.toFloat() / width, sh.toFloat() / height)
                    val vw = (width * scale).toInt().coerceAtLeast(1)
                    val vh = (height * scale).toInt().coerceAtLeast(1)
                    val vx = (sw - vw) / 2
                    val vy = (sh - vh) / 2
                    GLES30.glViewport(vx, vy, vw, vh)
                    GLES30.glClearColor(0f, 0f, 0f, 1f)
                    GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
                    drawBlit(fboTexture)
                    EGL14.eglSwapBuffers(display, target)
                }
            }
        }
    }

    fun uploadBitmapTexture(bitmap: Bitmap): Int {
        synchronized(lock) {
            if (!running) return 0
            EGL14.eglMakeCurrent(display, pbufferSurface, pbufferSurface, context)
            val tex = generateTexture(GLES20.GL_TEXTURE_2D)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            return tex
        }
    }

    fun deleteTexture(tex: Int) {
        synchronized(lock) {
            if (running && tex != 0) {
                EGL14.eglMakeCurrent(display, pbufferSurface, pbufferSurface, context)
                GLES20.glDeleteTextures(1, intArrayOf(tex), 0)
            }
        }
    }

    fun release() {
        synchronized(lock) {
            if (!running) return
            running = false
            runCatching { cameraOutputSurface?.release() }
            cameraOutputSurface = null
            cameraSurfaceTexture?.release()
            cameraSurfaceTexture = null
            if (cameraTexture != 0) GLES20.glDeleteTextures(1, intArrayOf(cameraTexture), 0)
            if (fboTexture != 0) GLES20.glDeleteTextures(1, intArrayOf(fboTexture), 0)
            if (fbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
            if (quadVbo != 0) GLES20.glDeleteBuffers(1, intArrayOf(quadVbo), 0)
            intArrayOf(programOes, program2d, programColor).filter { it != 0 }.forEach { GLES20.glDeleteProgram(it) }
            if (previewSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, previewSurface)
            if (encoderSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, encoderSurface)
            if (pbufferSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, pbufferSurface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            if (display != EGL14.EGL_NO_DISPLAY) EGL14.eglTerminate(display)
            previewSurface = EGL14.EGL_NO_SURFACE
            encoderSurface = EGL14.EGL_NO_SURFACE
            pbufferSurface = EGL14.EGL_NO_SURFACE
            context = EGL14.EGL_NO_CONTEXT
            display = EGL14.EGL_NO_DISPLAY
        }
    }

    private fun chooseConfig(surfaceType: Int): EGLConfig {
        val attrs = intArrayOf(
            EGL14.EGL_SURFACE_TYPE, surfaceType,
            EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        check(EGL14.eglChooseConfig(display, attrs, 0, configs, 0, 1, count, 0) && count[0] > 0) {
            "eglChooseConfig failed"
        }
        return configs[0]!!
    }

    private fun createWindowSurface(surface: Surface): EGLSurface {
        val cfg = config ?: chooseConfig(EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT)
        val result = EGL14.eglCreateWindowSurface(display, cfg, surface, intArrayOf(EGL14.EGL_NONE), 0)
        check(result != EGL14.EGL_NO_SURFACE) { "eglCreateWindowSurface failed: 0x${EGL14.eglGetError().toString(16)}" }
        return result
    }

    private fun initGl() {
        quadVbo = generateBuffer(floatArrayOf(
            -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f,
            -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
        ))
        programOes = createProgram(VERTEX_SHADER, FRAGMENT_OES)
        program2d = createProgram(VERTEX_SHADER, FRAGMENT_2D)
        programColor = createProgram(VERTEX_SHADER, FRAGMENT_COLOR)

        fboTexture = generateTexture(GLES20.GL_TEXTURE_2D)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexture)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val fbos = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        fbo = fbos[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, fboTexture, 0)
        check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) {
            "FBO incomplete"
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)

        cameraTexture = generateTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexture)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        cameraSurfaceTexture = SurfaceTexture(cameraTexture).apply {
            setOnFrameAvailableListener { onCameraFrame() }
        }
        cameraOutputSurface = Surface(cameraSurfaceTexture)
    }

    private fun drawLayer(layer: Layer, imageTextures: Map<String, Int>) {
        val program: Int
        val texture: Int
        val color: FloatArray
        val texIsOes: Boolean
        when (layer) {
            is Layer.Color -> {
                program = programColor; texture = 0; texIsOes = false
                val c = layer.colorArgb
                color = floatArrayOf(
                    ((c ushr 16) and 0xFF) / 255f,
                    ((c ushr 8) and 0xFF) / 255f,
                    (c and 0xFF) / 255f,
                    ((c ushr 24) and 0xFF) / 255f,
                )
            }
            is Layer.Camera -> {
                program = programOes; texture = cameraTexture; texIsOes = true
                color = floatArrayOf(1f, 1f, 1f, layer.transform.alpha)
            }
            is Layer.Image, is Layer.Text, is Layer.Screen -> {
                program = program2d; texture = imageTextures[layer.id] ?: 0; texIsOes = false
                color = floatArrayOf(1f, 1f, 1f, layer.transform.alpha)
            }
        }
        if (program == 0 || (program != programColor && texture == 0)) return

        GLES20.glUseProgram(program)
        val posLoc = GLES20.glGetAttribLocation(program, "aPos")
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadVbo)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, 0)

        Matrix.setIdentityM(mvp, 0)
        val t = layer.transform
        Matrix.translateM(mvp, 0, t.x * 2f - 1f, 1f - t.y * 2f, 0f)
        Matrix.rotateM(mvp, 0, -t.rotationDeg, 0f, 0f, 1f)
        val aspect = width.toFloat() / height
        Matrix.scaleM(mvp, 0, t.scale * 2f / aspect, t.scale * 2f, 1f)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uMvp"), 1, false, mvp, 0)

        if (program == programColor) {
            GLES20.glUniform4fv(GLES20.glGetUniformLocation(program, "uColor"), 1, color, 0)
        } else {
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uAlpha"), t.alpha)
            if (!texIsOes) {
                // GLUtils.texImage2D uploads Bitmap rows top-first; flip to OpenGL UV origin.
                GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFlipY"), 1f)
            }
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(if (texIsOes) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GLES20.GL_TEXTURE_2D, texture)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTex"), 0)
            if (texIsOes) {
                GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, texMatrix, 0)
                val rad = Math.toRadians(cameraRotationDeg.toDouble())
                GLES20.glUniform2f(
                    GLES20.glGetUniformLocation(program, "uRot"),
                    kotlin.math.cos(rad).toFloat(),
                    kotlin.math.sin(rad).toFloat(),
                )
                GLES20.glUniform1f(
                    GLES20.glGetUniformLocation(program, "uMirror"),
                    if (cameraMirror) -1f else 1f,
                )
            }
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(posLoc)
    }

    private fun drawBlit(texture: Int) {
        GLES20.glUseProgram(program2d)
        val posLoc = GLES20.glGetAttribLocation(program2d, "aPos")
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadVbo)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, 0)
        Matrix.setIdentityM(mvp, 0)
        Matrix.scaleM(mvp, 0, 2f, 2f, 1f)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program2d, "uMvp"), 1, false, mvp, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program2d, "uAlpha"), 1f)
        // FBO textures already use OpenGL UV origin; do not flip when blitting.
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program2d, "uFlipY"), 0f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program2d, "uTex"), 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(posLoc)
    }

    private fun generateTexture(target: Int): Int {
        val out = IntArray(1)
        GLES20.glGenTextures(1, out, 0)
        return out[0]
    }

    private fun generateBuffer(data: FloatArray): Int {
        val buf: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(data); position(0) }
        val out = IntArray(1)
        GLES20.glGenBuffers(1, out, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, out[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buf, GLES20.GL_STATIC_DRAW)
        return out[0]
    }

    private fun createProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vs)
        GLES20.glAttachShader(p, fs)
        GLES20.glLinkProgram(p)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, linked, 0)
        check(linked[0] == GLES20.GL_TRUE) { "Program link failed: ${GLES20.glGetProgramInfoLog(p)}" }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return p
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        check(compiled[0] == GLES20.GL_TRUE) { "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}" }
        return shader
    }

    companion object {
        private const val EGL_OPENGL_ES3_BIT = 0x00000040

        private const val VERTEX_SHADER = """
            attribute vec2 aPos;
            uniform mat4 uMvp;
            varying vec2 vUv;
            void main() {
                vUv = aPos + 0.5;
                gl_Position = uMvp * vec4(aPos, 0.0, 1.0);
            }
        """
        private const val FRAGMENT_OES = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vUv;
            uniform samplerExternalOES uTex;
            uniform mat4 uTexMatrix;
            uniform float uAlpha;
            uniform vec2 uRot;
            uniform float uMirror;
            void main() {
                vec2 c = vUv - 0.5;
                vec2 r = vec2(c.x * uRot.x - c.y * uRot.y, c.x * uRot.y + c.y * uRot.x);
                vec2 oriented = vec2(r.x * uMirror, r.y) + 0.5;
                vec2 uv = (uTexMatrix * vec4(oriented, 0.0, 1.0)).xy;
                gl_FragColor = texture2D(uTex, uv) * uAlpha;
            }
        """
        private const val FRAGMENT_2D = """
            precision mediump float;
            varying vec2 vUv;
            uniform sampler2D uTex;
            uniform float uAlpha;
            uniform float uFlipY;
            void main() {
                float y = mix(vUv.y, 1.0 - vUv.y, uFlipY);
                gl_FragColor = texture2D(uTex, vec2(vUv.x, y)) * uAlpha;
            }
        """
        private const val FRAGMENT_COLOR = """
            precision mediump float;
            uniform vec4 uColor;
            void main() {
                gl_FragColor = uColor;
            }
        """
    }
}
