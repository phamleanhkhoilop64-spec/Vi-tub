package com.example.ytvietsub

import android.content.Context

/**
 * Lưu trữ cấu hình cục bộ cho ứng dụng YT Việt Sub.
 */
data class SubtitleConfig(
    val apiKey: String = "",
    val apiEndpoint: String = "https://api.openai.com/v1/audio/transcriptions",
    val apiModel: String = "whisper-1",
    val sourceLang: String = "auto", // auto, en, ja, ko, zh, vi
    val captureMode: String = "internal", // internal (MediaProjection) hoặc mic (dự phòng)
    val fontSizeSp: Float = 18f,
    val bgOpacity: Float = 0.78f,
    val maxLines: Int = 3,
    val chunkSeconds: Int = 4,
    val autoTranslateMlKit: Boolean = true
)

object AppPrefs {
    private const val PREF_NAME = "yt_vietsub_prefs"

    fun load(context: Context): SubtitleConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return SubtitleConfig(
            apiKey = sp.getString("apiKey", "") ?: "",
            apiEndpoint = sp.getString("apiEndpoint", "https://api.openai.com/v1/audio/transcriptions")
                ?: "https://api.openai.com/v1/audio/transcriptions",
            apiModel = sp.getString("apiModel", "whisper-1") ?: "whisper-1",
            sourceLang = sp.getString("sourceLang", "auto") ?: "auto",
            captureMode = sp.getString("captureMode", "internal") ?: "internal",
            fontSizeSp = sp.getFloat("fontSizeSp", 18f),
            bgOpacity = sp.getFloat("bgOpacity", 0.78f),
            maxLines = sp.getInt("maxLines", 3),
            chunkSeconds = sp.getInt("chunkSeconds", 4),
            autoTranslateMlKit = sp.getBoolean("autoTranslateMlKit", true)
        )
    }

    fun save(context: Context, cfg: SubtitleConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString("apiKey", cfg.apiKey.trim())
            .putString("apiEndpoint", cfg.apiEndpoint.trim())
            .putString("apiModel", cfg.apiModel.trim())
            .putString("sourceLang", cfg.sourceLang)
            .putString("captureMode", cfg.captureMode)
            .putFloat("fontSizeSp", cfg.fontSizeSp)
            .putFloat("bgOpacity", cfg.bgOpacity)
            .putInt("maxLines", cfg.maxLines)
            .putInt("chunkSeconds", cfg.chunkSeconds)
            .putBoolean("autoTranslateMlKit", cfg.autoTranslateMlKit)
            .apply()
    }
}
