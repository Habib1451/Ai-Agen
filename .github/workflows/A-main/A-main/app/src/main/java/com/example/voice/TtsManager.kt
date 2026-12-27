package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "TtsManager"

class TtsManager(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _isAvailable = MutableStateFlow(false)
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isInitialized = true
            _isAvailable.value = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    _speakingMessageId.value = null
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _speakingMessageId.value = null
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _speakingMessageId.value = null
                }
            })
        } else {
            Log.w(TAG, "TextToSpeech init failed with status=$status")
            _isAvailable.value = false
        }
    }

    fun speak(messageId: Long, rawText: String, languageTag: String) {
        val engine = tts ?: return
        if (!isInitialized) return

        // Toggle off if already reading this message
        if (_speakingMessageId.value == messageId) {
            stop()
            return
        }

        val cleaned = rawText
            .replace(Regex("[•*_`#]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return

        val containsBengali = cleaned.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (containsBengali || languageTag.startsWith("bn")) {
            Locale.forLanguageTag("bn-BD")
        } else {
            Locale.US
        }

        val langResult = engine.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            // Fallback cleanly to India Bengali or English
            val bnIn = engine.setLanguage(Locale.forLanguageTag("bn-IN"))
            if (bnIn == TextToSpeech.LANG_MISSING_DATA ||
                bnIn == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                engine.setLanguage(Locale.US)
            }
        }

        _speakingMessageId.value = messageId
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, messageId.toString())
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping TTS", e)
        }
        _speakingMessageId.value = null
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing TTS", e)
        }
        tts = null
    }
}
