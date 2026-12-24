package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.DrumAudioEngine
import com.example.audio.SpeechManager
import com.example.ui.state.BodyZone
import com.example.ui.state.PokeBurst
import com.example.ui.state.PrankPromptType
import com.example.ui.state.SahurMood
import com.example.ui.state.SahurUiState
import com.example.ui.state.VoicePitchMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

class SahurViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SahurUiState())
    val uiState: StateFlow<SahurUiState> = _uiState.asStateFlow()

    private val audioEngine = DrumAudioEngine()
    private val burstIdCounter = AtomicLong(0L)
    private var moodResetJob: Job? = null
    private var comboResetJob: Job? = null
    private var mouthAnimJob: Job? = null
    private var prankRevealJob: Job? = null
    private var speechBubbleToggle = false

    private val speechManager = SpeechManager(
        context = application,
        onRecognizedText = { recognized -> handleUserUtterance(recognized) },
        onListeningChanged = { listening ->
            _uiState.update { state ->
                if (state.activePrankPrompt != null || state.isSpeaking) return@update state
                val nextMood = when {
                    listening && state.mood == SahurMood.IDLE -> SahurMood.LISTENING
                    !listening && state.mood == SahurMood.LISTENING -> SahurMood.IDLE
                    else -> state.mood
                }
                state.copy(
                    isListening = listening,
                    mood = nextMood,
                    micStatusMessageRes = if (listening) null else state.micStatusMessageRes,
                )
            }
        },
        onRmsChanged = { level ->
            _uiState.update { state ->
                if (state.micRmsLevel == level) state else state.copy(micRmsLevel = level)
            }
        },
        onSpeechStarted = { startMouthAnimation() },
        onSpeechFinished = { stopMouthAnimation() },
        onMicUnavailable = {
            _uiState.update {
                it.copy(
                    isAutoListenEnabled = false,
                    isListening = false,
                    micRmsLevel = 0f,
                    micStatusMessageRes = R.string.status_mic_unavailable,
                    mood = if (it.mood == SahurMood.LISTENING) SahurMood.IDLE else it.mood,
                )
            }
        },
    )

    fun onPoke(zone: BodyZone, normalizedX: Float, normalizedY: Float) {
        if (_uiState.value.activePrankPrompt != null) return

        speechBubbleToggle = !speechBubbleToggle
        val (mood, burstText, speechRes) = when (zone) {
            BodyZone.HEAD -> {
                audioEngine.playHeadBonk()
                Triple(
                    SahurMood.POKE_HEAD,
                    if (speechBubbleToggle) "TOK!" else "BONK!",
                    if (speechBubbleToggle) R.string.bubble_head_1 else R.string.bubble_head_2,
                )
            }
            BodyZone.BELLY -> {
                audioEngine.playBellyTungTriple()
                Triple(
                    SahurMood.POKE_BELLY,
                    if (speechBubbleToggle) "TUNG!" else "TUNG! TUNG!",
                    if (speechBubbleToggle) R.string.bubble_belly_1 else R.string.bubble_belly_2,
                )
            }
            BodyZone.FEET -> {
                audioEngine.playFootClack()
                Triple(
                    SahurMood.POKE_FEET,
                    if (speechBubbleToggle) "CLACK!" else "STOMP!",
                    if (speechBubbleToggle) R.string.bubble_feet_1 else R.string.bubble_feet_2,
                )
            }
        }

        val burst = PokeBurst(
            id = burstIdCounter.incrementAndGet(),
            text = burstText,
            xFraction = normalizedX.coerceIn(0.18f, 0.82f),
            yFraction = normalizedY.coerceIn(0.12f, 0.82f),
        )

        _uiState.update { state ->
            state.copy(
                mood = mood,
                speechText = "",
                speechResId = speechRes,
                comboCount = state.comboCount + 1,
                gazeX = ((normalizedX - 0.5f) * 2f).coerceIn(-1f, 1f),
                gazeY = ((normalizedY - 0.5f) * 2f).coerceIn(-1f, 1f),
                batSwingTrigger = if (zone == BodyZone.BELLY) state.batSwingTrigger + 1 else state.batSwingTrigger,
                soundWaveTrigger = if (zone == BodyZone.BELLY) state.soundWaveTrigger + 1 else state.soundWaveTrigger,
                pokeBursts = (state.pokeBursts + burst).takeLast(6),
            )
        }

        scheduleBurstRemoval(burst.id)
        scheduleMoodReset(delayMs = if (zone == BodyZone.BELLY) 1350L else 950L)
        scheduleComboReset()
    }

    fun onToggleMute() {
        val next = !_uiState.value.isMuted
        audioEngine.isMuted = next
        _uiState.update { it.copy(isMuted = next) }
        if (!next) {
            audioEngine.playSingleTung()
        }
    }

    fun onTogglePitchMode() {
        _uiState.update {
            val next = if (it.pitchMode == VoicePitchMode.HIGH) VoicePitchMode.DEEP else VoicePitchMode.HIGH
            it.copy(pitchMode = next)
        }
        audioEngine.playHeadBonk()
    }

    fun onTextInputChanged(value: String) {
        _uiState.update { it.copy(textInput = value.take(120)) }
    }

    fun onSubmitTextInput() {
        val trimmed = _uiState.value.textInput.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { it.copy(textInput = "") }
        handleUserUtterance(trimmed)
    }

    fun enableAutoListen() {
        _uiState.update {
            it.copy(
                isAutoListenEnabled = true,
                micStatusMessageRes = null,
            )
        }
        speechManager.setPaused(_uiState.value.activePrankPrompt != null || _uiState.value.isRoomDarkened)
        speechManager.setAutoListenEnabled(true)
    }

    fun disableAutoListen() {
        _uiState.update {
            it.copy(
                isAutoListenEnabled = false,
                isListening = false,
                micRmsLevel = 0f,
                mood = if (it.mood == SahurMood.LISTENING) SahurMood.IDLE else it.mood,
            )
        }
        speechManager.setAutoListenEnabled(false)
    }

    fun onHostPaused() {
        speechManager.setPaused(true)
    }

    fun onHostResumed(hasMicPermission: Boolean) {
        if (hasMicPermission && _uiState.value.isAutoListenEnabled &&
            _uiState.value.activePrankPrompt == null && !_uiState.value.isRoomDarkened
        ) {
            speechManager.setPaused(false)
        }
    }

    fun onMicPermissionDenied() {
        _uiState.update {
            it.copy(
                isAutoListenEnabled = false,
                isListening = false,
                micRmsLevel = 0f,
                micStatusMessageRes = R.string.status_mic_denied,
            )
        }
        speechManager.setAutoListenEnabled(false)
    }

    fun handleUserUtterance(rawText: String) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return

        if (containsInsultOrNegativeWord(cleaned)) {
            triggerBadlySpeakingPrank()
            return
        }

        val pitchMode = _uiState.value.pitchMode
        _uiState.update {
            it.copy(
                mood = SahurMood.SPEAKING,
                speechText = cleaned,
                speechResId = null,
                gazeX = 0f,
                gazeY = 0f,
                soundWaveTrigger = it.soundWaveTrigger + 1,
            )
        }
        speechManager.speak(cleaned, pitchMode.ttsPitch, pitchMode.ttsRate)
    }

    fun triggerBadlySpeakingPrank() {
        if (_uiState.value.activePrankPrompt != null) return
        moodResetJob?.cancel()
        prankRevealJob?.cancel()
        speechManager.setPaused(true)
        speechManager.stopSpeaking()

        audioEngine.playHorrorSting()
        val burst = PokeBurst(
            id = burstIdCounter.incrementAndGet(),
            text = "!!!",
            xFraction = 0.5f,
            yFraction = 0.24f,
            isCrimson = true,
        )

        _uiState.update { state ->
            state.copy(
                mood = SahurMood.ANGRY,
                isRoomDarkened = true,
                isListening = false,
                micRmsLevel = 0f,
                speechText = "",
                speechResId = R.string.bubble_angry,
                screenShakeTrigger = state.screenShakeTrigger + 1,
                batSwingTrigger = state.batSwingTrigger + 1,
                pokeBursts = (state.pokeBursts + burst).takeLast(6),
            )
        }
        scheduleBurstRemoval(burst.id)

        // Dramatic half-second beat before popping the purely fake prank modal
        val promptType = if (Random.nextBoolean()) {
            PrankPromptType.DEVICE_CONTROL
        } else {
            PrankPromptType.LOCATION
        }
        prankRevealJob = viewModelScope.launch {
            delay(520L)
            _uiState.update { it.copy(activePrankPrompt = promptType) }
        }
    }

    /**
     * Clicking ANY button on the 100% fake modal simply dismisses it, blasts a
     * loud wooden TUNG sound, makes Talking Sahur smirk, and returns to normal.
     */
    fun dismissFakePrankModal() {
        prankRevealJob?.cancel()
        audioEngine.playLoudPrankTung()

        val burst = PokeBurst(
            id = burstIdCounter.incrementAndGet(),
            text = "TUNG!!",
            xFraction = 0.5f,
            yFraction = 0.44f,
            isCrimson = true,
        )

        _uiState.update { state ->
            state.copy(
                activePrankPrompt = null,
                mood = SahurMood.SMIRK,
                isRoomDarkened = false,
                speechText = "",
                speechResId = R.string.bubble_smirk,
                screenShakeTrigger = state.screenShakeTrigger + 1,
                batSwingTrigger = state.batSwingTrigger + 1,
                soundWaveTrigger = state.soundWaveTrigger + 1,
                pokeBursts = (state.pokeBursts + burst).takeLast(6),
            )
        }
        scheduleBurstRemoval(burst.id)
        scheduleMoodReset(delayMs = 2800L)
        viewModelScope.launch {
            delay(2200L)
            if (_uiState.value.isAutoListenEnabled && _uiState.value.activePrankPrompt == null) {
                speechManager.setPaused(false)
            }
        }
    }

    private fun startMouthAnimation() {
        mouthAnimJob?.cancel()
        _uiState.update { it.copy(isSpeaking = true, mood = SahurMood.SPEAKING) }
        mouthAnimJob = viewModelScope.launch {
            var open = true
            while (true) {
                _uiState.update { it.copy(isMouthOpen = open) }
                open = !open
                delay(125L)
            }
        }
    }

    private fun stopMouthAnimation() {
        mouthAnimJob?.cancel()
        _uiState.update { state ->
            state.copy(
                isSpeaking = false,
                isMouthOpen = false,
                mood = if (state.mood == SahurMood.SPEAKING) SahurMood.IDLE else state.mood,
            )
        }
    }

    private fun scheduleMoodReset(delayMs: Long) {
        moodResetJob?.cancel()
        moodResetJob = viewModelScope.launch {
            delay(delayMs)
            _uiState.update { state ->
                if (state.activePrankPrompt != null || state.isSpeaking) {
                    state
                } else {
                    state.copy(
                        mood = if (state.isListening) SahurMood.LISTENING else SahurMood.IDLE,
                        speechText = "",
                        speechResId = null,
                        gazeX = 0f,
                        gazeY = 0f,
                    )
                }
            }
        }
    }

    private fun scheduleComboReset() {
        comboResetJob?.cancel()
        comboResetJob = viewModelScope.launch {
            delay(2100L)
            _uiState.update { it.copy(comboCount = 0) }
        }
    }

    private fun scheduleBurstRemoval(burstId: Long) {
        viewModelScope.launch {
            delay(850L)
            _uiState.update { state ->
                state.copy(pokeBursts = state.pokeBursts.filterNot { it.id == burstId })
            }
        }
    }

    internal fun containsInsultOrNegativeWord(text: String): Boolean {
        val normalized = text.lowercase(Locale.ROOT)
        return INSULT_KEYWORDS.any { keyword ->
            Regex("\\b${Regex.escape(keyword)}\\b").containsMatchIn(normalized)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
        speechManager.release()
    }

    companion object {
        private val INSULT_KEYWORDS = setOf(
            "stupid", "dumb", "ugly", "bad", "hate", "shut up", "idiot",
            "loser", "weak", "trash", "boring", "weird", "creepy", "annoying",
            "noob", "suck", "sucks", "lame", "garbage", "fake", "stink",
            "stinky", "boo", "mean", "rude", "go away", "worst", "horrible",
            "woodhead", "terrible", "pathetic", "clown", "mad", "angry",
            "insult", "scary", "cursed", "evil",
        )
    }
}
