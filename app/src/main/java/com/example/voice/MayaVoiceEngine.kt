package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.core.MayaLanguageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "MayaVoiceEngine"

class MayaVoiceEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var currentVoicePitch = 1.12f
    private var currentVoiceRate = 1.0f
    private var activeLocaleTag = "en-IN"
    private var isWakeMode = false
    private var wakeWordPhrase = "maya"
    private var continuousRestartPending = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isWakeListening = MutableStateFlow(false)
    val isWakeListening: StateFlow<Boolean> = _isWakeListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _selectedVoiceName = MutableStateFlow("System Default")
    val selectedVoiceName: StateFlow<String> = _selectedVoiceName.asStateFlow()

    var onFinalTranscript: ((String) -> Unit)? = null
    var onWakeTriggered: ((trailingCommand: String) -> Unit)? = null
    var onSpeechFinished: (() -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                applyFemaleVoice(activeLocaleTag)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        mainHandler.post { onSpeechFinished?.invoke() }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        mainHandler.post { onSpeechFinished?.invoke() }
                    }
                })
            } else {
                Log.w(TAG, "TextToSpeech init failed with status $status")
            }
        }
    }

    fun updateVoicePreferences(
        languageMode: MayaLanguageMode,
        pitch: Float,
        rate: Float,
        wakePhrase: String
    ) {
        activeLocaleTag = languageMode.localeTag
        currentVoicePitch = pitch.coerceIn(0.75f, 1.45f)
        currentVoiceRate = rate.coerceIn(0.7f, 1.4f)
        wakeWordPhrase = wakePhrase.trim().lowercase().ifBlank { "maya" }
        if (ttsReady) {
            applyFemaleVoice(activeLocaleTag)
        }
    }

    private fun applyFemaleVoice(localeTag: String) {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(localeTag)
        engine.language = locale
        engine.setPitch(currentVoicePitch)
        engine.setSpeechRate(currentVoiceRate)

        val voices = try {
            engine.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }

        val femaleHints = listOf("female", "sfg", "ene", "hie", "f-", "wavenet-a", "wavenet-d", "network")
        val scored = voices
            .filter { v -> !v.name.contains("male", ignoreCase = true) || v.name.contains("female", ignoreCase = true) }
            .sortedByDescending { v -> scoreVoice(v, locale, femaleHints) }

        val chosen = scored.firstOrNull()
        if (chosen != null) {
            engine.voice = chosen
            _selectedVoiceName.value = chosen.name
        }
    }

    private fun scoreVoice(voice: Voice, preferredLocale: Locale, hints: List<String>): Int {
        var score = 0
        val nameLower = voice.name.lowercase()
        if (voice.locale.language == preferredLocale.language) score += 20
        if (voice.locale.country.equals(preferredLocale.country, ignoreCase = true)) score += 12
        if (voice.locale.language == "en" && voice.locale.country == "IN") score += 8
        if (voice.locale.language == "hi") score += 6
        if (nameLower.contains("female")) score += 25
        if (nameLower.contains("-iob") || nameLower.contains("-ind") || nameLower.contains("-ene")) score += 10
        if (hints.any { nameLower.contains(it) }) score += 8
        if (!voice.isNetworkConnectionRequired) score += 4 // Reliable offline support
        return score
    }

    fun speak(rawText: String) {
        if (!ttsReady || rawText.isBlank()) return
        val cleanText = rawText
            .replace(Regex("```[\\s\\S]*?```"), "Code block shown on screen.")
            .replace(Regex("[*_`#>]"), "")
            .trim()
        if (cleanText.isBlank()) return

        mainHandler.post {
            stopListening()
            tts?.setPitch(currentVoicePitch)
            tts?.setSpeechRate(currentVoiceRate)
            val id = UUID.randomUUID().toString()
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, id)
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            tts?.stop()
            _isSpeaking.value = false
        }
    }

    fun startCommandListening() {
        isWakeMode = false
        _isWakeListening.value = false
        startRecognizerInternal()
    }

    fun startWakeWordStandby() {
        isWakeMode = true
        _isWakeListening.value = true
        startRecognizerInternal()
    }

    fun stopWakeWordStandby() {
        isWakeMode = false
        _isWakeListening.value = false
        continuousRestartPending = false
        stopListening()
    }

    private fun startRecognizerInternal() {
        mainHandler.post {
            _voiceError.value = null
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceError.value = "Speech recognition service is unavailable on this device."
                _isListening.value = false
                _isWakeListening.value = false
                return@post
            }

            if (_isSpeaking.value) {
                tts?.stop()
                _isSpeaking.value = false
            }

            destroyRecognizer()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = !isWakeMode
                    _partialText.value = ""
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _amplitude.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _amplitude.value = 0f
                }

                override fun onError(error: Int) {
                    _amplitude.value = 0f
                    _isListening.value = false
                    if (isWakeMode && _isWakeListening.value) {
                        scheduleWakeRestart(delayMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 900L else 450L)
                    } else {
                        val msg = mapErrorMessage(error)
                        if (msg != null) _voiceError.value = msg
                    }
                }

                override fun onResults(results: Bundle?) {
                    _amplitude.value = 0f
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val best = matches.firstOrNull().orEmpty().trim()
                    _partialText.value = ""

                    if (isWakeMode && _isWakeListening.value) {
                        val hit = extractAfterWakeWord(best)
                        if (hit != null) {
                            onWakeTriggered?.invoke(hit)
                        } else {
                            scheduleWakeRestart(350L)
                        }
                    } else if (best.isNotEmpty()) {
                        onFinalTranscript?.invoke(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (!isWakeMode && partial.isNotBlank()) {
                        _partialText.value = partial
                    } else if (isWakeMode && extractAfterWakeWord(partial) != null) {
                        _partialText.value = "Wake word detected…"
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLocaleTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }

            try {
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start listening", e)
                _voiceError.value = "Unable to access microphone."
                _isListening.value = false
            }
        }
    }

    private fun extractAfterWakeWord(transcript: String): String? {
        val lower = transcript.lowercase()
        val aliases = listOf(wakeWordPhrase, "hey $wakeWordPhrase", "ok $wakeWordPhrase", "माया", "maya")
        for (alias in aliases) {
            val idx = lower.indexOf(alias)
            if (idx >= 0) {
                return transcript.substring((idx + alias.length).coerceAtMost(transcript.length))
                    .trim(' ', ',', '.', '!')
            }
        }
        return null
    }

    private fun scheduleWakeRestart(delayMs: Long) {
        if (continuousRestartPending || !isWakeMode || !_isWakeListening.value) return
        continuousRestartPending = true
        mainHandler.postDelayed({
            continuousRestartPending = false
            if (isWakeMode && _isWakeListening.value && !_isSpeaking.value) {
                startRecognizerInternal()
            }
        }, delayMs)
    }

    fun stopListening() {
        mainHandler.post {
            _isListening.value = false
            _amplitude.value = 0f
            _partialText.value = ""
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun mapErrorMessage(error: Int): String? = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Speech recognition needs network or offline language pack."
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null
        else -> "Voice input stopped (code $error)."
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun release() {
        stopWakeWordStandby()
        mainHandler.post {
            destroyRecognizer()
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
    }
}
