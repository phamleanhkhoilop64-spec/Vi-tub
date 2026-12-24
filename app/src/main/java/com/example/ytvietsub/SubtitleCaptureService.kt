package com.example.ytvietsub

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground Service thu âm thanh nội bộ từ YouTube (MediaProjection + AudioPlaybackCapture)
 * hoặc micro dự phòng, tách thành từng đoạn ngắn rồi nhận dạng & dịch sang tiếng Việt.
 */
class SubtitleCaptureService : Service() {

    companion object {
        const val ACTION_START_INTERNAL = "com.example.ytvietsub.START_INTERNAL"
        const val ACTION_START_MIC = "com.example.ytvietsub.START_MIC"
        const val ACTION_STOP = "com.example.ytvietsub.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private const val CHANNEL_ID = "yt_vietsub_channel"
        private const val NOTIF_ID = 1001
        private const val SAMPLE_RATE = 16000

        private val _running = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _running

        private val _lastLine = MutableStateFlow("Chưa khởi động")
        val lastLine: StateFlow<String> = _lastLine
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var mediaProjection: MediaProjection? = null
    private var audioRecord: AudioRecord? = null
    private lateinit var overlay: SubtitleOverlayManager
    private val speechTranslator = SpeechTranslator()

    override fun onCreate() {
        super.onCreate()
        overlay = SubtitleOverlayManager(this)
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCapture()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_INTERNAL -> {
                val code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (code == Activity.RESULT_OK && data != null) {
                    startAsForeground(isInternal = true)
                    startInternalCapture(code, data)
                }
            }
            ACTION_START_MIC -> {
                startAsForeground(isInternal = false)
                startMicCapture()
            }
        }
        return START_STICKY
    }

    private fun startAsForeground(isInternal: Boolean) {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (isInternal) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(NOTIF_ID, notif, type)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startInternalCapture(resultCode: Int, data: Intent) {
        stopCapture()
        val cfg = AppPrefs.load(this)
        overlay.show(cfg)
        overlay.updateText("Đã bật thu âm thanh nội bộ YouTube…", "YT Việt Sub • Âm thanh trong máy")
        _running.value = true

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = mpm.getMediaProjection(resultCode, data)
        mediaProjection = projection

        val captureConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val record = AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBuf * 2, SAMPLE_RATE * 2))
            .setAudioPlaybackCaptureConfig(captureConfig)
            .build()

        audioRecord = record
        launchReadLoop(record, cfg, sourceTag = "Âm thanh trong máy")
    }

    @SuppressLint("MissingPermission")
    private fun startMicCapture() {
        stopCapture()
        val cfg = AppPrefs.load(this)
        overlay.show(cfg)
        overlay.updateText("Đã bật chế độ Micro dự phòng…", "YT Việt Sub • Micro")
        _running.value = true

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuf * 2, SAMPLE_RATE * 2)
        )
        audioRecord = record
        launchReadLoop(record, cfg, sourceTag = "Micro")
    }

    private fun launchReadLoop(record: AudioRecord, cfg: SubtitleConfig, sourceTag: String) {
        record.startRecording()
        val chunkSamples = SAMPLE_RATE * cfg.chunkSeconds.coerceIn(2, 8)
        captureJob = scope.launch {
            val buffer = ShortArray(chunkSamples)
            while (isActive) {
                var offset = 0
                while (offset < chunkSamples && isActive) {
                    val read = record.read(buffer, offset, chunkSamples - offset)
                    if (read > 0) offset += read
                    else if (read < 0) break
                }
                if (offset < SAMPLE_RATE / 2) continue

                val slice = if (offset == chunkSamples) buffer else buffer.copyOf(offset)
                val rms = WavEncoder.computeRms(slice)
                if (rms < 120.0) {
                    // Im lặng -> bỏ qua để tránh tạo phụ đề rác
                    continue
                }

                val wav = WavEncoder.encodePcm16ToWav(slice, SAMPLE_RATE)
                val liveCfg = AppPrefs.load(this@SubtitleCaptureService)
                val res = speechTranslator.transcribe(wav, liveCfg)
                res.onSuccess { rawText ->
                    if (rawText.isNotBlank()) {
                        val finalText = if (liveCfg.autoTranslateMlKit && liveCfg.sourceLang != "vi") {
                            speechTranslator.translateToVietnamese(rawText, liveCfg.sourceLang)
                        } else {
                            rawText
                        }
                        _lastLine.value = finalText
                        overlay.updateText(finalText, "YT Việt Sub • $sourceTag")
                    }
                }.onFailure { err ->
                    val msg = err.message ?: "Lỗi nhận dạng"
                    _lastLine.value = msg
                    overlay.updateText(msg, "YT Việt Sub • Kiểm tra Cài đặt")
                }
            }
        }
    }

    private fun stopCapture() {
        captureJob?.cancel()
        captureJob = null
        try {
            audioRecord?.stop()
        } catch (_: Exception) {}
        audioRecord?.release()
        audioRecord = null
        mediaProjection?.stop()
        mediaProjection = null
        overlay.hide()
        _running.value = false
    }

    override fun onDestroy() {
        stopCapture()
        speechTranslator.close()
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SubtitleCaptureService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Dừng", stopIntent)
            .setOngoing(true)
            .build()
    }
}
