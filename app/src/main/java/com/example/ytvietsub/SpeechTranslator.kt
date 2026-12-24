package com.example.ytvietsub

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Pipeline chuyển âm thanh (WAV) -> văn bản -> dịch sang Tiếng Việt (ML Kit offline).
 * Hỗ trợ mọi endpoint tương thích Whisper (OpenAI, Groq Whisper miễn phí/siêu nhanh, hoặc server Whisper tự host trong LAN).
 */
class SpeechTranslator {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private var translator: Translator? = null
    private var currentMlSource: String? = null

    suspend fun transcribe(wavBytes: ByteArray, cfg: SubtitleConfig): Result<String> =
        withContext(Dispatchers.IO) {
            if (cfg.apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Chưa nhập API Key (Whisper/Groq) trong phần Cài đặt.")
                )
            }
            try {
                val formBuilder = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart(
                        "file",
                        "chunk.wav",
                        wavBytes.toRequestBody("audio/wav".toMediaType())
                    )
                    .addFormDataPart("model", cfg.apiModel)
                    .addFormDataPart("response_format", "json")

                if (cfg.sourceLang != "auto") {
                    formBuilder.addFormDataPart("language", cfg.sourceLang)
                }

                val request = Request.Builder()
                    .url(cfg.apiEndpoint)
                    .addHeader("Authorization", "Bearer ${cfg.apiKey}")
                    .post(formBuilder.build())
                    .build()

                client.newCall(request).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            RuntimeException("Lỗi API (${resp.code}): ${bodyStr.take(120)}")
                        )
                    }
                    val json = JSONObject(bodyStr)
                    val text = json.optString("text", "").trim()
                    Result.success(text)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun translateToVietnamese(text: String, sourceLang: String): String {
        val clean = text.trim()
        if (clean.isEmpty() || sourceLang == "vi") return clean

        val mlSrc = when (sourceLang) {
            "en", "auto" -> TranslateLanguage.ENGLISH
            "ja" -> TranslateLanguage.JAPANESE
            "ko" -> TranslateLanguage.KOREAN
            "zh" -> TranslateLanguage.CHINESE
            else -> TranslateLanguage.ENGLISH
        }

        val active = ensureTranslator(mlSrc) ?: return clean
        return suspendCancellableCoroutine { cont ->
            active.translate(clean)
                .addOnSuccessListener { translated -> cont.resume(translated) }
                .addOnFailureListener { cont.resume(clean) }
        }
    }

    private suspend fun ensureTranslator(mlSrc: String): Translator? {
        if (translator != null && currentMlSource == mlSrc) return translator
        translator?.close()
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(mlSrc)
            .setTargetLanguage(TranslateLanguage.VIETNAMESE)
            .build()
        val t = Translation.getClient(options)
        val conditions = DownloadConditions.Builder().build()
        val ready = suspendCancellableCoroutine<Boolean> { cont ->
            t.downloadModelIfNeeded(conditions)
                .addOnSuccessListener { cont.resume(true) }
                .addOnFailureListener { cont.resume(false) }
        }
        return if (ready) {
            translator = t
            currentMlSource = mlSrc
            t
        } else {
            t.close()
            null
        }
    }

    fun close() {
        translator?.close()
        translator = null
        currentMlSource = null
    }
}
