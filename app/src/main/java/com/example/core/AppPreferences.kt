package com.example.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioQualityPreset(
    val sampleRateHz: Int,
    val labelBn: String,
    val labelEn: String
) {
    LOW_BANDWIDTH(8000, "ব্যাটারি সেভার (8 kHz)", "Battery Saver (8 kHz)"),
    STANDARD(16000, "স্ট্যান্ডার্ড (16 kHz)", "Standard (16 kHz)"),
    HD_WIFI(24000, "এইচডি ওয়াই-ফাই (24 kHz)", "HD Wi-Fi (24 kHz)")
}

data class AudioSettings(
    val quality: AudioQualityPreset = AudioQualityPreset.STANDARD,
    val echoCancelerEnabled: Boolean = true,
    val noiseSuppressorEnabled: Boolean = true,
    val autoReconnectEnabled: Boolean = true
)

class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(prefs.getString(KEY_LANGUAGE, LANG_BN) ?: LANG_BN)
    val language: StateFlow<String> = _language.asStateFlow()

    private val _darkTheme = MutableStateFlow(prefs.getBoolean(KEY_DARK_THEME, true))
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _audioSettings = MutableStateFlow(readAudioSettings())
    val audioSettings: StateFlow<AudioSettings> = _audioSettings.asStateFlow()

    fun setLanguage(lang: String) {
        val normalized = if (lang == LANG_EN) LANG_EN else LANG_BN
        prefs.edit().putString(KEY_LANGUAGE, normalized).apply()
        _language.value = normalized
    }

    fun setDarkTheme(dark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, dark).apply()
        _darkTheme.value = dark
    }

    fun updateAudioSettings(transform: (AudioSettings) -> AudioSettings) {
        val updated = transform(_audioSettings.value)
        prefs.edit()
            .putString(KEY_AUDIO_QUALITY, updated.quality.name)
            .putBoolean(KEY_ECHO_CANCEL, updated.echoCancelerEnabled)
            .putBoolean(KEY_NOISE_SUPPRESS, updated.noiseSuppressorEnabled)
            .putBoolean(KEY_AUTO_RECONNECT, updated.autoReconnectEnabled)
            .apply()
        _audioSettings.value = updated
    }

    private fun readAudioSettings(): AudioSettings {
        val qualityName = prefs.getString(KEY_AUDIO_QUALITY, AudioQualityPreset.STANDARD.name)
        val quality = runCatching { AudioQualityPreset.valueOf(qualityName ?: "") }
            .getOrDefault(AudioQualityPreset.STANDARD)
        return AudioSettings(
            quality = quality,
            echoCancelerEnabled = prefs.getBoolean(KEY_ECHO_CANCEL, true),
            noiseSuppressorEnabled = prefs.getBoolean(KEY_NOISE_SUPPRESS, true),
            autoReconnectEnabled = prefs.getBoolean(KEY_AUTO_RECONNECT, true)
        )
    }

    companion object {
        const val PREFS_NAME = "tarongo_prefs"
        const val KEY_LANGUAGE = "language"
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_AUDIO_QUALITY = "audio_quality"
        const val KEY_ECHO_CANCEL = "echo_cancel"
        const val KEY_NOISE_SUPPRESS = "noise_suppress"
        const val KEY_AUTO_RECONNECT = "auto_reconnect"
        const val LANG_BN = "bn"
        const val LANG_EN = "en"

        fun getSavedLanguage(context: Context): String {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, LANG_BN) ?: LANG_BN
        }
    }
}
