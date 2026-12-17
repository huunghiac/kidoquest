# Chạy KidoQuest trên máy mới

Tài liệu này hướng dẫn chuẩn bị môi trường, chạy backend và cài app Android sau khi clone repository. Hướng dẫn ưu tiên Windows vì nhóm dùng PowerShell/Android Studio. Mã nguồn nằm trong `android/` và `backend/`.

## Chọn kiểu chạy

| Kiểu chạy | Cần gì | Dùng để |
|---|---|---|
| Demo cục bộ | Docker Desktop, Node.js | Mở app và thử các luồng demo định sẵn; không gọi AI/TTS trên cloud |
| Demo AI/TTS thật | MongoDB, Node.js, 9Router với model/API key hợp lệ, Azure Speech | Sinh truyện và giọng đọc từ dịch vụ đã cấu hình |

SMTP và đăng nhập Google/Facebook là cấu hình tùy chọn. Nếu chưa cấu hình SMTP, đăng ký email cần mã kích hoạt và quên mật khẩu sẽ không gửi được email. Không chép secret từ máy khác; mỗi người tự cấp/cấu hình credential của mình.

## 1. Cài công cụ

- Git.
- Android Studio có Android SDK Platform **37**, Android Emulator và Android SDK Platform-Tools.
- Android Studio/Gradle dùng JDK **21** theo `android/gradle/gradle-daemon-jvm.properties`; Gradle Wrapper sẽ tải đúng Gradle và có thể cần Internet ở lần build đầu.
- Node.js **22.11 trở lên** và npm.
- Docker Desktop để chạy MongoDB cục bộ. Có thể dùng MongoDB tương thích khác, khi đó cập nhật `MONGODB_URI`.
- Với demo AI thật: 9Router đang chạy và cấu hình được model tương thích OpenAI; tài khoản Azure Speech có region/key.

Kiểm tra Node/Docker từ PowerShell:

```powershell
node --version
npm --version
docker --version
```

## 2. Clone mã nguồn

```powershell
git clone https://github.com/huunghiac/kidoquest.git
cd kidoquest
```

Nếu đã clone repository, chuyển vào thư mục gốc có `android/`, `backend/` và `README.md`.

## 3. Khởi động backend

### Lựa chọn A: demo cục bộ không dùng dịch vụ AI

Mở Docker Desktop, sau đó trong PowerShell:

```powershell
cd backend
npm ci
.\scripts\start-demo.cmd
```

Script tạo/chạy MongoDB riêng cho demo trên cổng `27018`, rồi khởi động backend trên `127.0.0.1:3000`. Giữ cửa sổ này mở khi sử dụng app. Nội dung truyện và hỏi đáp là kịch bản cố định, không phải kết quả AI; giọng đọc dùng giọng Windows hiện có trên máy.

### Lựa chọn B: AI và TTS thật

1. Mở Docker Desktop. Từ PowerShell ở thư mục gốc dự án, chạy MongoDB local nếu chưa có MongoDB đang chạy ở cổng `27017`:

   ```powershell
   docker run -d --name kidoquest-mongo --restart unless-stopped -p 127.0.0.1:27017:27017 -v kidoquest-mongo-data:/data/db mongo:8.0
   ```

   Nếu container đã tồn tại và đang dừng, chạy `docker start kidoquest-mongo`.

2. Tạo file cấu hình riêng cho máy. Lệnh dưới chỉ copy khi chưa có `.env`, không ghi đè cấu hình sẵn có:

   ```powershell
   cd backend
   if (-not (Test-Path .env)) { Copy-Item .env.example .env }
   notepad .env
   ```

3. Điền cấu hình trong `backend/.env`:

   | Biến | Cần khi | Giá trị |
   |---|---|---|
   | `MONGODB_URI` | Backend lưu tài khoản/truyện | Local mặc định: `mongodb://127.0.0.1:27017/kidoquest` |
   | `AI_PROVIDER` | Sinh truyện/hỏi đáp thật | `openai-compatible` |
   | `AI_BASE_URL` | Gọi 9Router | URL API tương thích OpenAI, thường kết thúc bằng `/v1`; dùng `http://localhost:20128/v1` nếu router chạy trên cùng máy |
   | `AI_MODEL` | Sinh nội dung | ID model chính xác xuất hiện trong danh sách `/v1/models` của router |
   | `AI_API_KEY` | Gọi 9Router | API key do router cấp |
   | `AZURE_SPEECH_REGION`, `AZURE_SPEECH_KEY` | Tạo giọng đọc Azure | Region và key của tài nguyên Azure Speech |
   | `AZURE_SPEECH_VOICE` | Tùy chọn giọng Azure | Mặc định: `vi-VN-Harper:MAI-Voice-2.1` với style `audiobook` (public preview); dùng `vi-VN-HoaiMyNeural` nếu tài nguyên chưa hỗ trợ Harper |

   `HOST=127.0.0.1` và `PORT=3000` phù hợp cho Android Emulator cùng máy. Đừng dùng ID model mẫu trong `.env.example` nếu router của bạn không liệt kê đúng ID đó.

