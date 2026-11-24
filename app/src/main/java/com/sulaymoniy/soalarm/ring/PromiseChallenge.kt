package com.sulaymoniy.soalarm.ring

import android.Manifest
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.alarm.ChallengeAudio
import com.sulaymoniy.soalarm.alarm.PromiseStore
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.data.Challenge
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.ln

/**
 * Two parts, because people go back to bed in the dark: (1) the room must be bright
 * (> [MIN_LUX] for [HOLD_MS]), (2) the user says today's promise out loud while it stays bright.
 */
object PromiseChallenge : ChallengeKind {
    override val type = Challenge.PROMISE
    override val title = "Say your promise"
    override val permissions = listOf(Manifest.permission.RECORD_AUDIO)

    const val MIN_LUX = 50f
    const val HOLD_MS = 3_000L

    /** Hidden entirely in the editor when the phone can't recognise speech. */
    fun speechAvailable(context: Context) = SpeechRecognizer.isRecognitionAvailable(context)

    override fun hiddenOn(context: Context) = !speechAvailable(context)

    override fun unavailableReason(context: Context): String? = when {
        !speechAvailable(context) -> "Speech recognition isn't available on this phone."
        context.getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_LIGHT) == null ->
            "This phone has no light sensor."
        else -> null
    }

    override fun note(context: Context) = "Turn on the light, then say tomorrow's promise out loud."

    private enum class Step { LIGHT, SPEAK }

    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) {
        val context = LocalContext.current
        val phrase = remember { PromiseMatch.phrase(PromiseStore.today(context), extras.label) }
        var lux by remember { mutableFloatStateOf(0f) }
        var brightSince by remember { mutableLongStateOf(0L) }
        var step by remember { mutableStateOf(Step.LIGHT) }
        var listening by remember { mutableStateOf(false) }
        var heard by remember { mutableStateOf<String?>(null) }
        var message by remember { mutableStateOf<String?>(null) }
        var bestScore by remember { mutableFloatStateOf(0f) }
        val currentOnPassed by rememberUpdatedState(onPassed)

        // Light sensor.
        DisposableEffect(Unit) {
            val sm = context.getSystemService(SensorManager::class.java)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    lux = event.values[0]
                    val now = SystemClock.elapsedRealtime()
                    if (lux > MIN_LUX) {
                        if (brightSince == 0L) brightSince = now
                    } else {
                        brightSince = 0L
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sm.getDefaultSensor(Sensor.TYPE_LIGHT)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            onDispose { sm.unregisterListener(listener) }
        }

        val recognizer = remember { runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull() }
        DisposableEffect(Unit) {
            onDispose {
                ChallengeAudio.setListening(false)
                runCatching { recognizer?.destroy() }
            }
        }

        fun stopListening() {
            if (listening) runCatching { recognizer?.cancel() }
            listening = false
            ChallengeAudio.setListening(false)
        }

        fun listen() {
            val r = recognizer ?: run { message = "Speech recognition couldn't start."; return }
            heard = null
            message = null
            r.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    listening = false
                    ChallengeAudio.setListening(false)
                    val guesses = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    heard = guesses.firstOrNull()
                    bestScore = guesses.maxOfOrNull { PromiseMatch.similarity(phrase, it) }?.toFloat() ?: 0f
                    if (PromiseMatch.matches(phrase, guesses)) currentOnPassed() else message = "Not quite. Tap the mic and say it again."
                }

                override fun onError(error: Int) {
                    listening = false
                    ChallengeAudio.setListening(false)
                    message = "Didn't catch that. Tap the mic and try again."
                }

                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            // The alarm goes almost silent while listening, so it doesn't drown the voice.
            ChallengeAudio.setListening(true)
            listening = true
            runCatching { r.startListening(intent) }.onFailure {
                listening = false
                ChallengeAudio.setListening(false)
                message = "Speech recognition couldn't start."
            }
        }

        // Step logic: light held for 3 s → speak; light lost while speaking → back to light.
        LaunchedEffect(Unit) {
            while (true) {
                val brightFor = if (brightSince == 0L) 0L else SystemClock.elapsedRealtime() - brightSince
                if (step == Step.LIGHT && brightFor >= HOLD_MS) {
                    step = Step.SPEAK
                    listen()
                } else if (step == Step.SPEAK && lux <= MIN_LUX) {
                    stopListening()
                    step = Step.LIGHT
                    message = "Too dark again. Keep the light on."
                }
                delay(200)
            }
        }

        val debug = if (testMode) {
            String.format(Locale.US, "lux %.0f  step %s  listening %b  best %.2f\nheard: %s", lux, step, listening, bestScore, heard ?: "—")
        } else {
            null
        }

        ChallengeScaffold(title = "Say your promise in the light", debug = debug, onCantDo = onCantDo, ripples = true) {
            when (step) {
                Step.LIGHT -> {
                    Text("💡", fontSize = 72.sp)
                    Text(
                        "Turn on the light or open the curtains",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    // Log scale so dim rooms still move the bar.
                    val level = (ln(1f + lux) / ln(1f + MIN_LUX * 4)).coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = { level }, modifier = Modifier.fillMaxWidth().height(12.dp))
                    Text(
                        if (lux > MIN_LUX) "Bright enough. Hold it…" else "Brightness: ${lux.toInt()} lux (need ${MIN_LUX.toInt()})",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Step.SPEAK -> {
                    Text("Say this out loud:", style = MaterialTheme.typography.titleMedium)
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            "“$phrase”",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                    if (listening) {
                        Text("🎙️ Listening…", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Button(onClick = ::listen, modifier = Modifier.height(56.dp)) { Text("🎙️  Tap and speak") }
                    }
                    heard?.let { Text("I heard: “$it”", textAlign = TextAlign.Center) }
                }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        }
    }
}
