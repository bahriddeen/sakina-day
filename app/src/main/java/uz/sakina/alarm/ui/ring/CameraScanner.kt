package uz.sakina.alarm.ui.ring

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Size
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.annotation.OptIn
import androidx.camera.lifecycle.ExperimentalCameraProviderConfiguration
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import uz.sakina.alarm.task.CodeReader

/** The phone's camera, reading codes on the phone itself: no Google service, nothing saved or sent. */
object CameraScanner : Scanner {
    /** A camera that shows nothing for this long isn't going to. */
    private const val NO_PICTURE_MS = 8_000L

    @Volatile private var configured = false

    fun allowed(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Before the first unlock CameraX can't find its configuration by itself. Once per process; a second call throws. */
    @OptIn(ExperimentalCameraProviderConfiguration::class)
    private fun configure() {
        if (configured) return
        configured = true
        runCatching { ProcessCameraProvider.configureInstance(Camera2Config.defaultConfig()) }
    }

    @Composable
    override fun Show(torch: Boolean, onCode: (String) -> Unit, onBroken: () -> Unit, modifier: Modifier) {
        val context = LocalContext.current
        val owner = LocalLifecycleOwner.current
        val main = remember { ContextCompat.getMainExecutor(context) }
        val code by rememberUpdatedState(onCode)
        val broken by rememberUpdatedState(onBroken)
        var camera by remember { mutableStateOf<Camera?>(null) }
        var seen by remember { mutableStateOf(false) }
        val view = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
        AndroidView({ view }, modifier)
        LaunchedEffect(Unit) {
            delay(NO_PICTURE_MS)
            if (!seen) broken()
        }
        LaunchedEffect(camera, torch) { camera?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(torch) }
        DisposableEffect(owner) {
            var provider: ProcessCameraProvider? = null
            var gone = false
            val worker = Executors.newSingleThreadExecutor()
            val reader = CodeReader()
            fun fail() { if (!gone) main.execute { if (!gone) broken() } }
            if (!allowed(context)) {
                fail()
            } else {
                configure()
                runCatching {
                    val future = ProcessCameraProvider.getInstance(context)
                    future.addListener({
                        if (gone) return@addListener
                        runCatching {
                            val p = future.get().also { provider = it }
                            val preview = Preview.Builder().build().apply { surfaceProvider = view.surfaceProvider }
                            val size = ResolutionSelector.Builder()
                                .setResolutionStrategy(ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build()
                            val analysis = ImageAnalysis.Builder().setResolutionSelector(size).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                            analysis.setAnalyzer(worker) { image ->
                                image.use {
                                    val plane = it.planes[0]
                                    val bytes = ByteArray(plane.buffer.remaining()).also { b -> plane.buffer.get(b) }
                                    val text = runCatching { reader.read(bytes, plane.rowStride, it.width, it.height) }.getOrNull()
                                    main.execute {
                                        seen = true
                                        if (!gone && text != null) code(text)
                                    }
                                }
                            }
                            p.unbindAll()
                            val back = CameraSelector.DEFAULT_BACK_CAMERA
                            val selector = if (p.hasCamera(back)) back else CameraSelector.DEFAULT_FRONT_CAMERA
                            camera = p.bindToLifecycle(owner, selector, preview, analysis).also { c ->
                                c.cameraInfo.cameraState.observe(owner) { if (it.error?.type == CameraState.ErrorType.CRITICAL) fail() }
                            }
                        }.onFailure { fail() }
                    }, main)
                }.onFailure { fail() }
            }
            onDispose {
                gone = true
                camera?.cameraInfo?.cameraState?.removeObservers(owner)
                runCatching { provider?.unbindAll() }
                worker.shutdown()
            }
        }
    }
}