4. Cài dependency và chạy backend:

   ```powershell
   npm ci
   npm run demo:check
   npm start
   ```

   `demo:check` kiểm tra cấu hình MongoDB, model/key của router và Azure Speech; nó không sinh truyện. Giữ cửa sổ backend mở. Trong một PowerShell khác, xác nhận:

   ```powershell
   Invoke-RestMethod http://127.0.0.1:3000/ready
   ```

   Backend sẵn sàng khi `/ready` trả HTTP 200. Nếu chỉ muốn kiểm tra HTTP mà chưa cấu hình dịch vụ, xem `GET /health`; endpoint này không chứng minh database/AI/TTS dùng được.

## 4. Mở và chạy app Android

1. Android Studio → **Open** → chọn thư mục `android/` (thư mục có `settings.gradle.kts`). Không mở `backend/` làm Android project.
2. Chờ Gradle Sync. Nếu Android Studio yêu cầu, cài SDK Platform 37 và chọn Android SDK/JDK được Android Studio quản lý. Không chép `android/local.properties` từ máy khác; Android Studio tự tạo file chứa đường dẫn SDK riêng của máy.
3. Tạo/chọn Android Emulator, rồi chọn cấu hình `app` và bấm **Run**.
4. Backend phải đang chạy trên cùng máy. Mặc định emulator truy cập máy host bằng `http://10.0.2.2:3000`.

Nếu cần đổi URL cho build debug, thêm vào file người dùng `%USERPROFILE%\.gradle\gradle.properties` (tạo thư mục/file nếu chưa có), rồi Sync Gradle:

```properties
kidoquestApiUrl=http://10.0.2.2:3000
```

Không thêm `/api/v1` vào cuối. App tự ghép đường dẫn API. Build debug hiện chỉ chấp nhận `10.0.2.2` hoặc `127.0.0.1`; kết nối điện thoại qua Wi-Fi/LAN chưa được cấu hình.

### Điện thoại thật qua USB

1. Bật **Tùy chọn nhà phát triển → Gỡ lỗi USB**, cắm điện thoại và chấp nhận lời nhắc xác thực.
2. Trong Terminal của Android Studio (đã cài Platform-Tools), chạy:

   ```powershell
   adb devices
   adb reverse tcp:3000 tcp:3000
   ```

   Thiết bị phải hiện trạng thái `device`. Nếu dùng PowerShell bên ngoài Android Studio và `adb` chưa có trong PATH, dùng `adb.exe` trong thư mục `platform-tools` của Android SDK.

3. Trong `%USERPROFILE%\.gradle\gradle.properties`, đặt:

   ```properties
   kidoquestApiUrl=http://127.0.0.1:3000
   ```

4. Sync Gradle, chọn điện thoại thật và bấm **Run**. Chạy lại `adb reverse` sau khi rút cáp hoặc khởi động lại ADB/điện thoại. Khi quay lại emulator, đổi URL thành `http://10.0.2.2:3000`.

## 5. Tùy chọn email và đăng nhập xã hội

- **Kích hoạt email và quên mật khẩu:** điền `SMTP_HOST`, `SMTP_PORT`, `SMTP_SECURE`, `SMTP_USER`, `SMTP_PASS` và `SMTP_FROM` trong `backend/.env`. Với Gmail, dùng App Password sau khi bật xác minh 2 bước; không dùng mật khẩu Gmail thường.
- **Google:** cấu hình `GOOGLE_CLIENT_ID` ở backend và `kidoquestGoogleWebClientId` ở Gradle User Home. Hai giá trị phải là cùng Web OAuth Client ID.
- **Facebook:** backend dùng `FACEBOOK_APP_ID` và `FACEBOOK_APP_SECRET`; Android dùng `kidoquestFacebookAppId` và `kidoquestFacebookClientToken`. App Secret chỉ được lưu ở backend. OAuth cần khai báo package/signing certificate tương ứng trong cấu hình provider.

