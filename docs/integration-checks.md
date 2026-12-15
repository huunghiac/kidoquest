# Ca kiểm thử tích hợp và chuẩn bị nghiệm thu

Dùng tài khoản, MongoDB và thư mục media thử. Không dùng dữ liệu thật, chia sẻ token hoặc commit `.env`. [Hợp đồng API](api.md) · [Demo Android Studio](../README.md#demo-trong-android-studio) · [Checklist task](../TASKS_KidoQuest.md).

## KQ-004/KQ-030 — Request mẫu và ca lỗi

Chạy PowerShell sau khi có phiên đã tạo, `login` là kết quả đăng nhập và `sessionId` là ID phiên thử. Các lệnh PATCH thay đổi **phiên thử**; GET không tạo tác vụ.

```powershell
$base = 'http://127.0.0.1:3000/api/v1'
$auth = @{ Authorization = "Bearer $($login.accessToken)" }
$library = Invoke-RestMethod "$base/sessions?limit=20" -Headers $auth
$sessionUrl = "$base/sessions/$sessionId"
$detail = Invoke-RestMethod $sessionUrl -Headers $auth
$progress = $detail.session.progress
$body = @{ sceneId = $progress.sceneId; positionMs = 1200; revision = $progress.revision } | ConvertTo-Json
Invoke-RestMethod "$sessionUrl/progress" -Method Patch -Headers $auth -ContentType 'application/json' -Body $body
$body | curl.exe -sS -i -X PATCH -H "Authorization: $($auth.Authorization)" -H 'Content-Type: application/json' --data-binary '@-' "$sessionUrl/progress"

$create = @{ characterName = 'Bong'; themeId = 'forest'; goalId = 'help'; maxDepth = 3 } | ConvertTo-Json
$postHeaders = $auth.Clone()
$postHeaders['Idempotency-Key'] = [guid]::NewGuid().ToString('N')
Invoke-RestMethod "$base/sessions" -Method Post -Headers $postHeaders -ContentType 'application/json' -Body $create | Out-Null
$replay = Invoke-RestMethod "$base/sessions" -Method Post -Headers $postHeaders -ContentType 'application/json' -Body $create
Invoke-RestMethod "$base/operations/$($replay.operationId)" -Headers $auth
```

Hai POST ở trên có thể sinh một truyện và MP3, dùng quota thật nếu backend đang nối Gemini/Azure. Để kiểm retry MP3 mà không tốn quota, dùng fixture lỗi TTS trong `npm test`; không cần cố tình làm hỏng khóa Azure.

| Ca | Thực hiện | Kết quả cần ghi |
|---|---|---|
| Ghi trùng revision | Gửi cùng snapshot hai lần; lần sau không đổi payload | Lần đầu `200` với revision mới; lần sau `409 PROGRESS_CONFLICT`. App GET lại phiên, không gắn revision mới vào snapshot cũ. |
| Ẩn và hiện lại | PATCH phiên với `{"archived":true}`, đọc `GET /sessions?archived=true`, rồi PATCH `false` | Phiên chuyển danh sách; chi tiết, cảnh, MP3 và tiến độ còn nguyên. |
| Mất phản hồi POST | Gửi tạo phiên, chọn nhánh hoặc hỏi đáp; bỏ qua phản hồi đầu. Gửi lại đúng URL/body/`Idempotency-Key` | Cùng kết quả/tác vụ; không chạy thêm AI/TTS. Không bật thao tác retry tác vụ chỉ vì mất mạng. |
| Retry MP3 | Đọc `scene.audio.operationId`, GET operation lỗi; nếu `retryable: true`, POST `/operations/{operationId}/retry` với key mới và `{"attempt":1}` (thay bằng attempt hiện tại) | Theo dõi ID audio mới. Chữ/lựa chọn không đổi; gửi trùng cùng key không thêm lượt. |
| Hỏi đáp và đổi cảnh | POST `/sessions/{sessionId}/scenes/{sceneId}/questions` với key mới và `{"question":"Ai cần được giúp ở cảnh đầu?"}`. Chuyển cảnh lúc đang chờ. GET operation rồi GET kết quả theo `result.questionId` ở cảnh gốc | Không gắn phản hồi vào cảnh vừa chuyển tới. Mở lại lịch sử dùng GET, không gọi Gemini. |
| Restart/thoát app | Lưu vị trí khác `0`, thoát app; mở từ thư viện. Lặp sau restart backend, giữ DB và media. Nếu đang tạo audio, kiểm chữ không mất | Đúng phiên/cảnh/vị trí; mở lại không sinh tác vụ mới. Đừng đánh dấu đạt chỉ vì API trả đúng. |

Bộ `npm test` với `MONGODB_TEST_URI` đã có test quyền dữ liệu, revision, retry audio, hết lease, mở lại MP3 sau restart và đọc lịch sử không tái sinh. Ca app phải chạy lại trên bản Android đã nối; test mock không thay cho ca app.

### Bằng chứng trên bản debug, Pixel_8 API 37 — 30/11/2026

- Backend: 17 test đạt với MongoDB, 15 test live tắt mặc định. `PATCH /progress` lần đầu lưu `positionMs: 1200`; gửi lại body cũ nhận `409 PROGRESS_CONFLICT`, GET xác nhận vị trí không đổi.
- App: đăng nhập tài khoản thử, tạo và đi đến cảnh 5/5; cảnh cuối không có lựa chọn. Về cảnh 4, chọn lại và nghe cảnh 5. API vẫn có đúng 5 cảnh; không sinh lại cảnh khi chọn lại.
- Phát được MP3 mỗi cảnh; tua lùi 10 giây ở cảnh 1 kéo thời gian từ khoảng 7 giây về đầu. Cảnh 2 lần đầu lỗi `TTS_FAILED` nhưng chữ và lựa chọn vẫn dùng được. Retry qua API trên `create_audio` sinh ID mới; lặp request cùng key dùng lại ID mới. Text/lựa chọn không đổi. Quay về cảnh 2 trên app nghe được MP3 ở lần thứ hai.
- Đăng xuất tài khoản cũ, đăng ký tài khoản khác trong app, mở lại sau khi dừng tiến trình vẫn nhận đúng tài khoản mới. API trả thư viện rỗng cho tài khoản mới và `404` nếu đọc phiên cũ bằng tài khoản mới. Điều này chỉ kiểm khôi phục **đăng nhập** và quyền API, không kiểm tiếp tục đúng cảnh/vị trí nghe. Trang chủ và thư viện chưa nối phiên thật.
- Build debug, lint, 9 unit test và 8 instrumentation test đạt. Ảnh kiểm thử cục bộ ở `android/build/reports/kq-verification/`. Chưa kiểm máy thật/LAN, phát nền, retry trên UI hay khôi phục phiên/vị trí. Ở lượt kiểm tra này KQ-030 còn mở; xem kết quả bổ sung bên dưới.

### KQ-021/KQ-022/KQ-024/KQ-028 — Kiểm thử phần E trên Pixel_8

- **Media3.** Backend Express và MongoDB cục bộ phục vụ WAV 18 giây qua endpoint audio có xác thực. Request `Range` trả `206` và đúng header WAV. Khi tắt màn hình, hệ thống báo `Asleep` và session vẫn `PLAYING`. Khi bật Keyguard dạng vuốt, xác nhận `mIsShowing=true`, session vẫn phát. Lệnh pause qua media session chuyển sang `PAUSED` khi màn hình đang khóa.
- **Tiến độ.** Tua cảnh 2 đến 7.770 ms, kiểm tra API lưu đúng cảnh và vị trí, `am force-stop`, rồi mở lại từ **Thư viện → Mở lại**. UI hiện cảnh 2, mốc `0:07` và player khôi phục 7.770 ms. Đi tiếp tới cảnh kết đã lưu vẫn giữ 4 cảnh và 0 tác vụ sinh nội dung trong phiên fixture. [PlaybackProgressWriterTest](../android/app/src/androidTest/java/com/example/kidoquest/story/PlaybackProgressWriterTest.kt) kiểm tra `409`, đọc revision mới và bỏ bản ghi đến muộn của cảnh cũ.
- **Trang chủ và thư viện.** **Tiếp tục** mở thẳng cảnh 2 từ trang chủ. Kiểm tra 21 phiên, API trả 20 + 1 và UI hiển thị phiên thứ 21 sau khi bấm **Tải thêm hành trình**. Thao tác **Ẩn** chuyển phiên sang danh sách đã ẩn, **Hiện lại** đưa phiên về danh sách chính.
- **Giao diện.** Quan sát màn truyện ở trạng thái sẵn sàng, đang đệm và cảnh kết có lỗi audio. Cảnh kết vẫn hiển thị đủ nội dung và bỏ điều khiển audio của cảnh trước. Ở 320 × 640 dp, chữ 150%, trình phát vẫn truy cập được khi cuộn và nút tốc độ tự xuống dòng. Ảnh và log trong `android/build/reports/kq-e/`, bỏ qua khi commit.
- **Build và kiểm thử tự động.** `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` và `lintDebug` thành công. 14 unit test và 13 instrumentation test đạt. [StoryPlaybackServiceTest](../android/app/src/androidTest/java/com/example/kidoquest/story/StoryPlaybackServiceTest.kt) kiểm tra phát nền, kết nối lại controller, seek/tốc độ và tạm dừng khi ứng dụng nhận `AUDIOFOCUS_LOSS_TRANSIENT`, sau đó phát tiếp khi lấy lại focus.
- **Môi trường.** Pixel_8 AVD chạy Android 16. Phiên fixture có nội dung tiếng Việt và không tiêu quota. Khóa Gemini/Azure chưa được cấu hình trong đợt này. Bằng chứng MP3 sinh từ Azure nằm ở lượt demo trước. Điện thoại thật/LAN thuộc KQ-032.

### KQ-030 — Mất kết nối và phục hồi trên Pixel_8

Bản debug từ `4de015e` cộng bản sửa retry audio. Pixel_8 AVD (API 37), tài khoản và gói cài thử riêng. Dùng API sản phẩm, worker, MongoDB và lưu trữ media thật trên cùng máy; thay nguồn truyện và TTS bằng fixture, dùng MP3 âm mẫu. Không dùng khóa Gemini/Azure. Tạo phiên thử có cảnh gốc qua API, sau đó thao tác chọn nhánh, retry và mở lại từ UI Android.

| Ca | Thao tác và kết quả đối chiếu UI/API |
|---|---|
| Mất mạng trước khi gửi | Bật chế độ máy bay, chọn nhánh. App hiện lỗi kết nối và **Thử lại**; MongoDB vẫn chỉ có cảnh gốc và 2 tác vụ. |
| Server nhận POST, app mất phản hồi | Nối lại mạng, bấm **Thử lại**. Backend thử ngắt phản hồi `202` sau khi nhận lựa chọn. Bấm **Thử lại** lần nữa: cùng `Idempotency-Key`, mở đúng cảnh 2. Trước và sau lần gửi lại đều có 2 cảnh, 4 tác vụ, chỉ 1 lần gọi sinh nhánh. |
| TTS lỗi, retry trên UI | Tạo lỗi TTS ở cảnh 2. Trước sửa: còn chữ và 2 lựa chọn nhưng không có nút retry. Sau sửa: mở cảnh đã lưu không tự tạo audio; bấm **Thử lại** gửi attempt hiện tại, nhận ID audio mới. Tác vụ `create_audio` lần 2 thành công. Trước/sau lần bấm: 3 cảnh, 6/7 tác vụ; ID cảnh, hash chữ và lựa chọn giữ nguyên. Thanh phát và tua dùng được. |
| App chết và backend restart | Tua cảnh 2, đợi API xác nhận `positionMs: 8267`. Force-stop gói thử, dừng và khởi động lại tiến trình Node với cùng DB/media. Khi `/ready` trả 200, mở **Thư viện → Mở lại**. UI hiện cảnh 2/3 ở `0:08`; API giữ đúng ID phiên/cảnh và 8.267 ms. Bộ 3 cảnh và 7 tác vụ không đổi. |

Phiên `6b154cec8bf373991028fed6`, cảnh gốc `6b154cec8bf373991028fee2`, cảnh 2 `6b154d308bf373991029002a`. Tác vụ audio cảnh 2 lần đầu `6b154d308bf373991029002c` thất bại; lần 2 `6b154e468bf37399102904f7` thành công. Cảnh 3 đã tồn tại trước khi bấm retry ở cảnh 2.

Kiểm tra bổ sung: 15 unit test Android đạt, `lintDebug` thành công. Bộ instrumentation trên gói thử có hậu tố gặp lỗi tên gói và timeout audio focus; chạy lại `:app:connectedDebugAndroidTest` trên gói debug chuẩn đạt 19/19, không bỏ qua. Backend với MongoDB: 19 đạt, 17 bỏ qua. Không chạy lại bộ 10 ca AI.

Ảnh và cây UI trước/sau tại `android/build/reports/kq030/`; bản ghi API/MongoDB và sự kiện server tại `backend/build/kq030-local/` (cục bộ, không commit). Kết quả chỉ xác nhận ca mất mạng và vòng đời đã nêu. Không kiểm điện thoại thật/LAN hoặc phát offline, không đánh giá chất lượng hay usage AI live.

## KQ-023 — Ranh giới cây hành trình

`SavedJourneyScreen` nhận metadata và danh sách `JourneyScene` từ chi tiết phiên. Caller map `scenes`, truyền `rootSceneId` và ID cảnh thực sự đang xem. `onOpenScene(sceneId)` chỉ mở cảnh đã lưu; `onTryChoice(sceneId, choiceId)` nối action chọn nhánh. Bạn giữ màn truyện chốt điểm mở theo ID và cách cập nhật tiến độ. Thành phần cây không truyền player, token, HTTP hay trạng thái thư viện vào UI. Tại trần 15 cảnh, chỉ vô hiệu thử nhánh mới.

### Thử lại demo trên Pixel_8 — 07/12/2026

- Tắt MongoDB trước khi bật backend kiểm thử: `/ready` trả 503. Bật MongoDB sau đó: cùng tiến trình lên 200, không restart. Suite backend với MongoDB và tắt live: 22 đạt, 17 bỏ qua.
- `gradlew.bat assembleDebug testDebugUnitTest lintDebug connectedDebugAndroidTest` đạt: 15 unit test, 21 test thiết bị. Ca audio focus dùng clip đủ dài và chủ động đọc tiến độ khi màn hình tắt, không dựa vào cập nhật từ Compose.
- APK debug API 37: đăng nhập tài khoản thử, tạo phiên 5 cảnh. Cho tác vụ mở đầu lỗi một lần và bấm **Thử lại**; không tạo phiên thứ hai. Đi tới cảnh 5, thử nhánh còn lại từ hành trình, gửi một câu **Vì sao?** và thấy trích dẫn. Truyện và hỏi đáp dùng fixture; Azure tạo 6 MP3 thật.
- Phát và tua cảnh ở nhánh phụ; MongoDB lưu vị trí 5.641 ms. Sau force-stop, **Thư viện → Mở lại** về đúng nhánh/cảnh; UI hiện `0:05`, bấm **Phát** và thời gian tiến lên. `usage:report` không đổi trước/sau mở lại. Ảnh `01-retry-opening.png` đến `08-resumed-azure.png` trong `android/build/reports/kq031/`. Bằng chứng cũ KQ-030 sao lưu tại `backend/build/kq030-backup/`.
- Lượt fixture này không phải demo Gemini/Azure hoàn chỉnh. Ở lượt đánh giá dùng alias cũ, 9Router liệt kê alias nhưng trả HTTP 503 khi sinh nội dung. Xem [lượt đánh giá v3](story-evaluation.md#lượt-chạy-đủ-10-ca-v3--07122026).

### Gemini và Azure thật trên Pixel_8 — 07/12/2026

- **Phiên 3 cảnh, không fixture:** alias `gemini` trả model `gemini-4-hydrogen`; cảnh đầu mất 38.387 ms ở provider. Đến cảnh kết, cả 3 MP3 Azure `vi-VN-HoaiMyNeural` giải mã được và đã kiểm phát trên app. **Vì sao?** trả hai câu trích nguyên văn. Force-stop rồi **Thư viện → Mở lại** khôi phục cảnh 3 ở 6.589 ms; `AiUsage` giữ 7 dòng, không gọi lại Gemini/Azure.
- Phiên 3 cảnh ghi 22.074 token từ 4 phản hồi Gemini, 1.237 ký tự trước SSML từ 3 lượt Azure. Ảnh/log cục bộ trong `android/build/reports/gemini-live-smoke/` và `backend/build/gemini-live-smoke/`.
- **Phiên 5 cảnh, không fixture:** trên backend có timeout Gemini 90 giây, tạo phiên Rừng xanh, tới cảnh 5, rồi chọn nhánh còn lại của cảnh đầu từ **Xem hành trình**. Phiên giữ đủ 5 cảnh đường chính và 1 cảnh nhánh phụ. **Vì sao?** trên nhánh phụ trả đúng lý do lối về bị chặn, với một đoạn trích nguyên văn từ cảnh đầu. Cả 6 MP3 Azure giải mã được bằng `ffmpeg`; xác nhận phát trên cảnh gốc và nhánh phụ.
- **Mở lại phiên 5 cảnh:** tạm dừng ở nhánh phụ, force-stop, rồi **Thư viện → Mở lại** về đúng cảnh nhánh ở 5.973 ms (UI `0:05`). `AiUsage` giữ nguyên cả 13 ID và `usage:report` không đổi. 7 lời gọi Gemini (`gemini-4-hydrogen`) báo 42.887 token; cảnh đầu 19.459 ms, nhánh chậm nhất 55.591 ms, hỏi đáp 30.084 ms. 6 lượt Azure ghi 2.503 ký tự trước SSML. Ảnh/log cục bộ trong `android/build/reports/gemini-live-5scene/` và `backend/build/gemini-live-5scene/`.
- Sau đổi timeout: backend với MongoDB đạt 22 test, 17 ca live tắt; Android `assembleDebug testDebugUnitTest lintDebug` đạt, 15 unit test và 0 lỗi lint. Ngày 08/12/2026, chạy lại `connectedDebugAndroidTest` trên Pixel_8: **21/21 đạt**, không lỗi, không bỏ qua. XML và log giữ cục bộ trong `android/build/reports/kq031-rerun-20261208/`.
- Hai phiên trên là bằng chứng tích hợp app, không tính vào [bộ đánh giá KQ-031 qua alias `gemini`](story-evaluation.md#đánh-giá-v3-qua-alias-gemini--0708122026).

### Đổi giọng mặc định sang Harper `audiobook` — 10/12/2026

- So sáu giọng Azure trên cùng cảnh mở đầu KQ-031; cả sáu trả MP3 giải mã được. Nhóm chọn mẫu 03, `vi-VN-Harper:MAI-Voice-2.1` với style `audiobook`. Đây là đổi mặc định phía backend, không thêm màn chọn giọng KQ-038. MP3 cũ giữ nguyên.
- Gọi lại qua `synthesize()` bằng cấu hình mặc định: nhận MP3 24 kHz dài 30,84 giây trong 3.825 ms. Mẫu so và lần chạy lại giữ cục bộ trong `backend/build/tts-compare/` và `backend/build/tts-harper-live/`.
- Trước merge: suite backend với MongoDB thử riêng và `KIDOQUEST_TEST_AUDIO_LIVE=1` đạt 26, lỗi 0, bỏ qua 16. Ca Azure live dùng text fixture, trả 20.736 byte MP3 qua API sản phẩm, không gọi Gemini.
- Sau merge và cập nhật fixture xác minh email/hỏi đáp: suite MongoDB riêng đạt 30, lỗi 0, bỏ qua 17 ca live. Chạy riêng ca Azure với Harper `audiobook`: đạt, trả 21.888 byte MP3 qua API sản phẩm, không gọi Gemini. Android `assembleDebug testDebugUnitTest lintDebug` đạt, 16 unit test và 0 lỗi lint.
- Chưa nghe Harper trên Pixel_8 hoặc thử chọn ảnh đại diện trên API 24–27. Bằng chứng KQ-031 phía trên vẫn là lượt chạy với giọng cũ.

## KQ-033–KQ-035/KQ-040 — Kịch bản và đầu ra

1. Trên bản clone sạch, mở module `android/`, chọn JDK đi kèm Android Studio và SDK 37. Từ `android/`, chạy `./gradlew.bat assembleDebug testDebugUnitTest lintDebug`; APK debug ở `app/build/outputs/apk/debug/app-debug.apk`. Khi chạy app trên điện thoại thật qua USB, làm theo [hướng dẫn ADB reverse](../README.md#chạy-trên-điện-thoại-android-thật-qua-usb). Kiểm tra trên máy thành viên còn lại trước khi chốt.
2. Khởi động MongoDB, 9Router và backend; kiểm tra `/ready`, quota Gemini/Azure và phát thử một MP3. Dùng tài khoản demo riêng. Luồng demo: đăng nhập, tạo truyện 5 cảnh, đi đến kết thúc, nghe lại, thử nhánh và hỏi đáp; trình bày tính năng nào chưa nối thay vì giả lập kết quả.
3. Thu số liệu và ảnh từ cùng commit: thiết bị/build, số ca đạt/trượt, latency, model, quota và lỗi còn mở. Báo cáo ghi Android Compose và luồng truyện phân nhánh là phần mới; nguồn Java/XML cũ chỉ để tham khảo. Không lấy kết quả fixture làm số liệu thật.
4. Chỉ đóng nghiệm thu khi APK/source chạy trên máy còn lại, luồng đã chốt có bằng chứng và gói không kèm khóa, `.env`, `local.properties`, DB hoặc audio thử.

```mermaid
flowchart LR
    App[Android Compose / Media3] --> API[Express API / worker]
    API --> DB[(MongoDB: phiên, cảnh, tác vụ, hỏi đáp)]
    API --> AI[9Router / Gemini: truyện và hỏi đáp]
    API --> TTS[Azure Speech]
    API --> Media[(Ổ đĩa backend: MP3)]
```
