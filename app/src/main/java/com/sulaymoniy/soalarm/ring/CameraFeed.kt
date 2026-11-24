package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

/**
 * Rear-camera preview plus a frame analyzer (same CameraX setup as the wash and scan screens).
 * There is no front-camera option: challenges never show the selfie camera.
 * [analyze] runs on a background thread and must close the [ImageProxy].
 */
@Composable
fun CameraFeed(
    analyze: (ImageProxy) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentAnalyze by rememberUpdatedState(analyze)
    val currentOnError by rememberUpdatedState(onError)
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val analysis = remember {
        ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
    }

    DisposableEffect(Unit) {
        analysis.setAnalyzer(executor) { proxy ->
            try {
                currentAnalyze(proxy)
            } catch (e: Exception) {
                Log.w("CameraFeed", "Analyzer failed", e)
                proxy.close()
            }
        }
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
            analysis.clearAnalyzer()
            executor.shutdown()
        }
    }

    LaunchedEffect(Unit) {
        try {
            val provider = ProcessCameraProvider.awaitInstance(context)
            val wanted = CameraSelector.DEFAULT_BACK_CAMERA
            if (!provider.hasCamera(wanted)) {
                currentOnError(str(R.string.no_rear_camera_was_found))
                return@LaunchedEffect
            }
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, wanted, preview, analysis)
        } catch (e: Exception) {
            Log.e("CameraFeed", "Camera failed", e)
            currentOnError(str(R.string.the_camera_could_not_start))
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}
