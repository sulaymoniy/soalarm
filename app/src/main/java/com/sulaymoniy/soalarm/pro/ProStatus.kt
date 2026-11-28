package com.sulaymoniy.soalarm.pro

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.edit
import com.sulaymoniy.soalarm.BuildConfig
import com.sulaymoniy.soalarm.alarm.DirectBoot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether SoAlarm Pro is on: the one place every Pro lock asks.
 *
 * Sources, in order:
 * 1. [BuildConfig.BETA_ALL_PRO]: on for beta builds, so every tester has Pro.
 * 2. A Google Play purchase, cached in device-protected storage (readable before the first
 *    unlock, so an alarm never waits for Play). Set by the billing layer (not connected yet).
 * 3. Debug builds: "Simulate free plan" in Settings → Developer, to try the locks.
 *
 * Nothing that keeps an alarm reliable is ever Pro, and a Pro lock never stops an alarm ringing.
 */
object ProStatus {
    private const val PREFS = "pro_status"
    private const val KEY_PURCHASED = "purchased"
    private const val KEY_SIMULATE_FREE = "simulate_free"

    private val _isPro = MutableStateFlow(BuildConfig.BETA_ALL_PRO)
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    @Volatile private var loaded = false

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)

    /** Pro right now (reads the cache the first time). */
    fun isPro(context: Context): Boolean {
        if (!loaded) refresh(context)
        return _isPro.value
    }

    fun refresh(context: Context) {
        val p = prefs(context)
        val simulateFree = BuildConfig.DEBUG && p.getBoolean(KEY_SIMULATE_FREE, false)
        _isPro.value = !simulateFree && (BuildConfig.BETA_ALL_PRO || p.getBoolean(KEY_PURCHASED, false))
        loaded = true
    }

    /** Called by the billing layer when a purchase is confirmed, refunded or expires. */
    fun setPurchased(context: Context, purchased: Boolean) {
        prefs(context).edit { putBoolean(KEY_PURCHASED, purchased) }
        refresh(context)
    }

    fun simulateFree(context: Context): Boolean = prefs(context).getBoolean(KEY_SIMULATE_FREE, false)

    /** Debug builds only: try the app as a free user. */
    fun setSimulateFree(context: Context, on: Boolean) {
        if (!BuildConfig.DEBUG) return
        prefs(context).edit { putBoolean(KEY_SIMULATE_FREE, on) }
        refresh(context)
    }
}

/** Pro, as state for Compose (recomposes when it changes). */
@Composable
fun rememberPro(): Boolean {
    val pro by ProStatus.isPro.collectAsState()
    return pro
}
