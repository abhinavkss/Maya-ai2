package com.example.data

import android.content.Context
import com.example.core.MayaLanguageMode
import com.example.core.MayaSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val PREFS_NAME = "maya_ai_settings"
private const val KEY_USER_NAME = "user_name"
private const val KEY_LANGUAGE = "language_mode"
private const val KEY_WAKE_ENABLED = "wake_enabled"
private const val KEY_WAKE_PHRASE = "wake_phrase"
private const val KEY_CONTINUOUS = "continuous_mode"
private const val KEY_AUTO_SPEAK = "auto_speak"
private const val KEY_CONFIRM_SENSITIVE = "confirm_sensitive"
private const val KEY_VOICE_PITCH = "voice_pitch"
private const val KEY_VOICE_RATE = "voice_rate"

class MayaSettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<MayaSettings> = _settings.asStateFlow()

    private fun load(): MayaSettings {
        val langName = prefs.getString(KEY_LANGUAGE, MayaLanguageMode.AUTO.name)
        val langMode = MayaLanguageMode.entries.firstOrNull { it.name == langName }
            ?: MayaLanguageMode.AUTO

        return MayaSettings(
            userName = prefs.getString(KEY_USER_NAME, "Boss").orEmpty().ifBlank { "Boss" },
            languageMode = langMode,
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_ENABLED, false),
            wakeWordPhrase = prefs.getString(KEY_WAKE_PHRASE, "maya").orEmpty().ifBlank { "maya" },
            continuousMode = prefs.getBoolean(KEY_CONTINUOUS, false),
            autoSpeakReplies = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            confirmSensitiveActions = prefs.getBoolean(KEY_CONFIRM_SENSITIVE, true),
            voicePitch = prefs.getFloat(KEY_VOICE_PITCH, 1.12f).coerceIn(0.75f, 1.45f),
            voiceRate = prefs.getFloat(KEY_VOICE_RATE, 1.0f).coerceIn(0.7f, 1.4f)
        )
    }

    fun update(transform: (MayaSettings) -> MayaSettings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_USER_NAME, updated.userName)
            .putString(KEY_LANGUAGE, updated.languageMode.name)
            .putBoolean(KEY_WAKE_ENABLED, updated.wakeWordEnabled)
            .putString(KEY_WAKE_PHRASE, updated.wakeWordPhrase)
            .putBoolean(KEY_CONTINUOUS, updated.continuousMode)
            .putBoolean(KEY_AUTO_SPEAK, updated.autoSpeakReplies)
            .putBoolean(KEY_CONFIRM_SENSITIVE, updated.confirmSensitiveActions)
            .putFloat(KEY_VOICE_PITCH, updated.voicePitch)
            .putFloat(KEY_VOICE_RATE, updated.voiceRate)
            .apply()
        _settings.value = updated
    }
}
