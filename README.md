# KidoQuest

Ứng dụng Android nghe truyện tương tác bằng AI: chọn hành động, khám phá các nhánh và hỏi đáp dựa trên nội dung câu chuyện.

## Tải APK debug

[Tải KidoQuest-debug.apk](https://github.com/huunghiac/kidoquest/raw/refs/heads/main/releases/KidoQuest-debug.apk) (~33 MB, Android 7.0 trở lên). Bản này dành cho **Android Emulator**, trỏ tới backend ở `http://10.0.2.2:3000`. Khởi động backend trên máy tính theo [hướng dẫn cài đặt](docs/SETUP.md), rồi kéo APK vào cửa sổ emulator để cài.

- **Gemini và Azure Speech:** APK không chứa model hoặc khóa. Backend cần MongoDB và 9Router đã cấu hình Gemini để sinh truyện, hỏi đáp; cần Azure Speech để tạo giọng đọc Harper. Đăng ký tài khoản bằng email cần SMTP để nhận mã xác minh. Google/Facebook không được cấu hình trong APK này.
- **Demo offline:** Vẫn cần backend cục bộ. Truyện và hỏi đáp dùng kịch bản mẫu, giọng đọc dùng Windows; không gọi Gemini hay Azure.
- **Điện thoại thật:** APK này không kết nối được backend trên máy tính. Build bản USB theo [hướng dẫn bên dưới](#chạy-trên-điện-thoại-android-thật-qua-usb).

## Chạy trên máy mới

Làm theo [hướng dẫn cài đặt và chạy trên máy khác](docs/SETUP.md). Hướng dẫn có cả demo cục bộ không dùng AI cloud và demo kết nối MongoDB/9Router/Azure thật, kèm cấu hình Android Emulator hoặc điện thoại USB. Mỗi máy cần tự tạo `backend/.env` và cấu hình credential riêng; không dùng/copy file `.env` hay `android/local.properties` từ máy khác.

## Trạng thái và bắt đầu

Phần E Android (KQ-019–KQ-028) đã triển khai và kiểm chứng trên Pixel_8 AVD. Bằng chứng playback nền/audio focus, tiếp tục đúng vị trí sau force-stop, thư viện và UI được ghi trong [checklist tích hợp](docs/integration-checks.md); trạng thái đầy đủ nằm ở [bảng task](TASKS_KidoQuest.md).

Mở thư mục `android/` trong Android Studio để build ứng dụng Compose. Chạy backend riêng trong Terminal theo [hướng dẫn backend](backend/README.md). Cấu hình AI/TTS chỉ trong `backend/.env`; không đưa khóa vào APK hoặc Git. Khi thiếu khóa, xem [ca kiểm thử bằng dữ liệu mẫu](docs/integration-checks.md#kq-030--mất-kết-nối-và-phục-hồi-trên-pixel_8); không xem fixture là kết quả sinh truyện hoặc giọng đọc thật.

Các hạng mục còn mở về máy thật/LAN, nghiệm thu toàn sản phẩm và nâng cấp tùy chọn được liệt kê trong [KQ-032–KQ-040](TASKS_KidoQuest.md).

## Tài liệu

- [Cài đặt và chạy trên máy mới](docs/SETUP.md)
- [Kế hoạch triển khai](PLAN_KidoQuest.md)
- [Checklist công việc](TASKS_KidoQuest.md)
- [Ca kiểm thử tích hợp và chuẩn bị nghiệm thu](docs/integration-checks.md)
- [Cách chạy và chấm đánh giá AI](docs/story-evaluation.md#kq-031--bộ-đánh-giá-trên-truyện-sinh-thật)
- [Hướng dẫn UI và assets](docs/UI_ASSETS.md)
- [Danh mục skill](skill/README.md)
- [Hướng dẫn cho coding agent](AGENTS.md)

## Demo trong Android Studio

1. Khởi động MongoDB và 9Router. Cấu hình `backend/.env` theo [hướng dẫn backend](backend/README.md), gồm `MONGODB_URI`, Gemini và Azure Speech. Với 9Router đã kiểm chứng, dùng alias `ag/gemini-3.8-flash-low`; kiểm tra model thực tế vì alias có thể trả model khác. Trong `backend/`, chạy `npm ci` nếu chưa cài dependency, rồi `npm run demo:check`. Lệnh kiểm tra MongoDB, danh sách model 9Router và khóa Azure Speech, không sinh truyện hay MP3. Sau đó chạy `npm start` và kiểm tra `http://127.0.0.1:3000/ready` trả 200. Nếu demo báo `STORY_FAILED` dù preflight đạt, kiểm tra lỗi sinh nội dung và quota trong 9Router; danh sách model không chứng minh model đang phục vụ.
2. Mở `android/` trong Android Studio, cài SDK 37 nếu được yêu cầu, chọn build `debug`, chọn Pixel_8 Emulator và bấm **Run**. App debug gọi API sản phẩm tại `http://10.0.2.2:3000`; không chạy `npm run pilot:api` cho demo này. `10.0.2.2` chỉ dùng trên emulator. Để chạy trên điện thoại thật qua USB, làm theo mục bên dưới.
3. Đăng ký tài khoản thử hoặc đăng nhập. Tạo hành trình **Rừng xanh – Giúp đỡ bạn bè – 5 cảnh**. Đọc chữ trong lúc chờ giọng đọc; bấm **Phát** rồi thử tạm dừng/tua. Chọn hành động đến cảnh 5, mở **Xem hành trình** để thử nhánh khác và hỏi **Vì sao?** trong cảnh đang xem.
4. Mở **Thư viện** để tiếp tục một phiên đã lưu. Kiểm tra tiến độ sau khi force-stop theo [ca thử lại trên Pixel_8](docs/integration-checks.md#thử-lại-demo-trên-pixel_8--07122026). Nếu sinh truyện lỗi và có nút **Thử lại**, dùng nút đó. Nếu tác vụ bị gián đoạn, chọn nhánh khác hoặc tạo truyện mới. Demo AI/TTS thật cần cấu hình khóa riêng; không lấy kết quả fixture làm bằng chứng Gemini.

### Chạy trên điện thoại Android thật qua USB

1. Khởi động backend trên máy tính ở cổng `3000` và kiểm tra `http://127.0.0.1:3000/ready` trả 200. Trên điện thoại, bật **Tùy chọn nhà phát triển → Gỡ lỗi USB**, cắm cáp USB và chấp nhận lời nhắc cho phép máy tính.
2. Trong PowerShell trên máy tính, kiểm tra điện thoại đã được ADB nhận. Trạng thái thiết bị cần là `device` (nếu là `unauthorized`, mở khóa điện thoại và chấp nhận lời nhắc):

   ```powershell
   adb devices
   ```

3. Tạo đường chuyển tiếp cổng USB để app trên điện thoại gọi backend đang chạy trên máy tính bằng `127.0.0.1:3000`:

   ```powershell
   adb reverse tcp:3000 tcp:3000
   ```

   Chạy lệnh trong Terminal Android Studio hoặc dùng `adb.exe` trong thư mục `platform-tools` của Android SDK. Chạy lại `adb reverse` sau khi rút cáp, khởi động lại điện thoại hoặc ADB.
4. Trong `%USERPROFILE%\.gradle\gradle.properties`, đặt `kidoquestApiUrl=http://127.0.0.1:3000`, rồi Sync Gradle trong Android Studio. Chọn điện thoại thật làm thiết bị đích và bấm **Run**. Khi chuyển lại emulator, đổi giá trị thành `http://10.0.2.2:3000`, Sync Gradle và không cần `adb reverse`.

[Hợp đồng API](docs/api.md) mô tả luồng sản phẩm và có dữ liệu mẫu cho Compose Preview.

Đăng nhập Google/Facebook cần tạo OAuth apps và cấu hình riêng theo [hướng dẫn xác thực](docs/api.md#xác-thực-đã-triển-khai-kq-005). Không cấu hình thì hai nút báo trạng thái chưa sẵn sàng. Đăng ký email/mật khẩu cần SMTP để gửi mã kích hoạt; tài khoản chờ kích hoạt chưa đăng nhập được. Không đưa Facebook App Secret vào Android hoặc Git.

Thư mục `tk/` chứa tài liệu và mã tham khảo cục bộ, được bỏ qua bởi Git. Các tài liệu này không nằm trong bản clone của repository KidoQuest.
