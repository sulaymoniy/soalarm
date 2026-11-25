package com.sulaymoniy.soalarm.run

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Polyline
import java.io.File

/** One-time osmdroid setup: a proper user agent (OSM tile policy) and an app-private cache. */
private fun setUpOsm(context: Context) {
    val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1"
    Configuration.getInstance().apply {
        userAgentValue = "${context.packageName}/$version (Android; osmdroid)"
        osmdroidBasePath = File(context.cacheDir, "osmdroid")
        osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
    }
}

private val Slow = Color(0xFF1B8A92)
private val Fast = Color(0xFF8FF6FF)

/** Water-blue colour, brighter the faster that stretch was (0 → 4.5 m/s ≈ 3:42 /km). */
private fun colorFor(speedMps: Double) = lerp(Slow, Fast, (speedMps / 4.5).toFloat().coerceIn(0f, 1f)).toArgb()

/**
 * The route on an OpenStreetMap map. Only new points are added on each update, so a long
 * run stays cheap to draw. [follow] keeps the latest point centred (live); otherwise the
 * whole route is fitted once (summary).
 */
/** The runner's current position: a peach dot with a white ring. */
private class RunnerDot : org.osmdroid.views.overlay.Overlay() {
    var at: GeoPoint? = null
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: android.graphics.Canvas, map: MapView, shadow: Boolean) {
        val p = at ?: return
        if (shadow) return
        val pt = map.projection.toPixels(p, null)
        val d = map.context.resources.displayMetrics.density
        paint.color = 0x55F4B183
        c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 18 * d, paint)
        paint.color = 0xFFFFFFFF.toInt()
        c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 9 * d, paint)
        paint.color = 0xFFF4B183.toInt()
        c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 7 * d, paint)
    }
}

@Composable
fun RouteMap(points: List<Triple<Double, Double, Double>>, follow: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val drawn = remember { intArrayOf(0) }
    val fitted = remember { booleanArrayOf(false) }
    val dot = remember { RunnerDot() }
    val map = remember {
        setUpOsm(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(16.5)
            overlayManager.tilesOverlay.setColorFilter(nightTileFilter())
            overlayManager.tilesOverlay.loadingBackgroundColor = 0xFF0B1330.toInt()
            overlays.add(CopyrightOverlay(context))
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        map.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            map.onPause()
            map.onDetach()
        }
    }
    AndroidView(
        factory = { ctx ->
            // osmdroid draws tiles outside its bounds while panning: keep it in a clipping box.
            (map.parent as? android.view.ViewGroup)?.removeView(map)
            android.widget.FrameLayout(ctx).apply {
                clipChildren = true
                clipToPadding = true
                clipToOutline = true
                addView(map, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
            }
        },
        modifier = modifier.clipToBounds().semantics { contentDescription = str(R.string.map_of_the_route) },
        update = { _ ->
            val m = map
            if (points.size < drawn[0]) {
                m.overlays.removeAll { it is Polyline }
                drawn[0] = 0
            }
            // Short segments, each coloured by its speed.
            var i = maxOf(1, drawn[0])
            while (i < points.size) {
                val end = minOf(points.size, i + 6)
                val seg = points.subList(i - 1, end)
                m.overlays += Polyline(m).apply {
                    setPoints(seg.map { GeoPoint(it.first, it.second) })
                    outlinePaint.color = colorFor(seg.map { it.third }.average())
                    outlinePaint.strokeWidth = 12f
                    outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                }
                i = end
            }
            drawn[0] = points.size
            val last = points.lastOrNull()
            if (follow && last != null) {
                // Keep the dot on top of the newest route segments.
                m.overlays.remove(dot)
                m.overlays.add(dot)
                dot.at = GeoPoint(last.first, last.second)
                m.controller.setCenter(GeoPoint(last.first, last.second))
            } else if (!follow && points.size >= 2 && !fitted[0]) {
                fitted[0] = true
                val box = BoundingBox.fromGeoPoints(points.map { GeoPoint(it.first, it.second) })
                m.post { m.zoomToBoundingBox(box.increaseByScale(1.3f), false) }
            }
            m.invalidate()
        },
    )
}
