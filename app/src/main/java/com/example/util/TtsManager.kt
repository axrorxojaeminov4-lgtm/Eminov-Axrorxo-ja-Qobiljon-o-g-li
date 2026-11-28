package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class TtsState(
    val isReady: Boolean = false,
    val availableEnglishVoices: List<String> = emptyList(),
    val selectedVoice: String = "",
    val error: String? = null
)

class TtsManager(context: Context) {
    private var tts: TextToSpeech? = null
    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val langRes = engine.setLanguage(Locale.US)
                if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.ENGLISH)
                }
                val voices = try {
                    engine.voices
                        ?.filter { it.locale.language.equals("en", ignoreCase = true) }
                        ?.sortedBy { it.name }
                        ?.map { it.name }
                        ?: emptyList()
                } catch (_: Exception) {
                    emptyList()
                }
                _state.value = TtsState(
                    isReady = true,
                    availableEnglishVoices = voices,
                    selectedVoice = engine.voice?.name ?: voices.firstOrNull().orEmpty(),
                    error = null
                )
            } else {
                _state.value = TtsState(
                    isReady = false,
                    error = "Device speech engine unavailable"
                )
            }
        }
    }

    fun speak(
        text: String,
        speed: Float = 1.0f,
        voiceName: String = "",
        enabled: Boolean = true
    ) {
        if (!enabled || text.isBlank()) return
        val engine = tts ?: return
        if (!_state.value.isReady) return

        if (voiceName.isNotBlank()) {
            try {
                val match: Voice? = engine.voices?.firstOrNull { it.name == voiceName }
                if (match != null) {
                    engine.voice = match
                }
            } catch (_: Exception) {
                // Fallback to default voice
            }
        }
        engine.setSpeechRate(speed.coerceIn(0.4f, 1.8f))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lexi_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
