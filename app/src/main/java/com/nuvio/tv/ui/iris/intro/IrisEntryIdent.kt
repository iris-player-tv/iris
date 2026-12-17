package com.nuvio.tv.ui.iris.intro

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nuvio.tv.R
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.v2.profile.ProfileEntryState
import com.nuvio.tv.ui.v2.profile.StartPicture
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** L'intro d'Iris remplace l'entree d'Arc (les eclairs). A false, Arc reprend la sienne telle quelle. */
const val IRIS_INTRO_ENABLED = true

/**
 * L'introduction d'Iris : « Eclipse Cinema » (image et son), jouee
 * telle quelle. Rien n'est redessine : le fichier est lu par le decodeur de l'appareil.
 *
 *  - Fichier : `res/raw/iris_intro.mp4`, le master livre (H.264 4K60) reencode en HEVC Main
 *    (3840x2160, 60 i/s, 5,6 s, PSNR 59 dB, son copie tel quel). HEVC parce que les box Amlogic
 *    ne declarent pas le H.264 en 4K60 : elles tombaient sur le repli (releve du 16/12).
 *    Repli `iris_intro_1080.mp4` (H.264 1920x1080, 60 i/s, PSNR 57 dB) quand aucun decodeur
 *    MATERIEL ne declare le HEVC en 4K60 -- un decodage logiciel saccaderait.
 *  - Resolution : en 4K, la surface GL est fixee a la taille de la sortie HDMI (pas a celle de la
 *    fenetre, 1080p) : la box compose ce calque a l'ecran sans le reduire.
 *  - Son : la piste du fichier, coupee si le reglage « son d'intro » est eteint.
 *  - Couleur : le violet du fichier (diaphragme et halo) suit la couleur du logo (voir
 *    [irisTintMatrix]) ; le lettrage « IRIS » est ramene a un blanc neutre (voir le shader de
 *    [IrisIntroGl]). Fichier du 16/12 : teinte 263, saturation mediane 0,67.
 *  - Duree : le fichier entier si l'accueil est pret ; sinon le logo est tenu (voir [HOLD_AT_MS]).
 *  - Une seule fois par lancement de l'application : ni au changement de profil, ni quand
 *    l'activite est recreee.
 */
@Composable
fun IrisEntryIdent(
    state: ProfileEntryState,
    soundEnabled: Boolean,
    startPicture: StartPicture? = null,
    onReturnToProfiles: () -> Unit
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val logo = LocalIrisTheme.current.logo
    // Demarrage a froid uniquement : deja jouee dans ce processus, on rend la main tout de suite.
    val alreadyPlayed = remember { IrisIntroSession.played }
    if (alreadyPlayed) {
        LaunchedEffect(Unit) {
            startPicture?.end()
            state.markShown()
            state.beginReveal()
            state.finish()
        }
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    var opacity by remember { mutableFloatStateOf(1f) }
    var started by remember { mutableStateOf(false) }
    // Rendu sur fil GL d'abord ; la TextureView d'avant en repli si le GL refuse.
    var useGl by remember { mutableStateOf(true) }
    val uhd = remember { irisIntroChoice(context).first == R.raw.iris_intro }
    val gl = remember { IrisIntroGlSlot() }
    val tint = remember(logo) { irisTintMatrix(logo) }
    var ended by remember { mutableStateOf(false) }
    val player = remember {
        IrisIntroPlayer(
            context = context.applicationContext,
            sound = soundEnabled,
            onFirstFrame = { started = true },
            onEnd = { ended = true }
        )
    }

    DisposableEffect(Unit) {
        // Le fond noir de l'intro prend le relais de l'image de la fenetre de demarrage.
        startPicture?.end()
        val observer = LifecycleEventObserver { _, event ->
            // Sortie de l'application pendant l'intro : le son s'arrete tout de suite.
            if (event == Lifecycle.Event.ON_STOP) { player.release(); ended = true }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }
    LaunchedEffect(started) {
        if (started) {
            IrisIntroSession.played = true
            state.markShown()
        }
    }
    // Tenir le logo tant que l'accueil charge ; une touche (reveal) coupe court.
    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        while (!ended) {
            if (state.revealRequested) { ended = true; break }
            if (player.positionMs >= HOLD_AT_MS && !state.homeReady) player.hold() else player.resume()
            delay(40)
        }
    }
    LaunchedEffect(Unit) {
        delay(FIRST_FRAME_LIMIT_MS)
        if (!started) ended = true
    }
    LaunchedEffect(Unit) {
        delay(RECOVERY_MS)
        ended = true
    }
    LaunchedEffect(ended) {
        if (!ended) return@LaunchedEffect
        state.markShown()
        state.beginReveal()
        val from = withFrameNanos { it }
        while (true) {
            val t = ((withFrameNanos { it } - from) / 1_000_000f / EXIT_MS).coerceIn(0f, 1f)
            opacity = 1f - t
            player.fade(1f - t)
            gl.renderer?.level(1f - t)
            if (t >= 1f) break
        }
        player.release()
        state.finish()
    }
    BackHandler { state.finish(); onReturnToProfiles() }

    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = opacity }.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (useGl) AndroidView(
            modifier = Modifier.aspectRatio(16f / 9f).fillMaxSize(),
            factory = { viewContext ->
                SurfaceView(viewContext).apply {
                    // Au-dessus de la fenetre et translucide : le fondu de sortie laisse voir
                    // l'accueil en dessous, comme avec la TextureView.
                    setZOrderOnTop(true)
                    holder.setFormat(PixelFormat.TRANSLUCENT)
                    // La 4K dessinee en 4K : sans taille fixe, la surface prend celle de la
                    // fenetre (1080p) et l'image serait reduite puis agrandie par la box.
                    val mode = if (android.os.Build.VERSION.SDK_INT >= 30) viewContext.display?.mode else null
                    if (uhd && mode != null && minOf(mode.physicalWidth, mode.physicalHeight) >= 2160) {
                        holder.setFixedSize(3840, 2160)
                    }
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {}
                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            IrisIntroDiagnostics.surface = "${width}x$height"
                            gl.renderer?.let { it.resize(width, height); return }
                            gl.renderer = IrisIntroGl(
                                output = holder.surface,
                                color = tint?.let(::glColumns),
                                onInput = { input ->
                                    IrisIntroDiagnostics.renderer = "fil GL dedie"
                                    player.attach(input)
                                },
                                onFailure = {
                                    IrisIntroDiagnostics.renderer = "TextureView (GL refuse)"
                                    useGl = false
                                }
                            ).also { it.start(width, height) }
                        }
                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            val renderer = gl.renderer ?: return
                            gl.renderer = null
                            // Le lecteur d'abord (il ecrit dans la texture), puis le fil GL.
                            if (renderer.delivered) player.release()
                            renderer.release()
                        }
                    })
                }
            }
        ) else AndroidView(
            modifier = Modifier.aspectRatio(16f / 9f).fillMaxSize(),
            factory = { viewContext ->
                TextureView(viewContext).apply {
                    // Fond noir tant que la premiere image n'est pas arrivee : ni blanc ni gris.
                    isOpaque = false
                    tint?.let { setLayerPaint(Paint().apply { colorFilter = ColorMatrixColorFilter(it) }) }
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                            player.attach(Surface(texture))
                        }
                        override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {}
                        override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                            player.release()
                            return true
                        }
                        override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {}
                    }
                }
            }
        )
    }
}

