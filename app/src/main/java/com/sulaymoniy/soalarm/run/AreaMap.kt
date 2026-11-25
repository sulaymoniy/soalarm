package com.sulaymoniy.soalarm.run

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.sulaymoniy.soalarm.settings.Prefs
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Overlay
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

/** Where the map opens when there's no location at all yet: Tashkent. */
private val DEFAULT_AREA = GeoPoint(41.3111, 69.2797)

/** "You are here": a peach dot with a white ring and a soft accuracy circle. */
private class HereDot : Overlay() {
    var at: GeoPoint? = null
    var accuracyM = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas, map: MapView, shadow: Boolean) {
        val p = at ?: return
        if (shadow) return
        val pt = map.projection.toPixels(p, null)
        val d = map.context.resources.displayMetrics.density
        val acc = map.projection.metersToPixels(accuracyM, p.latitude, map.zoomLevelDouble)
        if (acc > 10 * d) {
            paint.style = Paint.Style.FILL
            paint.color = 0x26F4B183
            c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), acc, paint)
        }
        paint.color = 0x55F4B183
        c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 16 * d, paint)
        paint.color = 0xFFFFFFFF.toInt()
        c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 8.5f * d, paint)
        paint.color = 0xFFF4B183.toInt()
        c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 6.5f * d, paint)
    }
}

/**
 * Location for the start map: the last known position at once, then a fresh one, then
 * updates while visible. Fused location when Play services are there, plain providers if not.
 */
private class MapLocation(private val context: Context, private val onLocation: (Location) -> Unit) {
    private val play = runCatching { GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS }.getOrDefault(false)
    private var callback: LocationCallback? = null
    private var listener: LocationListener? = null
    private var cancel: CancellationTokenSource? = null

    @SuppressLint("MissingPermission")
    fun start() {
        if (callback != null || listener != null) return
        runCatching {
            if (play) {
                val client = LocationServices.getFusedLocationProviderClient(context)
                client.lastLocation.addOnSuccessListener { it?.let(onLocation) }
                cancel = CancellationTokenSource().also { token ->
                    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, token.token).addOnSuccessListener { it?.let(onLocation) }
                }
                val cb = object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        result.lastLocation?.let(onLocation)
                    }
                }
                client.requestLocationUpdates(
                    LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L).setMinUpdateIntervalMillis(1000L).build(),
                    cb, Looper.getMainLooper(),
                )
                callback = cb
            } else {
                val lm = context.getSystemService(LocationManager::class.java)
                listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                    .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                    .maxByOrNull { it.time }?.let(onLocation)
                val l = LocationListener { onLocation(it) }
                for (p in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
                    runCatching { if (lm.isProviderEnabled(p)) lm.requestLocationUpdates(p, 1000L, 0f, l, Looper.getMainLooper()) }
                }
                listener = l
            }
        }
    }

    fun stop() {
        cancel?.cancel()
        cancel = null
        callback?.let { cb -> runCatching { LocationServices.getFusedLocationProviderClient(context).removeLocationUpdates(cb) } }
        callback = null
        listener?.let { l -> runCatching { context.getSystemService(LocationManager::class.java).removeUpdates(l) } }
        listener = null
    }
}

/**
 * The user's area, darkened to the navy theme. Opens on the last known area (or the default
 * city), never the world. Once [ready] (permission given and location on) it centres on the
 * user at zoom 16 straight away, with no fly-in, and keeps the camera with them until they
 * move the map themselves; [recenter] brings it back. [onFix] says whether there's a position
 * yet; [onAccuracy] reports the latest accuracy (metres) for the GPS signal button.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun AreaMap(
    modifier: Modifier = Modifier,
    ready: Boolean,
    recenter: Int = 0,
    onAccuracy: (Float?) -> Unit = {},
    onFix: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val prefs = remember { Prefs.get(context) }
    val dot = remember { HereDot() }
    val touched = remember { booleanArrayOf(false) }
    val centred = remember { booleanArrayOf(false) }
    val map = remember {
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1"
        Configuration.getInstance().apply {
            userAgentValue = "${context.packageName}/$version (Android; osmdroid)"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
        val saved = prefs.lastMapArea?.let { (lat, lon) -> GeoPoint(lat, lon) }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(if (saved != null) 16.0 else 12.0)
            controller.setCenter(saved ?: DEFAULT_AREA)
            overlayManager.tilesOverlay.setColorFilter(nightTileFilter())
            overlayManager.tilesOverlay.loadingBackgroundColor = 0xFF0B1330.toInt()
            overlayManager.tilesOverlay.loadingLineColor = 0xFF111936.toInt()
            overlays.add(CopyrightOverlay(context))
            overlays.add(dot)
            // Once the user moves the map, new positions move only the dot.
            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_MOVE) touched[0] = true
                false
            }
        }
    }

    fun place(loc: Location) {
        val p = GeoPoint(loc.latitude, loc.longitude)
        val first = dot.at == null
        dot.at = p
        dot.accuracyM = loc.accuracy
        onAccuracy(loc.accuracy)
        if (first) onFix(true)
        if (!touched[0]) {
            if (!centred[0]) {
                map.controller.setZoom(16.0)
                centred[0] = true
            }
            map.controller.setCenter(p)
        }
        if (first) prefs.lastMapArea = loc.latitude to loc.longitude
        map.invalidate()
    }

    val source = remember { MapLocation(context) { place(it) } }
    DisposableEffect(lifecycle, ready) {
        if (!ready) {
            dot.at = null
            onFix(false)
            onAccuracy(null)
            map.invalidate()
        }
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> { map.onResume(); if (ready) source.start() }
                Lifecycle.Event.ON_PAUSE -> { source.stop(); map.onPause() }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        map.onResume()
        if (ready) source.start()
        onDispose {
            lifecycle.removeObserver(observer)
            source.stop()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            dot.at?.let { prefs.lastMapArea = it.latitude to it.longitude }
            map.onPause()
            map.onDetach()
        }
    }
    LaunchedEffect(recenter) {
        if (recenter > 0) {
            touched[0] = false
            dot.at?.let {
                map.controller.setZoom(16.0)
                map.controller.setCenter(it)
            }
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
        }, modifier = modifier.clipToBounds().semantics { contentDescription = if (ready) str(R.string.map_of_your_area_with_your) else str(R.string.map_of_your_area) })
}
