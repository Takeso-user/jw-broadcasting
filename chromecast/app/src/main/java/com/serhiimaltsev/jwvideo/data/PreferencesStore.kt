package com.serhiimaltsev.jwvideo.data

import android.content.Context

class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var langCode: String
        get() = prefs.getString(KEY_LANG, "U") ?: "U"
        set(value) {
            prefs.edit().putString(KEY_LANG, value).apply()
        }

    var preferredQuality: String
        get() = prefs.getString(KEY_QUALITY, "auto") ?: "auto"
        set(value) {
            prefs.edit().putString(KEY_QUALITY, value).apply()
        }

    var subtitlesEnabled: Boolean
        get() = prefs.getBoolean(KEY_SUBTITLES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SUBTITLES, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "jw_video_tv_prefs"
        private const val KEY_LANG = "jw_tv_lang"
        private const val KEY_QUALITY = "jw_tv_quality"
        private const val KEY_SUBTITLES = "jw_tv_subtitles"
    }
}
