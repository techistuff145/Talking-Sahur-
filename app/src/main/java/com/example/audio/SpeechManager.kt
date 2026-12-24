package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/**
 * Crash-hardened hands-free Talking Tom style audio loop using Android
 * SpeechRecognizer + TextToSpeech.
 *
 * Key stability safeguards:
 * - Passes EXTRA_LANGUAGE as a String (toLanguageTag), never a Locale object.
 * - Filters NaN/Infinity and throttles onRmsChanged before sending to Compose.
 * - Never destroys SpeechRecognizer synchronously inside a RecognitionListener callback.
 * - Marshals all callbacks onto the main thread and guards against missing services.
 */
class SpeechManager(
    context: Context,
    private val onRecognizedText: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onSpeechStarted: () -> Unit,
    private val onSpeechFinished: () -> Unit,
    private val onMicUnavailable: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private var autoListenActive = false
    private var isSpeakingNow = false
    private var isPausedByCaller = false
    private var isListeningNow = false
    private var consecutiveHardErrors = 0
    private var isReleased = false
    private var lastRmsDispatchMs = 0L

    private val restartRunnable = Runnable {
        if (canStartListeningNow()) {
            startSingleListenSession()
        }
    }

    init {
        mainHandler.post {
            if (isReleased) return@post
            try {
                tts = TextToSpeech(appContext) { status ->
                    if (isReleased) return@TextToSpeech
                    try {
                        if (status == TextToSpeech.SUCCESS) {
                            val res = tts?.setLanguage(Locale.US)
                            isTtsReady = res != TextToSpeech.LANG_MISSING_DATA &&
                                res != TextToSpeech.LANG_NOT_SUPPORTED
                            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {
                                    mainHandler.post {
                                        if (isReleased) return@post
                                        isSpeakingNow = true
                                        onSpeechStarted()
                                    }
                                }

                                override fun onDone(utteranceId: String?) {
                                    mainHandler.post { handleTtsFinished() }
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    mainHandler.post { handleTtsFinished() }
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    mainHandler.post { handleTtsFinished() }
                                }
                            })
                        }
                    } catch (_: Throwable) {
                        isTtsReady = false
                    }
                }
            } catch (_: Throwable) {
                tts = null
                isTtsReady = false
            }
        }
    }

    fun isRecognitionAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (_: Throwable) {
            false
        }
    }

    fun setAutoListenEnabled(enabled: Boolean) {
        mainHandler.post {
            if (isReleased) return@post
            autoListenActive = enabled
            consecutiveHardErrors = 0
            if (enabled) {
                if (!isRecognitionAvailable()) {
                    autoListenActive = false
                    onMicUnavailable()
                    return@post
                }
                scheduleRestart(240L)
            } else {
                mainHandler.removeCallbacks(restartRunnable)
                destroyRecognizerNow()
                updateListeningState(false)
                onRmsChanged(0f)
            }
        }
    }

    fun setPaused(paused: Boolean) {
        mainHandler.post {
            if (isReleased) return@post
            isPausedByCaller = paused
            if (paused) {
                mainHandler.removeCallbacks(restartRunnable)
                destroyRecognizerNow()
                updateListeningState(false)
                onRmsChanged(0f)
            } else {
                scheduleRestart(480L)
            }
        }
    }

    fun speak(text: String, pitch: Float, rate: Float) {
        if (text.isBlank()) return
        mainHandler.post {
            if (isReleased) return@post
            mainHandler.removeCallbacks(restartRunnable)
            destroyRecognizerNow()
            updateListeningState(false)
            onRmsChanged(0f)

            isSpeakingNow = true
            if (!isTtsReady || tts == null) {
                onSpeechStarted()
                val fakeDurationMs = (text.length * 65L).coerceIn(900L, 2400L)
                mainHandler.postDelayed({ handleTtsFinished() }, fakeDurationMs)
                return@post
            }
            try {
                val engine = tts ?: run {
                    handleTtsFinished()
                    return@post
                }
                engine.setPitch(pitch.coerceIn(0.45f, 1.85f))
                engine.setSpeechRate(rate.coerceIn(0.6f, 1.55f))
                val utteranceId = UUID.randomUUID().toString()
                val status = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                if (status == TextToSpeech.ERROR) {
                    handleTtsFinished()
                }
            } catch (_: Throwable) {
                handleTtsFinished()
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            if (isReleased) return@post
            try {
                tts?.stop()
            } catch (_: Throwable) {
            }
            if (isSpeakingNow) {
                isSpeakingNow = false
                onSpeechFinished()
            }
        }
    }

    private fun handleTtsFinished() {
        if (isReleased) return
        isSpeakingNow = false
        onSpeechFinished()
        scheduleRestart(600L)
    }

    private fun canStartListeningNow(): Boolean {
        return !isReleased && autoListenActive && !isPausedByCaller && !isSpeakingNow && !isListeningNow
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (!isReleased && autoListenActive && !isPausedByCaller && !isSpeakingNow) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun startSingleListenSession() {
        if (!canStartListeningNow()) return
        if (!isRecognitionAvailable()) {
            autoListenActive = false
            onMicUnavailable()
            return
        }

        destroyRecognizerNow()
        val recognizer = try {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        } catch (_: Throwable) {
            null
        }

        if (recognizer == null) {
            autoListenActive = false
            onMicUnavailable()
            return
        }

        speechRecognizer = recognizer
        try {
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    mainHandler.post {
                        if (!isReleased) updateListeningState(true)
                    }
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    if (isReleased || !rmsdB.isFinite()) return
                    val now = SystemClock.uptimeMillis()
                    if (now - lastRmsDispatchMs < 65L) return
                    lastRmsDispatchMs = now
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    if (!normalized.isFinite()) return
                    mainHandler.post {
                        if (!isReleased) onRmsChanged(normalized)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    mainHandler.post {
                        if (!isReleased) {
                            updateListeningState(false)
                            onRmsChanged(0f)
                        }
                    }
                }

                override fun onError(error: Int) {
                    // Defer cleanup/restart off the binder callback frame to avoid native crashes
                    mainHandler.post {
                        if (isReleased) return@post
                        updateListeningState(false)
                        onRmsChanged(0f)
                        when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                autoListenActive = false
                                destroyRecognizerNow()
                                onMicUnavailable()
                            }
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                consecutiveHardErrors = 0
                                scheduleRestart(550L)
                            }
                            else -> {
                                consecutiveHardErrors += 1
                                destroyRecognizerNow()
                                if (consecutiveHardErrors >= 3) {
                                    autoListenActive = false
                                    onMicUnavailable()
                                } else {
                                    scheduleRestart(1200L)
                                }
                            }
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = try {
                        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    } catch (_: Throwable) {
                        null
                    }
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    mainHandler.post {
                        if (isReleased) return@post
                        consecutiveHardErrors = 0
                        updateListeningState(false)
                        onRmsChanged(0f)
                        if (text.isNotEmpty()) {
                            onRecognizedText(text)
                            if (!isSpeakingNow && !isPausedByCaller) {
                                scheduleRestart(750L)
                            }
                        } else {
                            scheduleRestart(480L)
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val languageTag = try {
                Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
            } catch (_: Throwable) {
                "en-US"
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                // Must be a String language tag, NOT a Locale object
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
            }

            updateListeningState(true)
            recognizer.startListening(intent)
        } catch (_: Throwable) {
            updateListeningState(false)
            destroyRecognizerNow()
            consecutiveHardErrors += 1
            if (consecutiveHardErrors >= 3) {
                autoListenActive = false
                onMicUnavailable()
            } else {
                scheduleRestart(1200L)
            }
        }
    }

    private fun updateListeningState(listening: Boolean) {
        if (isListeningNow != listening) {
            isListeningNow = listening
            onListeningChanged(listening)
        }
    }

    private fun destroyRecognizerNow() {
        val current = speechRecognizer
        speechRecognizer = null
        if (current != null) {
            try {
                current.cancel()
            } catch (_: Throwable) {
            }
            try {
                current.destroy()
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        isReleased = true
        autoListenActive = false
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizerNow()
        val engine = tts
        tts = null
        if (engine != null) {
            try {
                engine.stop()
            } catch (_: Throwable) {
            }
            try {
                engine.shutdown()
            } catch (_: Throwable) {
            }
        }
    }
}
