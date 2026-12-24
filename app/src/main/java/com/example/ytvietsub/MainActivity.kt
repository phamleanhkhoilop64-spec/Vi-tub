package com.example.ytvietsub

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFF1F5F9)) {
                    MainScreen()
                }
            }
        }
    }
}

@Composable
fun MainScreen() {
    val ctx = LocalContext.current
    var cfg by remember { mutableStateOf(AppPrefs.load(ctx)) }
    val running by SubtitleCaptureService.isRunning.collectAsState()
    val lastLine by SubtitleCaptureService.lastLine.collectAsState()
    var statusNote by remember { mutableStateOf("") }

    val projLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            val svcIntent = Intent(ctx, SubtitleCaptureService::class.java).apply {
                action = SubtitleCaptureService.ACTION_START_INTERNAL
                putExtra(SubtitleCaptureService.EXTRA_RESULT_CODE, res.resultCode)
                putExtra(SubtitleCaptureService.EXTRA_RESULT_DATA, res.data)
            }
            ContextCompat.startForegroundService(ctx, svcIntent)
            statusNote = "Đã bật phụ đề nổi từ âm thanh YouTube!"
        } else {
            statusNote = "Bạn đã hủy quyền thu âm thanh nội bộ."
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val micOk = perms[Manifest.permission.RECORD_AUDIO] == true
        if (micOk) {
            if (cfg.captureMode == "internal") {
                val mpm = ctx.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                projLauncher.launch(mpm.createScreenCaptureIntent())
            } else {
                val svcIntent = Intent(ctx, SubtitleCaptureService::class.java).apply {
                    action = SubtitleCaptureService.ACTION_START_MIC
                }
                ContextCompat.startForegroundService(ctx, svcIntent)
                statusNote = "Đã bật chế độ Micro dự phòng!"
            }
        } else {
            statusNote = "Cần cấp quyền Ghi âm (RECORD_AUDIO) để thu âm thanh."
        }
    }

    fun startSubtitleFlow() {
        AppPrefs.save(ctx, cfg)
        if (!Settings.canDrawOverlays(ctx)) {
            statusNote = "Hãy bật quyền 'Hiển thị trên ứng dụng khác' cho YT Việt Sub trước."
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${ctx.packageName}")
            )
            ctx.startActivity(intent)
            return
        }
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val allGranted = needed.all {
            ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) {
            if (cfg.captureMode == "internal") {
                val mpm = ctx.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                projLauncher.launch(mpm.createScreenCaptureIntent())
            } else {
                val svcIntent = Intent(ctx, SubtitleCaptureService::class.java).apply {
                    action = SubtitleCaptureService.ACTION_START_MIC
                }
                ContextCompat.startForegroundService(ctx, svcIntent)
                statusNote = "Đã bật chế độ Micro dự phòng!"
            }
        } else {
            audioPermLauncher.launch(needed.toTypedArray())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "YT Việt Sub (Redmi Note 15)",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1E3A8A)
        )
        Text(
            text = "Thu âm thanh từ YouTube và hiện phụ đề tiếng Việt nổi trực tiếp trên màn hình.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF475569)
        )

        // Control Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Trạng thái: ${if (running) "Đang chạy" else "Đã dừng"}", fontWeight = FontWeight.SemiBold)
                Text("Phụ đề gần nhất: $lastLine", style = MaterialTheme.typography.bodySmall, color = Color(0xFF334155))
                if (statusNote.isNotBlank()) {
                    Text(statusNote, style = MaterialTheme.typography.bodySmall, color = Color(0xFF1D4ED8))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { startSubtitleFlow() },
                        enabled = !running,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Bật phụ đề")
                    }
                    OutlinedButton(
                        onClick = {
                            val stopIntent = Intent(ctx, SubtitleCaptureService::class.java).apply {
                                action = SubtitleCaptureService.ACTION_STOP
                            }
                            ctx.startService(stopIntent)
                            statusNote = "Đã dừng phụ đề."
                        },
                        enabled = running,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFB91C1C)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Dừng")
                    }
                }
            }
        }

        // Source Mode & Language
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nguồn âm thanh", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = cfg.captureMode == "internal",
                        onClick = { cfg = cfg.copy(captureMode = "internal"); AppPrefs.save(ctx, cfg) },
                        label = { Text("Âm thanh YouTube (nội bộ)") }
                    )
                    FilterChip(
                        selected = cfg.captureMode == "mic",
                        onClick = { cfg = cfg.copy(captureMode = "mic"); AppPrefs.save(ctx, cfg) },
                        label = { Text("Micro dự phòng") }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("Ngôn ngữ video gốc", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("auto" to "Tự động", "en" to "Anh", "ja" to "Nhật", "ko" to "Hàn", "zh" to "Trung").forEach { (code, label) ->
                        FilterChip(
                            selected = cfg.sourceLang == code,
                            onClick = { cfg = cfg.copy(sourceLang = code); AppPrefs.save(ctx, cfg) },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tự dịch sang tiếng Việt (ML Kit offline)")
                    Switch(
                        checked = cfg.autoTranslateMlKit,
                        onCheckedChange = { cfg = cfg.copy(autoTranslateMlKit = it); AppPrefs.save(ctx, cfg) }
                    )
                }
            }
        }

        // API Settings
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cấu hình nhận dạng giọng nói (Whisper API)", fontWeight = FontWeight.SemiBold)
                Text(
                    "Mẹo: Dùng Groq Whisper (whisper-large-v3-turbo) để có tốc độ gần như tức thì & gói miễn phí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569)
                )
                OutlinedTextField(
                    value = cfg.apiKey,
                    onValueChange = { cfg = cfg.copy(apiKey = it); AppPrefs.save(ctx, cfg) },
                    label = { Text("API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = cfg.apiEndpoint,
                    onValueChange = { cfg = cfg.copy(apiEndpoint = it); AppPrefs.save(ctx, cfg) },
                    label = { Text("Endpoint URL") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = cfg.apiModel,
                    onValueChange = { cfg = cfg.copy(apiModel = it); AppPrefs.save(ctx, cfg) },
                    label = { Text("Model") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }

        // Appearance
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Hiển thị phụ đề nổi", fontWeight = FontWeight.SemiBold)
                Text("Cỡ chữ: ${cfg.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cfg.fontSizeSp,
                    onValueChange = { cfg = cfg.copy(fontSizeSp = it); AppPrefs.save(ctx, cfg) },
                    valueRange = 13f..28f
                )
                Text("Độ đậm nền: ${(cfg.bgOpacity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cfg.bgOpacity,
                    onValueChange = { cfg = cfg.copy(bgOpacity = it); AppPrefs.save(ctx, cfg) },
                    valueRange = 0.25f..0.95f
                )
                Text("Độ dài mỗi đoạn âm thanh: ${cfg.chunkSeconds} giây", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cfg.chunkSeconds.toFloat(),
                    onValueChange = { cfg = cfg.copy(chunkSeconds = it.toInt()); AppPrefs.save(ctx, cfg) },
                    valueRange = 2f..7f,
                    steps = 4
                )
            }
        }

        // Xiaomi HyperOS note for Redmi Note 15
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Lưu ý cho Xiaomi Redmi Note 15 (HyperOS)", fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                Text("1. Bật 'Hiển thị trên ứng dụng khác' (Display over other apps).", style = MaterialTheme.typography.bodySmall)
                Text("2. Trong Cài đặt → Ứng dụng → YT Việt Sub → Tiết kiệm pin: chọn 'Không hạn chế'.", style = MaterialTheme.typography.bodySmall)
                Text("3. Nếu video YouTube chặn thu âm nội bộ (DRM), chuyển sang 'Micro dự phòng'.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
