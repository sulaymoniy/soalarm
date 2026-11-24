package com.sulaymoniy.soalarm.run

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File

/**
 * Turns OpenStreetMap tiles into the pre-dawn navy: greyscale, then tinted dark blue.
 * (Each row: R, G, B, A, offset.)
 */
fun nightTileFilter(): ColorMatrixColorFilter = ColorMatrixColorFilter(
    ColorMatrix(
        floatArrayOf(
            0.075f, 0.177f, 0.033f, 0f, 8f,
            0.090f, 0.177f, 0.040f, 0f, 14f,
            0.135f, 0.265f, 0.050f, 0f, 40f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** A peach "you are here" dot with a white ring. */
private fun hereDot(sizePx: Int): Bitmap {
    val b = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0x55F4B183
    c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, p)
    p.color = 0xFFFFFFFF.toInt()
    c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.26f, p)
    p.color = 0xFFF4B183.toInt()
    c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.2f, p)
    return b
}

/** The dot overlay with a soft peach accuracy circle. */
private class HereOverlay(context: android.content.Context, map: MapView) : MyLocationNewOverlay(GpsMyLocationProvider(context), map) {
    init {
        mCirclePaint.color = 0x33F4B183
        mCirclePaint.isAntiAlias = true
        isDrawAccuracyEnabled = true
    }
}

/**
 * The user's area, darkened to the navy theme, with a "you are here" dot and accuracy circle
 * once [ready] (permission given and location on). It centres on the first fix (zoom 16) and
 * again whenever [recenter] changes. GPS runs only while this screen is visible.
 * [onAccuracy] reports the latest fix accuracy (metres) for the GPS signal button.
 */
@Composable
fun AreaMap(modifier: Modifier = Modifier, ready: Boolean, recenter: Int = 0, onAccuracy: (Float?) -> Unit = {}) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val map = remember {
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1"
        Configuration.getInstance().apply {
            userAgentValue = "${context.packageName}/$version (Android; osmdroid)"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(3.0)
            overlayManager.tilesOverlay.setColorFilter(nightTileFilter())
            overlayManager.tilesOverlay.loadingBackgroundColor = 0xFF0B1330.toInt()
            overlayManager.tilesOverlay.loadingLineColor = 0xFF111936.toInt()
            overlays.add(CopyrightOverlay(context))
        }
    }
    // Created when location becomes available (no need to leave the screen), removed when not.
    val here = remember(ready) {
        if (!ready) null else HereOverlay(context, map).apply {
            val dot = hereDot((40 * context.resources.displayMetrics.density).toInt())
            setPersonIcon(dot)
            setDirectionIcon(dot)
            setPersonAnchor(0.5f, 0.5f)
            setDirectionAnchor(0.5f, 0.5f)
            runOnFirstFix { map.post { myLocation?.let { map.controller.animateTo(it, 16.0, 700L) } } }
            map.overlays.add(this)
        }
    }
    DisposableEffect(lifecycle, here) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> { map.onResume(); here?.enableMyLocation() }
                Lifecycle.Event.ON_PAUSE -> { here?.disableMyLocation(); map.onPause() }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        map.onResume()
        here?.enableMyLocation()
        onDispose {
            lifecycle.removeObserver(observer)
            here?.disableMyLocation()
            here?.let { map.overlays.remove(it) }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }
    LaunchedEffect(recenter) {
        if (recenter > 0) here?.myLocation?.let { map.controller.animateTo(it, 16.0, 600L) }
    }
    // GPS signal for the little button (polled while visible).
    LaunchedEffect(here) {
        while (true) {
            onAccuracy(here?.lastFix?.accuracy)
            delay(2000)
        }
    }
    AndroidView(factory = { map }, modifier = modifier.semantics { contentDescription = if (ready) "Map of your area, with your position" else "Map" })
}