/**
 * Le logo est tenu a partir d'ici si l'accueil n'est pas pret. Mesure sur le fichier du 16/12 :
 * l'impact sonore tombe a 3,0-3,1 s (-9 dB), le logo est pose et stable de 2,9 a 4,5 s, le fondu
 * au noir commence a 4,6 s. A 4,5 s l'image est encore pleine et le son n'est plus qu'une traine
 * (-28 dB) : la pause ne coupe pas la signature, et l'image tenue n'est pas assombrie.
 */
private const val HOLD_AT_MS = 4_500
/** Sans premiere image passe ce delai (decodeur indisponible), on laisse la place a l'accueil. */
private const val FIRST_FRAME_LIMIT_MS = 3_000L

/** Le SurfaceView et son fil GL, gardes d'une recomposition a l'autre. */
private class IrisIntroGlSlot {
    var renderer: IrisIntroGl? = null
}

/**
 * Ce que l'intro a vraiment fait, lu par « Diagnostics de l'interface » (sans avoir a lire le
 * journal de l'appareil) : le fichier choisi et le chemin de rendu.
 */
internal object IrisIntroDiagnostics {
    @Volatile var file: String? = null
    @Volatile var renderer: String? = null
    @Volatile var surface: String? = null

    fun summary(context: Context): String {
        val chosen = file ?: "pas encore jouee (${irisIntroChoice(context).second}, prevu)"
        return "Iris intro: $chosen / rendu ${renderer ?: "-"}${surface?.let { " $it" } ?: ""}"
    }
}

/** Une seule intro par processus : c'est ce qui fait « demarrage a froid uniquement ». */
private object IrisIntroSession {
    @Volatile var played = false
}

/**
 * Le 4K si un decodeur materiel declare le H.264 en 3840x2160 a 60 i/s, le 1080p sinon (et sur
 * un appareil a peu de memoire). Le choix est ecrit dans le journal (`IrisIntro`) pour verifier
 * ce que fait la box.
 */
private fun irisIntroFile(context: Context): Int {
    val (file, label) = irisIntroChoice(context)
    IrisIntroDiagnostics.file = label
    android.util.Log.i("IrisIntro", label)
    return file
}

