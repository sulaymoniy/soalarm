package com.sulaymoniy.soalarm.run

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority

/** Live location state for the map: permission and the phone's location switch. */
class LocationStatus(context: Context) {
    private val app = context.applicationContext
    var allowed by mutableStateOf(false)
        private set
    var on by mutableStateOf(false)
        private set
    val ready get() = allowed && on

    fun refresh() {
        allowed = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        on = LocationManagerCompat.isLocationEnabled(app.getSystemService(LocationManager::class.java))
    }

    init {
        refresh()
    }
}

/**
 * Location status that reacts at once: to the location switch (PROVIDERS_CHANGED), to coming
 * back to the screen, and to [LocationActions] results.
 */
@Composable
fun rememberLocationStatus(): LocationStatus {
    val context = LocalContext.current
    val status = remember { LocationStatus(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = status.refresh()
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) status.refresh() }
        lifecycle.addObserver(observer)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            lifecycle.removeObserver(observer)
        }
    }
    return status
}

/** "Allow location" and "Turn on" actions for [status]. */
class LocationActions(val askPermission: () -> Unit, val turnOn: () -> Unit)

@Composable
fun rememberLocationActions(status: LocationStatus): LocationActions {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { status.refresh() }
    val resolve = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { status.refresh() }
    return remember {
        LocationActions(
            askPermission = { permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
            turnOn = {
                val openSettings = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                runCatching {
                    val request = LocationSettingsRequest.Builder()
                        .addLocationRequest(LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L).build())
                        .setAlwaysShow(true)
                        .build()
                    LocationServices.getSettingsClient(context).checkLocationSettings(request)
                        .addOnSuccessListener { status.refresh() }
                        .addOnFailureListener { e ->
                            if (e is ResolvableApiException) {
                                runCatching { resolve.launch(IntentSenderRequest.Builder(e.resolution).build()) }.onFailure { openSettings() }
                            } else {
                                openSettings()
                            }
                        }
                }.onFailure { openSettings() }
            },
        )
    }
}
