package com.sulaymoniy.soalarm.ads

import android.app.Activity
import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Builds without ads (the default): no ads SDK, nothing shown, nothing asked. */
object AdsImpl {
    val ready: StateFlow<Boolean> = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = MutableStateFlow(false)

    fun start(activity: Activity) = Unit

    fun showPrivacyOptions(activity: Activity) = Unit

    @Composable
    fun Banner(place: AdPlace) = Unit
}
