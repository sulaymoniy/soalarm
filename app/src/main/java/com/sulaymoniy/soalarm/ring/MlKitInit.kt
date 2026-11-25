package com.sulaymoniy.soalarm.ring

import android.content.Context
import com.google.mlkit.common.sdkinternal.MlKitContext

/**
 * ML Kit normally starts itself from a ContentProvider at app start. When an alarm wakes the
 * process before the phone is unlocked (Direct Boot), that provider does not run and every
 * getClient() throws "MlKitContext has not been initialized". Call this before creating a client.
 */
object MlKitInit {
    fun ensure(context: Context) {
        runCatching { MlKitContext.initializeIfNeeded(context.applicationContext) }
    }
}
