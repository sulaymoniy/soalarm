package com.sulaymoniy.soalarm.alarm

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/**
 * Says the time and/or the alarm's name (Pro) while the alarm rings, on the alarm stream,
 * in the app's language. Speech only adds to the alarm: if the phone has no voice for the
 * language, or speech isn't ready (e.g. before the first unlock), it stays quiet and the
 * alarm sound plays as always.
 */
class RingVoice(context: Context, private val locale: Locale) {
    @Volatile private var ready = false
    private val tts: TextToSpeech? = runCatching {
        TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS && languageOk()
        }
    }.onFailure { Log.w(TAG, "No text-to-speech", it) }.getOrNull()?.apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
    }

    private fun languageOk(): Boolean {
        val t = tts ?: return false
        val r = runCatching { t.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
    }

    fun say(text: String) {
        if (!ready) return
        runCatching { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ring") }
    }

    fun release() {
        runCatching { tts?.stop(); tts?.shutdown() }
    }

    private companion object {
        const val TAG = "RingVoice"
    }
}
