package com.sulaymoniy.soalarm.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.sulaymoniy.soalarm.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AdMob, only in builds made with -Pads=true. Google's consent form (UMP) comes first where the
 * law needs it (EEA, UK, Switzerland); ads load only once consent allows them.
 */
object AdsImpl {
    private const val TAG = "Ads"
    private const val MAX_BANNER_HEIGHT_DP = 100

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _privacy = MutableStateFlow(false)

    /** The user must be able to change their ad consent later (Settings → Privacy shows a row). */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacy.asStateFlow()

    private val started = AtomicBoolean(false)
    private val initialized = AtomicBoolean(false)

    /** Asks for consent if needed (once per app start), then starts the ads SDK. */
    fun start(activity: Activity) {
        if (!started.compareAndSet(false, true)) return
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().apply {
            if (BuildConfig.ADS_EEA_TEST_DEVICE.isNotEmpty()) {
                setConsentDebugSettings(
                    ConsentDebugSettings.Builder(activity)
                        .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                        .addTestDeviceHashedId(testDeviceHash(activity))
                        .build(),
                )
            }
        }.build()
        info.requestConsentInfoUpdate(
            activity, params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    _privacy.value = info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    if (info.canRequestAds()) initialize(activity)
                }
            },
            { error -> Log.w(TAG, "Consent update: ${error.message}") },
        )
        // Consent given on an earlier day: ads can start without waiting for the update.
        if (info.canRequestAds()) initialize(activity)
    }

    /** "self" = this phone (UMP's hash: MD5 of the app's ANDROID_ID, upper case). Testing only. */
    @android.annotation.SuppressLint("HardwareIds")
    private fun testDeviceHash(context: Context): String {
        if (BuildConfig.ADS_EEA_TEST_DEVICE != "self") return BuildConfig.ADS_EEA_TEST_DEVICE
        val id = android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID).orEmpty()
        return java.security.MessageDigest.getInstance("MD5").digest(id.toByteArray()).joinToString("") { "%02X".format(it) }
    }

    private fun initialize(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val app = context.applicationContext
        // Google recommends starting the SDK off the main thread.
        Thread { MobileAds.initialize(app) { _ready.value = true } }.start()
    }

    /** Settings → Privacy → "Ad privacy choices". */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
        }
    }

    /** A small inline banner as wide as the screen allows, at most [MAX_BANNER_HEIGHT_DP] tall. */
    @Composable
    fun Banner(place: AdPlace) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxWidth.value.toInt()
            val context = LocalContext.current
            val view = remember(width) {
                AdView(context).apply {
                    adUnitId = BuildConfig.AD_UNIT_BANNER
                    setAdSize(AdSize.getInlineAdaptiveBannerAdSize(width, MAX_BANNER_HEIGHT_DP))
                    loadAd(AdRequest.Builder().build())
                }
            }
            DisposableEffect(view) { onDispose { view.destroy() } }
            AndroidView({ view }, Modifier.fillMaxWidth())
        }
    }
}