Các thuộc tính Gradle tùy chọn được đặt trong `%USERPROFILE%\.gradle\gradle.properties`, ví dụ:

```properties
kidoquestGoogleWebClientId=YOUR_GOOGLE_WEB_CLIENT_ID
kidoquestFacebookAppId=YOUR_FACEBOOK_APP_ID
kidoquestFacebookClientToken=YOUR_FACEBOOK_CLIENT_TOKEN
```

Không đưa API key AI, Azure key, SMTP password, Facebook App Secret hoặc file `.env` vào Gradle, APK hay Git. `.env` bị Git bỏ qua; chỉ commit `.env.example` không chứa secret.

## 6. Luồng thử nhanh

1. Đảm bảo backend `/ready` trả HTTP 200 và Android Studio đã cài app lên emulator/điện thoại.
2. Đăng ký hoặc đăng nhập. Nếu bật SMTP, tài khoản email cần nhập mã kích hoạt trong email trước khi dùng.
3. Tạo hành trình, nghe hết một cảnh và kiểm tra popup tự mở. Đóng rồi mở lại từ **Tùy chọn của cảnh**. Kiểm tra chọn nhánh, **Xem hành trình** và **Về trang chủ** ở cảnh kết.
4. Mở **Hỏi và đáp**; gõ một câu bám theo truyện. Kiểm tra câu trả lời hiện trước, sau đó nghe Harper. Thử **Dừng đọc**, đóng sheet và phát lại từ lịch sử. Chế độ demo cục bộ dùng giọng Windows, không dùng Harper.
5. Bấm micro, đọc thông báo, cấp quyền và nói một câu tiếng Việt. Sửa bản chép lời rồi bấm gửi. Thử lại với quyền micro bị từ chối và khi mất mạng; ô gõ vẫn dùng được. Trên emulator, bật **Virtual microphone uses host audio input** trong **Extended controls → Microphone** và cấp quyền microphone cho emulator trên máy tính. Có dịch vụ nhận dạng không bảo đảm `vi-VN` được hỗ trợ hoặc chạy offline. KidoQuest không lưu hoặc tải bản ghi micro lên backend; dịch vụ nhận dạng Android có thể gửi âm thanh đến nhà cung cấp.
6. Mở **Thư viện** để tiếp tục phiên đã lưu. Kiểm tra phát câu trả lời không đổi cảnh/vị trí tiến độ truyện.

Với cấu hình AI thật, lỗi model/quota thuộc dịch vụ router; `demo:check` chỉ xác nhận model được liệt kê và khóa có thể truy cập. Demo cục bộ không dùng dịch vụ cloud không thể dùng làm bằng chứng truyện do AI sinh.

## Khắc phục lỗi thường gặp

| Triệu chứng | Kiểm tra |
|---|---|
| `/ready` trả 503 hoặc backend lặp “MongoDB not ready” | Docker/MongoDB đang chạy; URI và cổng trong `MONGODB_URI` đúng |
| App báo không kết nối được backend trên Emulator | Backend đang chạy ở cổng 3000; URL app là `http://10.0.2.2:3000`; Sync Gradle sau khi đổi property |
| Điện thoại USB không gọi được API | `adb devices` có trạng thái `device`; chạy lại `adb reverse`; URL dùng `127.0.0.1` |
| Login Google/Facebook báo chưa cấu hình | Provider credentials tùy chọn chưa tạo hoặc ID Android/backend không khớp; cấu hình ở mục 5 |
| Không nhận mã kích hoạt hoặc email khôi phục | Kiểm tra đủ SMTP variables và App Password; backend cần khởi động lại sau khi sửa `.env` |
| AI không sinh truyện dù `/ready` trả 200 | `/ready` kiểm tra DB, không kiểm tra generation; chạy `npm run demo:check`, đối chiếu model ID, router và quota |
| Gradle Sync/build lỗi trên máy mới | Cài SDK Platform 37, có Internet cho lần tải Gradle/JDK/dependencies đầu và kiểm tra Gradle JDK 21 |

Xem thêm [README dự án](../README.md), [hướng dẫn backend](../backend/README.md), [hợp đồng API](api.md), [checklist tích hợp](integration-checks.md) và [hướng dẫn đăng nhập](api.md#xác-thực-đã-triển-khai-kq-005).
