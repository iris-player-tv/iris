package com.nuvio.tv.ui.iris.intro

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Le rendu de l'intro sur son propre fil, hors du fil de l'interface.
 *
 * Avant : MediaPlayer -> TextureView. Chaque image du film passait par le dessin de la fenetre,
 * donc attendait le fil de l'interface -- celui-la meme qui construit l'accueil pendant l'intro.
 * D'ou le petit accroc au debut.
 *
 * Ici : MediaPlayer -> SurfaceTexture -> ce fil GL -> SurfaceView. Une image decodee est dessinee
 * des qu'elle arrive, sans attendre personne. La couleur du logo est appliquee par le shader
 * (la meme matrice que [irisTintMatrix]), ainsi que le fondu de sortie (alpha premultiplie).
 *
 * Toute erreur d'initialisation (EGL, shader) appelle [onFailure] : l'intro retombe alors sur la
 * TextureView, qui marchait deja.
 */
internal class IrisIntroGl(
    private val output: Surface,
    /** Matrice couleur 3x3 en colonnes (format GLSL), ou null pour le fichier tel quel. */
    private val color: FloatArray?,
    private val onInput: (Surface) -> Unit,
    private val onFailure: () -> Unit
) : SurfaceTexture.OnFrameAvailableListener {

    private val thread = HandlerThread("IrisIntroGl").apply { start() }
    private val handler = Handler(thread.looper)
    private val main = Handler(Looper.getMainLooper())

    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var texture: SurfaceTexture? = null
    private var input: Surface? = null
    private var program = 0
    private var textureId = 0
    private var aPos = 0
    private var aUv = 0
    private var uTex = 0
    private var uColor = 0
    private var uLevel = 0
    private var width = 1
    private var height = 1
    private var hasFrame = false
    private var closed = false
    private val transform = FloatArray(16)
    private val identity = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    private val quad: FloatBuffer = ByteBuffer.allocateDirect(QUAD.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(QUAD); position(0) }

    @Volatile private var level = 1f

    /** Vrai une fois la surface d'entree remise au lecteur. */
    @Volatile var delivered = false
        private set

    fun start(w: Int, h: Int) {
        handler.post {
            width = w.coerceAtLeast(1); height = h.coerceAtLeast(1)
            try {
                setup()
                val created = input ?: error("no input")
                delivered = true
                draw(update = false)
                main.post { onInput(created) }
            } catch (_: Throwable) {
                teardown()
                main.post { onFailure() }
            }
        }
    }

    fun resize(w: Int, h: Int) {
        handler.post {
            width = w.coerceAtLeast(1); height = h.coerceAtLeast(1)
            draw(update = false)
        }
    }

    /** Niveau du fondu de sortie, 1 = image pleine, 0 = transparent (l'accueil apparait). */
    fun level(value: Float) {
        level = value.coerceIn(0f, 1f)
        handler.post { draw(update = false) }
    }

    override fun onFrameAvailable(surfaceTexture: SurfaceTexture) {
        // Appele sur le fil GL (voir setOnFrameAvailableListener plus bas).
        draw(update = true)
    }

    /**
     * A appeler depuis surfaceDestroyed : la surface ne doit plus etre touchee apres le retour,
     * donc on attend que le fil GL ait tout rendu (au plus une demi-seconde).
     */
    fun release() {
        val done = CountDownLatch(1)
        val posted = handler.post { teardown(); done.countDown() }
        if (posted) runCatching { done.await(500, TimeUnit.MILLISECONDS) }
        thread.quitSafely()
    }

    private fun setup() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1))
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val attributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_NONE
        )
        check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0)
        val config = configs[0] ?: error("no config")
        context = EGL14.eglCreateContext(
            display, config, EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
        )
        check(context != EGL14.EGL_NO_CONTEXT)
        surface = EGL14.eglCreateWindowSurface(display, config, output, intArrayOf(EGL14.EGL_NONE), 0)
        check(surface != EGL14.EGL_NO_SURFACE)
        check(EGL14.eglMakeCurrent(display, surface, surface, context))

        program = link(compile(GLES20.GL_VERTEX_SHADER, VERTEX), compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT))
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aUv = GLES20.glGetAttribLocation(program, "aUv")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        uLevel = GLES20.glGetUniformLocation(program, "uLevel")

        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        textureId = ids[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        check(GLES20.glGetError() == GLES20.GL_NO_ERROR)

        val created = SurfaceTexture(textureId)
        created.setOnFrameAvailableListener(this, handler)
        texture = created
        input = Surface(created)
    }

    private fun draw(update: Boolean) {
        if (closed || surface == EGL14.EGL_NO_SURFACE) return
        val source = texture ?: return
        if (update) {
            runCatching { source.updateTexImage(); source.getTransformMatrix(transform) }
                .onSuccess { hasFrame = true }
        }
        GLES20.glViewport(0, 0, width, height)
        val alpha = level
        if (!hasFrame) {
            // Noir tant que la premiere image n'est pas la : ni blanc, ni gris.
            GLES20.glClearColor(0f, 0f, 0f, alpha)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        } else {
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
            GLES20.glUniformMatrix4fv(uTex, 1, false, transform, 0)
            GLES20.glUniformMatrix3fv(uColor, 1, false, color ?: identity, 0)
            GLES20.glUniform1f(uLevel, alpha)
            quad.position(0)
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 16, quad)
            GLES20.glEnableVertexAttribArray(aPos)
            quad.position(2)
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 16, quad)
            GLES20.glEnableVertexAttribArray(aUv)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }
        EGL14.eglSwapBuffers(display, surface)
    }

    private fun teardown() {
        if (closed) return
        closed = true
        runCatching { texture?.setOnFrameAvailableListener(null) }
        runCatching { input?.release() }
        runCatching { texture?.release() }
        input = null; texture = null
        if (display != EGL14.EGL_NO_DISPLAY) {
            runCatching {
                if (program != 0) GLES20.glDeleteProgram(program)
                if (textureId != 0) GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            }
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglReleaseThread()
            EGL14.eglTerminate(display)
        }
        surface = EGL14.EGL_NO_SURFACE
        context = EGL14.EGL_NO_CONTEXT
        display = EGL14.EGL_NO_DISPLAY
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) { GLES20.glDeleteShader(shader); error("shader") }
        return shader
    }

    private fun link(vertex: Int, fragment: Int): Int {
        val created = GLES20.glCreateProgram()
        GLES20.glAttachShader(created, vertex)
        GLES20.glAttachShader(created, fragment)
        GLES20.glLinkProgram(created)
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(created, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) { GLES20.glDeleteProgram(created); error("link") }
        return created
    }

    private companion object {
        /** x, y, u, v -- un rectangle plein ecran en bande de deux triangles. */
        val QUAD = floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            1f, 1f, 1f, 1f
        )
        const val VERTEX = """
attribute vec2 aPos;
attribute vec2 aUv;
uniform mat4 uTex;
varying vec2 vUv;
void main() {
    gl_Position = vec4(aPos, 0.0, 1.0);
    vUv = (uTex * vec4(aUv, 0.0, 1.0)).xy;
}
"""
        const val FRAGMENT = """#extension GL_OES_EGL_image_external : require
precision mediump float;
uniform samplerExternalOES uSrc;
uniform mat3 uColor;
uniform float uLevel;
varying vec2 vUv;
void main() {
    vec3 s = texture2D(uSrc, vUv).rgb;
    // Le lettrage « IRIS » (centre de l'image, peu sature) reste blanc, neutralise ; le
    // diaphragme et le halo prennent la couleur du theme. La zone est symetrique : le sens de
    // la texture n'y change rien.
    float hi = max(s.r, max(s.g, s.b));
    float sat = hi > 0.0 ? (hi - min(s.r, min(s.g, s.b))) / hi : 0.0;
    vec2 d = abs(vUv - 0.5);
    float letters = (1.0 - smoothstep(0.10, 0.13, d.x)) * (1.0 - smoothstep(0.055, 0.08, d.y));
    float w = max(smoothstep(0.16, 0.36, sat), 1.0 - letters);
    // Le blanc du lettrage est legerement lavande dans le fichier : garde tel quel, il laissait
    // un reflet violet sur « IRIS » quel que soit le theme (17/12). On le ramene a un gris neutre
    // de meme luminance, donc a un blanc pur ; le halo et l'anneau suivent toujours le theme.
    vec3 base = mix(s, vec3(dot(s, vec3(0.2126, 0.7152, 0.0722))), letters);
    vec3 c = clamp(mix(base, uColor * s, w), 0.0, 1.0);
    gl_FragColor = vec4(c * uLevel, uLevel);
}
"""
    }
}
