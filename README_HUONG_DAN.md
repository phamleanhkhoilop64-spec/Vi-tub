# YT Việt Sub – Ứng dụng Android tạo phụ đề tiếng Việt nổi từ âm thanh YouTube

Ứng dụng Android độc lập viết bằng **Kotlin + Jetpack Compose**, thiết kế tối ưu cho **Xiaomi Redmi Note 15 (HyperOS)**:
- Thu trực tiếp **âm thanh nội bộ từ YouTube** bằng `MediaProjection` + `AudioPlaybackCaptureConfiguration` (Android 10+ / API 29+).
- Có chế độ **Micro dự phòng** cho các video YouTube bị chặn thu âm nội bộ (nội dung bản quyền/DRM).
- Chuyển giọng nói thành văn bản qua **Whisper API** (tương thích OpenAI Whisper, Groq Whisper siêu nhanh/miễn phí, hoặc server Whisper tự chạy cục bộ).
- Tự động dịch sang **tiếng Việt offline trên máy** bằng **Google ML Kit Translate** (chỉ tải gói ngôn ngữ 1 lần).
- Cửa sổ **phụ đề nổi (Overlay)** kéo thả tự do, chỉnh cỡ chữ, độ đậm nền và độ dài đoạn âm thanh ngay trên màn hình.

## Cách build ra file APK để cài lên Redmi Note 15

### Cách 1: Không cần cài Android Studio (dùng GitHub Actions có sẵn)
1. Giải nén file `YT_VietSub_Android.zip`, tải toàn bộ thư mục lên một repository GitHub mới (nhánh `main`).
2. Vào tab **Actions** trên GitHub → workflow **Build Android APK** sẽ tự động chạy (khoảng 2–3 phút).
3. Tải file **YT-Viet-Sub-APK** (`app-debug.apk`) về điện thoại Redmi Note 15 và cài đặt.

### Cách 2: Mở bằng Android Studio trên máy tính
1. Giải nén `YT_VietSub_Android.zip` → mở thư mục bằng **Android Studio (Ladybug trở lên)**.
2. Đợi Gradle đồng bộ (Sync Project).
3. Chọn **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Chép file `app/build/outputs/apk/debug/app-debug.apk` sang Redmi Note 15 để cài.

## 3 thiết lập bắt buộc trên Xiaomi Redmi Note 15 (HyperOS)
1. **Quyền hiển thị trên ứng dụng khác:** Lần đầu bấm *Bật phụ đề*, ứng dụng sẽ tự mở cài đặt → bật **YT Việt Sub**.
2. **Không hạn chế pin:** Cài đặt → Ứng dụng → Quản lý ứng dụng → **YT Việt Sub** → Tiết kiệm pin → **Không hạn chế**.
3. **Khóa ứng dụng trong đa nhiệm:** Mở màn hình đa nhiệm, nhấn giữ **YT Việt Sub** → chọn biểu tượng ổ khóa để HyperOS không tự tắt dịch vụ khi xem YouTube toàn màn hình.

## Cấu hình Whisper nhanh & miễn phí (khuyến nghị)
- Đăng ký tài khoản tại [Groq Console](https://console.groq.com/) lấy API Key.
- Trong ứng dụng, nhập:
  - **Endpoint URL:** `https://api.groq.com/openai/v1/audio/transcriptions`
  - **Model:** `whisper-large-v3-turbo`
  - **API Key:** dán khóa vừa tạo.
