package com.example.ui.state

import androidx.annotation.StringRes

enum class SahurMood {
    IDLE,
    POKE_HEAD,
    POKE_BELLY,
    POKE_FEET,
    LISTENING,
    SPEAKING,
    ANGRY,
    SMIRK,
}

enum class BodyZone {
    HEAD,
    BELLY,
    FEET,
}

enum class VoicePitchMode(val ttsPitch: Float, val ttsRate: Float) {
    HIGH(ttsPitch = 1.48f, ttsRate = 1.12f),
    DEEP(ttsPitch = 0.62f, ttsRate = 0.88f),
}

enum class PrankPromptType {
    DEVICE_CONTROL,
    LOCATION,
}

data class PokeBurst(
    val id: Long,
    val text: String,
    val xFraction: Float,
    val yFraction: Float,
    val isCrimson: Boolean = false,
)

data class SahurUiState(
    val mood: SahurMood = SahurMood.IDLE,
    val speechText: String = "",
    @StringRes val speechResId: Int? = null,
    val comboCount: Int = 0,
    val isMuted: Boolean = false,
    val isAutoListenEnabled: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val isMouthOpen: Boolean = false,
    val micRmsLevel: Float = 0f,
    val pitchMode: VoicePitchMode = VoicePitchMode.HIGH,
    val textInput: String = "",
    val micStatusMessageRes: Int? = null,
    val activePrankPrompt: PrankPromptType? = null,
    val isRoomDarkened: Boolean = false,
    val screenShakeTrigger: Int = 0,
    val batSwingTrigger: Int = 0,
    val gazeX: Float = 0f,
    val gazeY: Float = 0f,
    val pokeBursts: List<PokeBurst> = emptyList(),
    val soundWaveTrigger: Int = 0,
)
