package com.mchridoy.browser

import android.content.Context
import androidx.core.content.edit

enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    BENGALI("bn");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class CallType(val id: String) {
    VOICE("voice"),
    VIDEO("video");

    companion object {
        fun fromId(id: String?): CallType =
            entries.firstOrNull { it.id == id } ?: VOICE
    }
}

data class BrowserPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val callType: CallType = CallType.VOICE,
    val callAllStaggerSeconds: Float = 0.5f,
    val desktopWebMode: Boolean = true,
    val keepScreenOn: Boolean = true,
    val autoSync: Boolean = true,
    val speakerOn: Boolean = false,
    val defaultStartUrl: String = DEFAULT_URL,
    val backgroundImageUrl: String = DEFAULT_BG_PHOTO_URL,
    val backgroundOpacity: Float = 0.22f
) {
    val staggerDelayMs: Long
        get() = (callAllStaggerSeconds.coerceIn(0.1f, 5.0f) * 1000L).toLong()

    companion object {
        const val DEFAULT_URL = "https://www.messenger.com/"
        const val DEFAULT_BG_PHOTO_URL =
            "https://i.postimg.cc/Kc0KgKVV/IMG-20261224-WA0056.jpg"
    }
}

class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): BrowserPreferences = BrowserPreferences(
        language = AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code)),
        callType = CallType.fromId(prefs.getString(KEY_CALL_TYPE, CallType.VOICE.id)),
        callAllStaggerSeconds = prefs.getFloat(KEY_STAGGER_SECONDS, 0.5f).coerceIn(0.1f, 5.0f),
        // Always enforce Desktop Web Mode ON whenever opening the app
        desktopWebMode = true,
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
        autoSync = prefs.getBoolean(KEY_AUTO_SYNC, true),
        speakerOn = prefs.getBoolean(KEY_SPEAKER_ON, false),
        defaultStartUrl = prefs.getString(KEY_DEFAULT_URL, BrowserPreferences.DEFAULT_URL)
            ?.takeIf { it.isNotBlank() } ?: BrowserPreferences.DEFAULT_URL,
        backgroundImageUrl = prefs.getString(
            KEY_BG_IMAGE_URL,
            BrowserPreferences.DEFAULT_BG_PHOTO_URL
        ) ?: BrowserPreferences.DEFAULT_BG_PHOTO_URL,
        backgroundOpacity = prefs.getFloat(KEY_BG_OPACITY, 0.22f).coerceIn(0f, 0.65f)
    )

    fun save(settings: BrowserPreferences) {
        prefs.edit {
            putString(KEY_LANGUAGE, settings.language.code)
            putString(KEY_CALL_TYPE, settings.callType.id)
            putFloat(KEY_STAGGER_SECONDS, settings.callAllStaggerSeconds)
            putBoolean(KEY_DESKTOP_MODE, true)
            putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
            putBoolean(KEY_AUTO_SYNC, settings.autoSync)
            putBoolean(KEY_SPEAKER_ON, settings.speakerOn)
            putString(KEY_DEFAULT_URL, settings.defaultStartUrl.trim())
            putString(KEY_BG_IMAGE_URL, settings.backgroundImageUrl.trim())
            putFloat(KEY_BG_OPACITY, settings.backgroundOpacity)
        }
    }

    companion object {
        private const val PREFS_NAME = "mc_hridoy_browser_prefs"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_CALL_TYPE = "call_type"
        private const val KEY_STAGGER_SECONDS = "stagger_seconds"
        private const val KEY_DESKTOP_MODE = "desktop_mode"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_AUTO_SYNC = "auto_sync"
        private const val KEY_SPEAKER_ON = "speaker_on"
        private const val KEY_DEFAULT_URL = "default_url"
        private const val KEY_BG_IMAGE_URL = "bg_image_url"
        private const val KEY_BG_OPACITY = "bg_opacity"
    }
}