private fun irisIntroChoice(context: Context): Pair<Int, String> {
    val lowRam = (context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice == true
    val decoder = if (lowRam) null else runCatching {
        android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull { info ->
            !info.isEncoder &&
                (android.os.Build.VERSION.SDK_INT < 29 || info.isHardwareAccelerated) &&
                info.supportedTypes.any { it.equals("video/hevc", ignoreCase = true) } &&
                info.getCapabilitiesForType("video/hevc").videoCapabilities
                    ?.areSizeAndRateSupported(3840, 2160, 60.0) == true
        }?.name
    }.getOrNull()
    return if (decoder != null) R.raw.iris_intro to "4K60 HEVC par $decoder"
    else R.raw.iris_intro_1080 to "1080p (lowRam=$lowRam, pas de decodeur materiel HEVC 4K60)"
}
/** Quoi qu'il arrive, l'accueil reprend la main : ses propres ecrans d'attente et d'erreur existent. */
private const val RECOVERY_MS = 10_000L
private const val EXIT_MS = 380f

/** Le lecteur du fichier d'intro. Tout se passe sur le fil principal ; rien n'est alloue par image. */
private class IrisIntroPlayer(
    private val context: Context,
    private val sound: Boolean,
    private val onFirstFrame: () -> Unit,
    private val onEnd: () -> Unit
) {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var prepared = false
    private var holding = false
    private var released = false

    /** Prend la surface en charge : elle est relachee avec le lecteur. */
    fun attach(output: Surface) {
        if (released || player != null) { runCatching { output.release() }; return }
        surface = output
        try {
            val created = MediaPlayer().also { player = it }
            created.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            context.resources.openRawResourceFd(irisIntroFile(context)).use { file ->
                created.setDataSource(file.fileDescriptor, file.startOffset, file.length)
            }
            created.setSurface(output)
            val volume = if (sound) 1f else 0f
            created.setVolume(volume, volume)
            created.setOnPreparedListener { ready ->
                prepared = true
                if (!released) runCatching { ready.start() }.onFailure { onEnd() }
            }
            created.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) onFirstFrame()
                false
            }
            created.setOnCompletionListener { onEnd() }
            created.setOnErrorListener { _, _, _ -> onEnd(); true }
            created.prepareAsync()
        } catch (_: Throwable) {
            onEnd()
        }
    }

    val positionMs: Int
        get() = if (prepared && !released) runCatching { player?.currentPosition ?: 0 }.getOrDefault(0) else 0

    fun hold() {
        if (holding || !prepared || released) return
        runCatching { player?.pause() }
        holding = true
    }

    fun resume() {
        if (!holding || released) return
        runCatching { player?.start() }
        holding = false
    }

    fun fade(level: Float) {
        if (!sound || released || !prepared) return
        runCatching { player?.setVolume(level, level) }
    }

    fun release() {
        if (released) return
        released = true
        runCatching { player?.release() }
        player = null
        runCatching { surface?.release() }
        surface = null
    }
}

/**
 * Le violet du fichier, mesure sur ses pixels colores (halo, anneau) : une seule teinte, 262°,
 * saturation mediane 0,55. C'est la couleur de depart de [irisTintMatrix].
 */
private const val INTRO_HUE = 262f
private const val INTRO_SATURATION = 0.82f
/** En deca de cet ecart de teinte, on rend le fichier tel quel. */
private const val INTRO_HUE_TOLERANCE = 8f

/**
 * La couleur de l'intro suit celle du logo. Ce n'est PAS un voile colore pose sur l'image : une
 * matrice qui tourne la teinte en gardant la luminance, puis ajuste la saturation. Le noir reste
 * noir (aucun decalage, noirs OLED intacts), le blanc reste blanc (reflets de l'anneau),
 * les gris restent gris ; seuls le halo et l'anneau changent de teinte, avec leurs degrades.
 * Un logo blanc donne un halo argent, pas un aplat. Proche du violet : le fichier tel quel.
 *
 * Le lettrage « IRIS » est legerement lavande dans le fichier : tourne, il prenait un reflet du
 * theme. Le shader du fil GL le protege (zone du centre, pixels peu satures) ; la TextureView de
 * repli, elle, applique la matrice partout.
 *
 * Cout : un seul passage de couleur, dans le shader du fil GL (ou la TextureView en repli), fait par le
 * processeur graphique ; le decodage n'est pas touche.
 */
private fun irisTintMatrix(logo: Color): ColorMatrix? {
    val wanted = FloatArray(3).also { android.graphics.Color.colorToHSV(logo.toArgb(), it) }
    val turn = ((wanted[0] - INTRO_HUE + 540f) % 360f) - 180f
    val ratio = (wanted[1] / INTRO_SATURATION).coerceIn(0f, 1.4f)
    if (kotlin.math.abs(turn) <= INTRO_HUE_TOLERANCE && ratio in 0.8f..1.25f) return null
    val angle = Math.toRadians(turn.toDouble())
    val c = cos(angle).toFloat()
    val s = sin(angle).toFloat()
    val hue = ColorMatrix(
        floatArrayOf(
            0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
            0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
            0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    val saturation = ColorMatrix().apply { setSaturation(ratio) }
    hue.postConcat(saturation)
    return hue
}

/** La partie 3x3 de la matrice (pas de decalage ici), en colonnes comme l'attend GLSL. */
private fun glColumns(matrix: ColorMatrix): FloatArray {
    val m = matrix.array
    return floatArrayOf(
        m[0], m[5], m[10],
        m[1], m[6], m[11],
        m[2], m[7], m[12]
    )
}
