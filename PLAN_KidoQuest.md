# Kế hoạch thực hiện KidoQuest

Quỹ thực hiện 6 tuần, nhóm 2 người. Ngày lập 14/11/2026.

Đã hoàn thành nền Express/MongoDB và pilot sinh truyện qua 9Router, tạo MP3 bằng Azure Speech, phục vụ file qua HTTP cục bộ (KQ-002, KQ-003). Project Android Compose mẫu đã Sync, build và chạy trên emulator. KQ-001 còn kiểm tra Compose Preview và máy thật. KQ-004 đã duyệt hợp đồng tạo cảnh đầu, audio và chọn nhánh. Backend đã triển khai xác thực, lưu cảnh đầu theo tài khoản và sinh cảnh con theo lựa chọn (KQ-005, KQ-010–KQ-012). KQ-014 đã nối Azure Speech và API phát MP3 riêng theo cảnh. Android đã demo đăng nhập, chọn nhánh, phát MP3 có xác thực và mở lại cảnh trong cùng phiên trên Pixel_8 Emulator. Backend đã có thư viện, tiến độ, retry và hỏi đáp theo cảnh; Android còn tích hợp các API này và phát nền.

[Hướng dẫn bàn giao Android](docs/android-handoff.md) ghi cách chạy nhánh hiện tại và thứ tự nối API. Theo dõi trạng thái, phân công và bằng chứng tại [TASKS_KidoQuest.md](TASKS_KidoQuest.md#tình-trạng-triển-khai). Bản kế hoạch mô tả phạm vi cần xây, không phải danh sách tính năng đã có trên Android.

## 1. Sản phẩm cần bàn giao

**KidoQuest — ứng dụng Android nghe truyện tương tác bằng AI, giúp trẻ khám phá lựa chọn và hệ quả trong câu chuyện.**

Luồng chính: thiết lập nhân vật/chủ đề/mục tiêu → AI tạo cảnh → nghe và đọc → chọn hành động → AI viết tiếp theo lựa chọn → hỏi “Vì sao?” → xem hành trình → thử nhánh khác hoặc tiếp tục phiên đã lưu.

Nhóm người dùng ban đầu: phụ huynh cùng trẻ khoảng 6–9 tuổi; giao diện và nội dung tiếng Việt. Tài khoản thuộc người lớn; nhân vật dùng biệt danh, chưa xây hệ thống nhiều hồ sơ trẻ hoặc nhiều vai trò.

Điểm đóng góp so với KiDoBooks: client Kotlin/Compose mới, truyện có trạng thái và phân nhánh, giải thích dựa trên cảnh, lưu các nhánh đã khám phá và trải nghiệm kể chuyện được thiết kế thống nhất. Không khẳng định tính năng này chưa từng có trên thị trường hoặc đã chứng minh hiệu quả giáo dục.

## 2. Phạm vi phiên bản đầu

### P0 — phần lõi cần hoàn thành

| Nhóm | Hành vi phải có | Giới hạn để triển khai được |
|---|---|---|
| Tài khoản | Đăng ký, đăng nhập, duy trì phiên và đăng xuất | Email/mật khẩu; chưa bắt buộc Google login, SMTP/OTP hoặc khôi phục mật khẩu |
| Thiết lập truyện | Chọn biệt danh nhân vật, chủ đề và mục tiêu | 3 chủ đề, 3 mục tiêu như chia sẻ/trung thực/nhờ giúp đỡ; một nhóm tuổi |
| Truyện AI | Sinh cảnh đầu và cảnh tiếp theo theo hành động | Chọn phiên ngắn 3 cảnh hoặc đầy đủ 5 cảnh; 2 lựa chọn ở mỗi cảnh chưa kết thúc |
| Nghe truyện | Play/pause, seek, nghe lại, tốc độ, mini-player và phát nền | Một giọng tiếng Việt đã thử hoạt động; audio theo cảnh |
| Lưu phiên | Tự lưu nội dung đã tạo, thư viện và tiếp tục nghe | Mở lại giữ nguyên văn bản/audio; không tự gọi AI để tạo lại |
| Khám phá nhánh | Quay lại một cảnh và chọn hành động khác | Hiển thị bằng danh sách hành trình phân cấp; chỉ sinh nhánh được chọn, giữ nhánh cũ và giới hạn số cảnh phát sinh |
| Hỏi “Vì sao?” | Trả lời dựa trên nhánh đang xem, có câu trích | Không dùng dữ kiện của nhánh khác; thiếu căn cứ thì thông báo |
| Giao diện | Theme, minh họa, chuyển cảnh và đầy đủ trạng thái | Tập trung điện thoại; kiểm tra màn hình nhỏ và lớn, chưa cam kết mọi loại thiết bị |

Mặc định đề xuất: 70–110 từ/cảnh, tối đa 15 cảnh đã sinh trong một phiên, một tác vụ sinh cảnh đang chạy trong cùng phiên. Đây là giới hạn cấu hình ban đầu để đo độ trễ/chi phí; điều chỉnh dựa trên pilot, không coi là kết quả đã kiểm chứng.

Khi đạt giới hạn 15 cảnh, vẫn được mở/nghe các nhánh đã có; chỉ chặn việc sinh thêm và giải thích rõ trên UI. Bắt đầu kiểm chứng với phiên 3 cảnh, sau đó bật lựa chọn 5 cảnh khi nội dung và thời gian chờ đã đạt yêu cầu.

Truyện trên thư viện chủ yếu là phiên tương tác đã tạo. Chuẩn bị một số phiên mẫu bằng pipeline thật. Không xây lại toàn bộ kho sách, tìm kiếm, đánh giá hoặc các màn hình phụ của KiDoBooks chỉ để giữ số lượng tính năng.

### P1 — chỉ chọn sau khi P0 đạt nghiệm thu

1. Nhập ý tưởng/câu hỏi bằng STT, có cách sửa văn bản nhận diện.
2. Tải phiên đã hoàn thành để nghe lại offline, quản lý và xóa bản tải.
3. Chọn thêm một giọng đọc, lưu audio đúng theo nội dung và giọng.
4. Tạo một ảnh bìa AI cho mỗi phiên, lưu dùng lại; lỗi ảnh không chặn truyện/audio.

Không mặc định phải làm đủ P1. Ưu tiên STT hoặc offline theo kết quả pilot và trải nghiệm thử; ảnh bìa chỉ mở khi phần kể chuyện đã ổn.

Ngoài phạm vi: video AI, tự huấn luyện model, nhân bản giọng, thoại hai chiều liên tục, RAG toàn thư viện, bảng điều khiển giáo viên, tính năng xã hội và đồng bộ offline nhiều thiết bị.

## 3. Kiến trúc và vị trí triển khai

Mã ứng dụng nằm trong `android/` và mã backend nằm trong `backend/` ở thư mục gốc. App Android hiện là project mẫu, còn backend đã có health/readiness và các lệnh pilot.

```text
DoAnCuoiKi/
  android/                 # App mới Kotlin/Compose
  backend/                 # Node.js/Express, API riêng của KidoQuest
  docs/                    # Hợp đồng API, dữ liệu, ghi nhận quyết định và kiểm thử
  PLAN_KidoQuest.md
  TASKS_KidoQuest.md
  AGENTS.md
  skill/
  tk/Audiobook/       # Giữ nguyên nguồn tham khảo Java/XML và backend cũ
```

| Phần | Lựa chọn triển khai | Cách giới hạn độ phức tạp |
|---|---|---|
| Android | Android Studio, Kotlin, Jetpack Compose, Material 3 | Một project Gradle ở `android/`, một module `app`; chia theo feature/package |
| UI state | ViewModel, StateFlow, Coroutines, lifecycle-aware collection | Composable hiển thị state và gửi sự kiện; repository gọi API |
| Điều hướng | Navigation Compose với route định danh | Chốt phiên bản ổn định khi bootstrap; không bắt buộc Navigation 3 |
| HTTP | Retrofit/OkHttp và một bộ JSON converter | Đối chiếu timeout/cancellation với API tác vụ; không trộn nhiều cách gọi HTTP |
| Playback | AndroidX Media3, MediaSessionService, MediaController | Một chủ sở hữu player; màn hình và mini-player cùng quan sát |
| Backend | Node.js, Express, JavaScript ES modules | Một service, tách route/controller/service; không microservices |
| Dữ liệu | MongoDB/Mongoose | Collection theo access pattern; audio lưu URL/metadata |
| AI | Gemini qua 9Router OpenAI-compatible phía server cho pilot | Model chọn qua env; kiểm tra JSON ở server, lưu prompt/model version |
| Giọng đọc | Azure Speech TTS qua adapter | Kiểm tra tài khoản/giọng; dịch vụ thay thế chỉ khi cần và được ghi nhận |
| Media | Cloudinary nếu tài khoản/quota phù hợp | Lưu audio một lần, dùng lại; không nhét base64 vào MongoDB |
| Tác vụ dài | Operation lưu MongoDB, worker trong cùng backend | Có khôi phục trạng thái; chưa cần Redis hoặc dịch vụ hàng đợi riêng |

Đọc [Compose architecture](https://developer.android.com/develop/ui/compose/architecture) khi triển khai state/event; hướng kiến trúc này phù hợp tách màn hình khỏi xử lý sự kiện. Phiên bản Kotlin/Compose/AGP/JDK được kiểm tra và ghim ở task bootstrap, chưa chọn số phiên bản theo phỏng đoán.

Media3 hỗ trợ tách player/session khỏi Activity để phát nền; đối chiếu [background playback](https://developer.android.com/media/media3/session/background-playback) khi cấu hình service, lifecycle và media controls.

### Quy trình làm việc trong Android Studio

1. Tạo project bằng **New Project → Empty Activity**, đặt tên KidoQuest, lưu tại `DoAnCuoiKi/android/`. Kiểm tra template có Compose, không chọn template Views/XML. Theo [hướng dẫn tạo project Compose](https://developer.android.com/develop/ui/compose/setup), template này thiết lập Kotlin/Compose cho app mới.
2. Khi mở lại, dùng **File → Open → thư mục `android/`**, nơi có `settings.gradle.kts` và Gradle wrapper. Không mở nguồn `tk/Audiobook` để triển khai KidoQuest; root workspace vẫn chứa backend và tài liệu dùng chung.
3. Chọn SDK và Gradle JDK tương thích với template/AGP thực tế. Ưu tiên JDK đi kèm Android Studio nếu tương thích; chưa ghim số phiên bản trước khi Sync thử. Chốt minSdk dựa trên thiết bị của nhóm và phiên bản thư viện; cần ít nhất một emulator và một máy thật cho nghiệm thu cuối.
4. Chạy Gradle Sync, chọn cấu hình module **app** và thiết bị rồi **Run**. Dùng Compose Preview để xem các trạng thái UI với dữ liệu mẫu, Logcat để đọc lỗi khi chạy. Preview không thay thế kiểm thử gọi API hoặc playback trên thiết bị.
5. Backend Node.js chạy thành tiến trình riêng bằng Terminal của Android Studio hoặc PowerShell; MongoDB chạy local hoặc dịch vụ nhóm đã cấu hình. Nút Run của app Android không tự khởi động backend, database, Gemini hoặc TTS.
6. Tài liệu bootstrap phải ghi lệnh cài dependency/chạy backend, cách tạo `.env` của từng máy, lệnh kiểm tra Android và cách dựng lại dữ liệu demo. Giữ `gradlew.bat`, wrapper và version catalog trong mã nguồn; `local.properties`, đường dẫn SDK tuyệt đối và secret là cấu hình riêng từng máy.

Không cần Figma hoặc công cụ vẽ để bắt đầu. Prototype ở KQ-009 có thể làm trực tiếp bằng composable và `@Preview` với các state mẫu. Android Studio có [Compose Preview](https://developer.android.com/develop/ui/compose/tooling/previews) cho việc xem bố cục, kích thước và trạng thái trong lúc viết mã.

### Kết nối app với backend

Backend sản phẩm dùng cổng `3000` mặc định (`PORT`), có `/health` và `/ready`; pilot media chạy riêng trên cổng `3001`. Bảng dưới là các cách kết nối dự kiến cho KQ-006. Mới kiểm chứng Android Emulator. Bản debug hiện nhận `kidoquestApiUrl` với origin HTTP `10.0.2.2` hoặc `127.0.0.1`, không gồm `/api/v1`; chưa nhận IP LAN hoặc HTTPS và release chưa có origin sản phẩm.

| Cách chạy | Base URL minh họa | Điều kiện |
|---|---|---|
| Android Emulator | `http://10.0.2.2:3000/api/v1/` | Backend chạy trên cùng máy phát triển; `localhost` trong emulator là emulator |
| Điện thoại qua USB | `http://127.0.0.1:3000/api/v1/` | Bật USB debugging, chọn đúng thiết bị và thiết lập `adb reverse tcp:3000 tcp:3000` trên máy chạy backend |
| Điện thoại qua Wi-Fi | `http://<IP-LAN-máy-chạy-backend>:3000/api/v1/` | Cùng mạng, backend lắng nghe giao diện LAN và cổng được phép truy cập |
| Môi trường demo dùng từ xa | `https://<backend-demo>/api/v1/` | Backend/media hoạt động và thiết bị truy cập được; không dùng địa chỉ loopback của máy phát triển |

Đối chiếu [địa chỉ mạng emulator](https://developer.android.com/studio/run/emulator-networking-address) và [ADB reverse](https://developer.android.com/develop/ui/views/layout/webapps/access-local-server) khi viết hướng dẫn. Đặt base URL theo cấu hình build/môi trường, không sửa nhiều chuỗi URL rải rác. App khai báo quyền Internet; cấu hình HTTP phục vụ local chỉ nằm trong bản debug, bản dùng dịch vụ từ xa dùng HTTPS. API key Gemini/TTS và MongoDB URI nằm ở backend, không đưa vào APK.

Hướng dẫn của nhóm phải có hai luồng chạy độc lập: Android Studio chạy app và Terminal chạy backend. Một APK gọi backend trên laptop vẫn cần laptop/server hoạt động; muốn dùng trên mạng khác phải cấu hình backend từ xa có thể truy cập.

### Tái sử dụng từ KiDoBooks

Tham khảo hợp đồng và logic hữu ích rồi đưa phần đã kiểm tra sang `backend/`; không sao chép nguyên trạng mọi route hoặc dữ liệu tài khoản.

Các điểm đã thấy khi đọc nguồn cần rà: dependency `axios`/`express-rate-limit` chưa khai báo trong package backend; `/books/:id` đứng trước `/books/search`; luồng quên mật khẩu gửi mật khẩu mới qua email. Route nào được dùng mới được đưa sang bản mới và phải có kiểm tra phù hợp; không kế thừa cơ chế gửi mật khẩu qua email.

TTS, cấu hình Cloudinary và prompt cũ là điểm tham khảo, chưa có bằng chứng chúng chạy bằng tài khoản của nhóm. Dữ liệu và API key của bạn không được xem là tài nguyên triển khai của nhóm.

## 4. Trải nghiệm và màn hình

```mermaid
flowchart LR
    A[Đăng nhập] --> B[Trang chủ]
    B --> C[Thiết lập hành trình]
    C --> D[Tạo và nghe cảnh]
    D --> E{Chọn hành động}
    E --> D
    D --> F[Hỏi Vì sao]
    F --> D
    E --> G[Kết thúc và xem hành trình]
    G --> H[Thử lựa chọn khác]
    H --> D
    B --> I[Thư viện phiên]
    I --> D
```

Vòng lặp tạo cảnh bị giới hạn bởi số cảnh đã cấu hình. Bấm nghe lại hoặc chọn một nhánh đã có chỉ đọc dữ liệu đã lưu.

| Màn hình | Thành phần và trạng thái cần thiết |
|---|---|
| Xác thực | Form đăng ký/đăng nhập, lỗi nhập liệu, gửi yêu cầu, phiên hết hạn |
| Trang chủ | Tiếp tục hành trình gần nhất, bắt đầu truyện, một số phiên mẫu; trạng thái rỗng |
| Thiết lập | Nhân vật, chủ đề, mục tiêu, độ dài; xem lại lựa chọn trước khi tạo |
| Cảnh truyện | Minh họa, nội dung, tiến độ cảnh, audio, hai lựa chọn; tách lỗi text và lỗi TTS |
| Hỏi “Vì sao?” | Sheet trên cảnh đang xem, nhập câu hỏi, trả lời và đoạn trích; trạng thái thiếu căn cứ |
| Hành trình/kết quả | Danh sách cảnh phân cấp theo nhánh, đánh số/thụt cấp và đánh dấu đường đang xem; chọn điểm nghe lại/thử nhánh khác |
| Thư viện | Danh sách phiên đang tiếp tục/đã có kết thúc, mở lại và ẩn phiên |
| Tài khoản tối thiểu | Tên tài khoản và đăng xuất; không thêm màn hình cài đặt chỉ để trưng bày |

Năm màn hình nội dung chính là trang chủ, thiết lập, cảnh truyện, hành trình và thư viện; hỏi đáp là sheet, xác thực/tài khoản là phần hỗ trợ.

Phong cách dự kiến: truyện phiêu lưu, nền kem, xanh đêm và điểm nhấn cam; minh họa nhân vật nhất quán. Xác nhận bằng prototype với nội dung tiếng Việt thật. Chuyển cảnh, trạng thái lựa chọn và phản hồi chạm phải rõ; không chạy hiệu ứng làm chậm đọc/nghe. Dùng assets chuẩn bị trước cho P0, ghi nguồn sử dụng.

### Cách thực hiện khi nhóm chưa biết thiết kế hoặc vẽ

Đọc [hướng dẫn UI và assets](docs/UI_ASSETS.md) để thực hiện KQ-007 đến KQ-009. Tách rõ **bố cục** và **minh họa**: bố cục được dựng từ thành phần Material 3 dùng chung; minh họa lấy từ một bộ có sẵn phù hợp hoặc được chuẩn bị riêng. Không yêu cầu hai thành viên tự vẽ.

P0 dùng ba ảnh bìa/chủ đề và một minh họa dùng cho trang chủ/trạng thái rỗng nếu cần; hình tại màn đọc có thể là bìa phiên, không phải tranh chính xác của từng tình tiết. Không sinh hàng chục ảnh theo cây truyện. Màn hành trình dùng danh sách phân cấp bằng Compose, chưa cần Canvas hoặc thư viện vẽ đồ thị.

Giữ một theme, một bộ icon và một phong cách ảnh. Giao diện cần đẹp và dễ dùng qua khoảng cách, chữ, màu, trạng thái và tính nhất quán; số lượng tranh hoặc hiệu ứng không phải thước đo duy nhất. Theme trong [Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3) hỗ trợ áp dụng màu, typography và shape xuyên suốt các thành phần.

## 5. Dữ liệu và nguyên tắc không làm hỏng phiên

### Các đối tượng dự kiến

| Đối tượng | Thông tin chính | Truy cập cần hỗ trợ |
|---|---|---|
| User | Email chuẩn hóa, password hash, thông tin phiên xác thực | Đăng nhập, refresh, đăng xuất |
| StorySession | ownerId, title, nhân vật/chủ đề/mục tiêu, maxDepth, rootSceneId, resumeSceneId, playbackProgress, active/archived | Thư viện theo chủ sở hữu, tiếp tục phiên |
| StoryScene | sessionId, parentSceneId, sourceChoiceId, depth, text, choices, isEnding, audio status/URL/voice, prompt/model version | Đọc cảnh, tìm nhánh đã có, dựng hành trình |
| GenerationOperation | ownerId, scopeKey, request fingerprint, trạng thái, bước hiện tại, kết quả/lỗi, lease | Theo dõi và thử lại tác vụ tạo text/audio/hỏi đáp |
| SceneQuestion | sessionId, sceneId, câu hỏi, câu trả lời, evidence sceneId/quote, trạng thái đủ/thiếu thông tin | Xem lại lời giải thích theo đúng ngữ cảnh |

Một phiên có nhiều đường kết thúc. `isEnding` thuộc cảnh; đi đến một kết thúc không khóa toàn bộ phiên vì người dùng còn có thể thử nhánh khác. Nhánh đang xem trên app và vị trí tiếp tục được lưu là hai trạng thái cần phân biệt.

### Invariant cần giữ

1. Mọi đọc/ghi phiên, cảnh, operation và câu hỏi đều kiểm tra chủ sở hữu ở server.
2. Cảnh con chỉ thuộc một cảnh cha và một lựa chọn hợp lệ; chỉ tạo nếu chưa chạm giới hạn phiên.
3. Một cặp cảnh cha/lựa chọn có tối đa một kết quả đã lưu; các đường đi dùng chung tiền tố không sao chép cảnh cũ.
4. Cảnh cuối không có lựa chọn; cảnh chưa kết thúc có đúng hai lựa chọn khác nhau. Server áp giới hạn độ sâu, không chỉ nhờ prompt.
5. Mở lại cảnh không sửa nội dung cũ. Thử nhánh khác chỉ thêm nhánh; audio phải khớp cảnh đang phát.
6. Text đã tạo và trạng thái audio được lưu riêng. Lỗi TTS không hủy text hoặc tạo lại truyện.
7. Save playback cũ đến muộn không được ghi đè thao tác chuyển sang cảnh mới; dùng revision/check trước khi cập nhật.
8. Không tự gọi API trả phí từ recomposition, tick progress hoặc thao tác chỉ xem lại.

Index tối thiểu sẽ dựa trên thư viện theo owner, quan hệ session/cảnh/choice và khóa operation. Cần index cho root và child phù hợp null/partial filter, cùng cơ chế claim operation để tránh hai request đồng thời gọi provider. [MongoDB unique indexes](https://www.mongodb.com/docs/manual/core/index-unique/) bảo vệ tính duy nhất ở database, không tự ngăn phí gọi provider lặp.

## 6. Hợp đồng API dự kiến

Prefix `/api/v1`. Xem [luồng tạo cảnh đầu đã duyệt](docs/api.md#luồng-tạo-cảnh-đầu-đã-duyệt) và [JSON mẫu](docs/fixtures/story-session.json). Form Android gửi tên, chủ đề và độ sâu 3/5 cảnh; mục tiêu mặc định là `help`. Backend lưu và cho đọc văn bản trước khi MP3 sẵn sàng. Backend đã có xác thực, tạo phiên, theo dõi tác vụ, đọc cảnh đã lưu, [chọn nhánh](docs/api.md#chọn-nhánh-đã-triển-khai-kq-012) và [audio theo cảnh](docs/api.md#audio-theo-cảnh-kq-014) (KQ-005, KQ-011, KQ-012, KQ-014). API thư viện, tiến độ, ẩn phiên, retry và hỏi đáp cũng đã triển khai; `GET /story-options` còn là thiết kế.

| API | Mục đích |
|---|---|
| `GET /health` | Kiểm tra backend, không lộ cấu hình bí mật |
| `POST /auth/signup`, `/auth/signin`, `/auth/refresh`, `/auth/logout` | Tài khoản và vòng đời xác thực |
| `GET /story-options` (thiết kế, chưa có) | Chủ đề, mục tiêu và độ dài được server cho phép |
| `POST /sessions` | Tạo cấu hình phiên và yêu cầu sinh cảnh đầu |
| `GET /sessions` | Thư viện của người dùng, có phân trang |
| `GET /sessions/:sessionId` | Metadata và các cảnh/nhánh đã sinh của phiên giới hạn kích thước |
| `POST /sessions/:sessionId/scenes/:sceneId/choices/:choiceId` | Đi theo lựa chọn: trả nhánh đã có hoặc tạo operation |
| `POST /sessions/:sessionId/scenes/:sceneId/audio` | Tạo/thử lại audio của văn bản đã lưu |
| `GET /sessions/:sessionId/scenes/:sceneId/audio.mp3` | Phát MP3 theo cảnh có xác thực, hỗ trợ HTTP Range |
| `POST /sessions/:sessionId/scenes/:sceneId/questions` | Tạo câu trả lời theo nhánh của cảnh đang xem |
| `GET /sessions/:sessionId/scenes/:sceneId/questions` | Đọc lại các câu hỏi/câu trả lời của cảnh, không gọi AI |
| `PATCH /sessions/:sessionId/progress` | Lưu cảnh/vị trí tiếp tục với kiểm tra revision |
| `PATCH /sessions/:sessionId` | Ẩn/hiện phiên, không mặc định xóa audio trên dịch vụ |
| `GET /operations/:operationId` | Đọc trạng thái và kết quả của tác vụ thuộc tài khoản |
| `POST /operations/:operationId/retry` | Thử lại có chủ đích bước đã lỗi/bị gián đoạn, giữ phần kết quả đã lưu |

Tác vụ mới cần AI/TTS trả `202` cùng `sessionId`/`operationId` và bước đang xử lý; app theo dõi có backoff, dừng polling khi màn hình không hoạt động rồi đọc lại khi quay về. Nhánh/audio đã có trả kết quả ngay. Tạo câu trả lời cũng dùng operation để thống nhất xử lý tác vụ dài.

Các POST có thể tạo chi phí nhận `Idempotency-Key`, gắn với tài khoản, resource và fingerprint của request. Cùng key nhưng khác payload trả lỗi xung đột. Response lỗi có `code`, thông báo tiếng Việt, có được thử lại hay không và `requestId`.

Operation có trạng thái `queued`, `running`, `succeeded`, `failed`, `interrupted`; ghi bước text/TTS/upload để phục hồi phần đã có. Worker chỉ claim một công việc bằng cập nhật nguyên tử, có lease. Sau backend restart, tác vụ chạy dở không được mặc định gọi lại provider khi chưa kiểm tra dữ liệu đã lưu. Không hứa “exactly once” cho lời gọi bên ngoài khi mất phản hồi.

Gửi lại POST với cùng idempotency key là đọc lại operation/kết quả đó, không tự khởi động lần gọi trả phí mới nếu operation đã lỗi. Retry dùng endpoint riêng, kiểm tra chủ sở hữu, trạng thái có thể thử lại và số lần cho phép; tăng attempt bằng cập nhật nguyên tử. Khi text đã có, retry audio chỉ chạy phần audio còn thiếu. Khi chưa xác định được provider đã xử lý hay chưa, giữ trạng thái interrupted và nêu rõ giới hạn trước khi cho phép thử lại. App cũng có thể đọc lại lịch sử hỏi đáp mà không gửi lại câu hỏi.

## 7. Thiết kế AI

### Sinh cảnh

- Gửi thiết lập bất biến, các cảnh trên đường đi, lựa chọn vừa chọn và vị trí hiện tại; không gửi toàn bộ cây đã khám phá.
- Trả JSON gồm text, choices, ending và phần diễn biến cần đối chiếu; server gán/kiểm tra ID và giới hạn.
- Lưu output đã kiểm tra trước khi TTS. Khóa nội dung của cảnh đã phát hành trong phiên.
- Một giọng đọc mặc định; cache audio theo scene/content hash/voice. Ghi nhận token, thời gian text/TTS và số retry.
- Kiểm tra yêu cầu ngoài chủ đề và nội dung không phù hợp; nếu output bị chặn/hỏng, không hiển thị như một cảnh thành công. Đây là kiểm soát cơ bản, không phải cam kết an toàn tuyệt đối.

Structured output giúp kiểm soát định dạng; vẫn phải đánh giá giá trị, logic và ngữ nghĩa. Đối chiếu [tài liệu Gemini](https://ai.google.dev/gemini-api/docs/structured-output?lang=rest) và model thực tế trong task pilot; không hardcode theo model cũ hoặc danh sách có trong skill.

### Hỏi “Vì sao?”

Server truy vết từ cảnh đang xem về root. AI chỉ được sử dụng ngữ cảnh đó, trả `answer`, trạng thái đủ/thiếu thông tin và `evidence` gồm ID cảnh/câu trích. Khi đủ thông tin, câu trích phải tồn tại và ID phải thuộc đường đi cho phép; khi thiếu thông tin, evidence có thể rỗng và phản hồi phải nêu giới hạn.

Không xem một câu trích đúng là bằng chứng câu trả lời đúng về nghĩa. Bộ đánh giá phải có câu hỏi ngoài truyện, câu hỏi về cảnh tương lai và câu hỏi chỉ có đáp án ở nhánh khác.

## 8. Thứ tự triển khai và các mốc nghiệm thu

| Mốc | Đầu ra phải quan sát được | Task chính |
|---|---|---|
| G0 — nền chạy được | App Compose cài trên máy thật, gọi backend, hiển thị text và phát audio từ pilot AI/TTS thật | KQ-001 đến KQ-006 |
| G1 — hợp đồng và UI thống nhất | Schema/API có ví dụ lỗi; prototype luồng đầy đủ với nội dung thật; model data có kiểm tra | KQ-004, KQ-007 đến KQ-010 |
| G2 — một hành trình hoàn chỉnh | Tạo phiên → chọn → kết thúc → lưu/mở lại; audio đúng cảnh và retry không tạo lại text | KQ-011 đến KQ-015, KQ-019 đến KQ-022 |
| G3 — điểm khác biệt chạy được | Thử nhánh khác giữ nhánh cũ; danh sách hành trình đúng; hỏi đáp không lẫn ngữ cảnh | KQ-016 đến KQ-018, KQ-023 đến KQ-026 |
| G4 — đủ chất lượng sử dụng | UI hoàn thiện, quyền tài khoản đúng, phục hồi khi lỗi, số đo thực tế và kiểm tra máy thật | KQ-027 đến KQ-033 |
| G5 — bàn giao | APK, source, hướng dẫn, báo cáo/slide và bằng chứng demo khớp phiên bản cuối | KQ-034, KQ-035, KQ-040 |

Các task có thể thực hiện khi phụ thuộc đã hoàn thành; ID không phải ngày thực hiện. Ưu tiên đóng G0 trước khi đầu tư thêm màn hình phụ. P1 chỉ được mở khi G4 đạt.

## 9. Tiêu chí kiểm thử và đánh giá

| Lớp | Tình huống bắt buộc | Bằng chứng |
|---|---|---|
| Backend deterministic | Schema, quyền sở hữu, lựa chọn lạ, giới hạn cảnh, request trùng/đồng thời, thao tác progress cũ | Test tích hợp qua database test riêng; không dùng database thật của bạn |
| Android state/navigation | Loading/error/retry, back, rotation, mở lại, đổi nhánh và không tạo lặp từ UI | Unit/Compose UI tests cho hành vi quan trọng và kiểm tra thiết bị |
| Playback | Audio focus, khóa màn hình, mở mini-player, đổi cảnh/nhánh, mất mạng khi nghe | Kiểm tra máy thật, log và video ngắn khi cần |
| AI sinh truyện | Ít nhất 10 phiên bao phủ 3 chủ đề, thử cả lựa chọn khác | Lưu input/output, model/prompt version và nhận xét nhất quán/ảnh hưởng lựa chọn |
| AI hỏi đáp | Bộ khoảng 30 câu: có căn cứ, thiếu căn cứ và dữ kiện chỉ có ở nhánh khác | Bảng chấm câu trả lời và evidence; phân biệt sai trích dẫn với sai suy luận |
| UI và sử dụng | Nội dung dài, font lớn, màn hình nhỏ/lớn, TalkBack; thử với người dùng ngoài nhóm khi có thể | Ảnh màn hình đã quan sát và ghi nhận lỗi/feedback thực tế |

Mục tiêu nghiệm thu đề xuất: toàn bộ kiểm tra deterministic quan trọng phải pass; không còn lỗi làm mất/ghi đè nhánh hoặc lộ phiên tài khoản khác. Với mẫu AI, đặt mục tiêu ít nhất 80% phiên đạt đồng thời nhất quán và phản ánh lựa chọn theo rubric đã ghi trước; không dùng điểm trung bình để che lỗi nghiêm trọng về nội dung hoặc căn cứ. Các tỷ lệ này là mục tiêu, chưa phải số đo đạt được.

Đo riêng thời gian tạo text, TTS/upload và tổng chờ; ghi số request, token và chi phí theo biểu giá tài khoản thực tế. Chốt ngưỡng thời gian chờ sau pilot; chưa hứa phản hồi tức thời hoặc mức phí cố định. Test mock không được ghi như bằng chứng đã gọi dịch vụ thật.

## 10. Rủi ro và cách giảm phạm vi

| Rủi ro | Cách xử lý trong kế hoạch |
|---|---|
| API key/quota/model hoặc TTS không dùng được | Pilot trước, adapter cấu hình được; chỉ chọn dịch vụ sau lời gọi thật |
| Viết client mới tốn hơn dự kiến | Giữ một module, tập trung luồng chính; không xây lại mọi màn hình KiDoBooks |
| Text/TTS chờ lâu | Tách trạng thái, giữ text khi audio chưa có, giảm độ dài; chưa bật prefetch cả cây |
| Truyện không phản ánh lựa chọn | Bộ tình huống cố định, sửa prompt/context và giảm số cảnh; không che bằng việc chỉ demo truyện lưu sẵn |
| Retry gây trùng hoặc tốn phí | Operation bền vững, claim nguyên tử, idempotency, ghi kết quả từng bước; không retry vô hạn |
| UI nhiều hiệu ứng nhưng khó dùng | Prototype toàn luồng, kiểm tra nội dung thật và giảm hiệu ứng làm chậm tương tác |
| Nhóm chưa biết thiết kế/vẽ | Compose Preview, Material 3, bộ ảnh có sẵn và danh sách nhánh đơn giản; không tự vẽ minh họa theo từng cảnh |
| Máy Android Studio khác nhau không chạy được | Wrapper/phiên bản chung, SDK/JDK và môi trường riêng từng máy, hướng dẫn mở đúng `android/` và chạy backend riêng |
| P0 chưa đạt nghiệm thu | Dừng P1; ưu tiên sửa luồng và lỗi mất dữ liệu trước nâng cấp |

## 11. Barem và gói bàn giao

Barem gốc nằm trong `tk/Project Evaluation.pptx` (t?i li?u c?c b?, kh?ng ??a l?n Git): chạy được 5đ; ý tưởng mới +1đ; công nghệ mạng đã học +2đ; khả năng dùng thực tế +2đ. UI, chức năng chạy đúng và chất lượng báo cáo cũng được xem xét. Điểm thực tế do giảng viên đánh giá.

- Chạy được: APK chạy trọn hành trình và có đường phục hồi lỗi.
- Ý tưởng mới: bảng đối chiếu KiDoBooks/KidoQuest, demo hành động thay đổi diễn biến và hỏi đáp có căn cứ.
- Công nghệ mạng: chứng minh REST, auth, dữ liệu server, lời gọi AI/TTS và tải audio; đối chiếu với nội dung môn học thực tế.
- Dùng thực tế/UI: tiếp tục phiên, phát nền, thông báo dễ hiểu và feedback thử sử dụng.

Gói cuối gồm source `android/`/`backend/`, APK, README chạy được từ máy khác, `.env.example` không chứa secret, sơ đồ và tài liệu API/dữ liệu, kết quả kiểm thử, báo cáo/slide và video dự phòng. Demo khoảng 5–7 phút; phân biệt phiên tạo trực tiếp và phiên đã lưu.

Bản đồ án trước hết cần chạy từ Android Studio và có APK dùng thử cài được. Nếu nộp release APK có ký thì cấu hình ký riêng, không đưa mật khẩu/khóa ký vào repository. KQ-035 phải thử mở `android/`, Sync/build/Run trên máy còn lại bằng SDK/JDK và cấu hình backend của máy đó; không coi việc cài APK trên một máy là đã chứng minh tái lập được toàn bộ môi trường.

Theo dõi trạng thái và bằng chứng từng task trong [TASKS_KidoQuest.md](TASKS_KidoQuest.md). Pilot sinh text qua 9Router, tạo MP3 bằng Azure Speech và phục vụ file cục bộ đã chạy. Tích hợp Android và lưu media theo từng cảnh tiếp tục theo checklist.
