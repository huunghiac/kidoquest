# KidoQuest backend

> Thiết lập đầy đủ trên máy mới (bao gồm Android Emulator/USB, `.env`, MongoDB, demo offline và demo AI thật): [docs/SETUP.md](../docs/SETUP.md).

## Trạng thái backend

- **Đã xong:** KQ-002 đã kiểm tra `/health` và `/ready` với MongoDB thật. KQ-003 đã chạy pilot sinh truyện, tạo MP3 và phục vụ file qua HTTP cục bộ. Xem kết quả và cách chạy ở bên dưới.
- **Hợp đồng bàn giao:** [API sản phẩm](../docs/api.md) ghi đường dẫn đã chạy, payload, response, lỗi và cách nối Android. `GET /story-options` còn là đề xuất.
- **Đã triển khai xác thực:** Các API ở `/api/v1/auth` chạy qua `npm start` với MongoDB. Xem [ví dụ gọi và mã lỗi](../docs/api.md#xác-thực-đã-triển-khai-kq-005).
- **Đã triển khai KQ-011:** API có xác thực tạo phiên và lưu cảnh đầu vào MongoDB. Chạy bằng `npm start` với MongoDB và 9Router. Xem [hợp đồng](../docs/api.md#trạng-thái-triển-khai-kq-011).
- **Đã triển khai KQ-012:** [API chọn nhánh](../docs/api.md#chọn-nhánh-đã-triển-khai-kq-012) sinh cảnh con theo lựa chọn và trả ngay cảnh đã lưu khi chọn lại.
- **Đã triển khai KQ-014:** Cảnh đầu và cảnh con mới tự tạo MP3 từ text đã lưu. API phát có xác thực và hỗ trợ seek. Xem [audio theo cảnh](../docs/api.md#audio-theo-cảnh-kq-014).
- **Android:** App Compose đã nối API truyện, xác thực, thư viện/tiến độ và hỏi đáp; Media3 phát audio qua endpoint xác thực. Xem [hướng dẫn demo Android Studio](../README.md#demo-trong-android-studio) và [bằng chứng tích hợp](../docs/integration-checks.md).
- **Giới hạn kiểm thử:** Fixture audio kiểm tra tích hợp và playback, không chứng minh pipeline Gemini/Azure. Cấu hình riêng khóa AI/TTS trong `.env` để chạy nội dung thật.

## Cài đặt và chạy backend

Cần Node.js từ 22.11 và npm. Chạy các lệnh sau trong thư mục `backend/`:

```powershell
npm ci
npm test
npm start
```

Trước khi chạy `npm start`, nếu máy chưa có `.env`, sao chép `.env.example` thành `.env`. Không ghi đè cấu hình đang dùng. Điền `MONGODB_URI` trỏ đến MongoDB local hoặc database demo của nhóm, `AI_BASE_URL`, `AI_MODEL`, `AI_API_KEY` theo 9Router và `AZURE_SPEECH_REGION`, `AZURE_SPEECH_KEY` cho MP3. Dùng alias Gemini có trên router của nhóm; kiểm tra model thực tế trong kết quả test. Mặc định `HOST=127.0.0.1`, `PORT=3000`.

Để bật đăng nhập xã hội, điền `GOOGLE_CLIENT_ID` (Web OAuth client ID), `FACEBOOK_APP_ID` và `FACEBOOK_APP_SECRET` trong `.env`. App Android cần Gradle properties `kidoquestGoogleWebClientId`, `kidoquestFacebookAppId`, `kidoquestFacebookClientToken` trong `%USERPROFILE%\.gradle\gradle.properties` hoặc khi build riêng bằng `-P...`; không ghi các giá trị này vào file Gradle được Git theo dõi. Không dùng chung Firebase; backend tự xác minh credential từ Google/Meta và cấp session KidoQuest. Facebook App Secret chỉ ở backend. Hướng dẫn API, lỗi email xung đột và yêu cầu OAuth app nằm trong [hợp đồng xác thực](../docs/api.md#xác-thực-đã-triển-khai-kq-005).

Để gửi mã kích hoạt đăng ký email/mật khẩu và mật khẩu mới khi quên mật khẩu, điền `SMTP_HOST`, `SMTP_PORT`, `SMTP_SECURE`, `SMTP_USER`, `SMTP_PASS` và `SMTP_FROM` trong `.env` (mẫu trong `.env.example`). Đăng ký email/mật khẩu gửi mã 4 chữ số có hiệu lực 10 phút; mỗi mã cho tối đa 5 lần thử. Người dùng có thể gửi lại mã từ màn hình chờ xác minh. Backend chưa cấp phiên cho tài khoản email/mật khẩu chờ kích hoạt. Đăng nhập Google/Facebook tiếp tục xác thực qua provider. Quên mật khẩu gửi mật khẩu mới ngẫu nhiên qua email; backend chỉ lưu mật khẩu dưới dạng băm. Không gửi thông tin SMTP qua chat hoặc commit vào Git. Nếu SMTP chưa cấu hình, đăng ký email trả lỗi dịch vụ email chưa sẵn sàng.

- `GET http://127.0.0.1:3000/health` trả 200 khi Express đang chạy.
- `GET http://127.0.0.1:3000/ready` trả 200 sau khi khởi tạo index và ping MongoDB thành công; trả 503 nếu DB chưa sẵn sàng. Nếu đã cấu hình `MONGODB_URI` nhưng MongoDB chưa sẵn sàng lúc khởi động, backend thử lại sau mỗi lần lỗi 5 giây.
- Swagger UI: mở `http://127.0.0.1:3000/api-docs` khi backend đang chạy. OpenAPI JSON nằm ở `http://127.0.0.1:3000/openapi.json`; đặc tả nguồn là [openapi.json](openapi.json). Swagger UI tải giao diện từ unpkg nên cần Internet để hiển thị; endpoint JSON vẫn phục vụ trực tiếp từ backend.
- Chạy `npm run demo:check` trước demo để ping MongoDB, tìm `AI_MODEL` trong `/v1/models` của 9Router và thử Azure Speech `issueToken`. Lệnh trả mã thoát khác 0 nếu có lỗi và không in thông tin xác thực. Preflight không sinh truyện/MP3, không xác nhận quota hay gói F0/S0. Xem gói của tài nguyên Speech trong Azure Portal và thử một phiên thật trước demo.
- Để kiểm tra riêng 9Router có **sinh nội dung thật** không, chạy `python scripts/check_9router.py` trong thư mục backend. Script dùng `.env` hoặc biến môi trường, không cần MongoDB hay Azure. `--list` chỉ liệt kê model, không sinh nội dung. `--model gemini --story` chọn alias `gemini` và gọi thêm một cảnh mở đầu nếu phép thử ngắn đạt. Các lượt sinh nội dung có thể dùng quota; script không tự retry.
- Backend tối đa 90 giây cho mỗi request sinh cảnh/hỏi đáp tới 9Router. Nếu hết thời gian mà chưa có phản hồi đầy đủ, tác vụ ghi `interrupted`, không tự gọi lại. Nếu 9Router trả lỗi HTTP, backend ghi `failed`; tác vụ chỉ có thể thử lại theo điều kiện hiện có của API.

Nếu dùng Docker Desktop cho MongoDB local, chạy MongoDB trong terminal riêng:

```powershell
docker run --rm --name kidoquest-mongo -p 127.0.0.1:27017:27017 -v kidoquest-mongo-data:/data/db mongo:8.0
```

Thêm `MONGODB_URI=mongodb://127.0.0.1:27017/kidoquest` vào `.env`, rồi chạy hoặc khởi động lại backend.

## Demo offline không dùng dịch vụ AI trả phí

Trên Windows có Docker Desktop, chạy `scripts/start-demo.cmd` trong Command Prompt. Script dùng MongoDB riêng trên `127.0.0.1:27018`, bật nội dung truyện và hỏi đáp mẫu theo nhánh, đồng thời đọc cảnh bằng giọng Windows có sẵn. Demo này không gọi 9Router, Gemini hoặc Azure và không ghi đè `.env`. Nội dung sinh là kịch bản demo xác định, không phải kết quả của một model AI. Giọng cục bộ khả dụng trên máy này là Microsoft Zira (en-US), nên cách đọc tiếng Việt có thể không tự nhiên.

Sau khi log báo `MongoDB, auth and opening indexes ready.`, mở app Android debug trên emulator và dùng API mặc định `http://10.0.2.2:3000`. Tạo tài khoản email/mật khẩu thử, tạo truyện, chọn nhánh, hỏi “Vì sao?” và bấm phát audio. Giữ cửa sổ backend mở trong lúc demo. Đóng cửa sổ sẽ dừng API; MongoDB thử tiếp tục chạy để giữ dữ liệu demo.

## Báo cáo request và token

Xem request và token phía router trên [dashboard 9Router](http://localhost:20128/dashboard) của máy chạy router. Nếu dùng chung router với công cụ khác, số tổng có thể gồm cả lượt ngoài KidoQuest. Dùng bộ lọc theo API key riêng của KidoQuest nếu dashboard hỗ trợ, hoặc dùng báo cáo dưới đây để xem riêng số liệu backend KidoQuest.

Backend sản phẩm ghi `AiUsage` vào MongoDB khi gọi AI cho cảnh đầu, nhánh, hỏi đáp hoặc khi gọi TTS. Các lần thử lại được đếm riêng; gửi lại request cùng `Idempotency-Key`, đọc kết quả đã lưu hoặc dùng lại MP3 không phát sinh lượt mới nếu không gọi provider.

Chạy từ thư mục backend với `MONGODB_URI` trỏ đúng database đang dùng (`.env` hoặc biến môi trường):

```powershell
npm run usage:report
npm.cmd run usage:report -- --since=2026-12-01
npm run usage:report -- --session 507f1f77bcf86cd799439011 --json
npm run --silent usage:report -- --json | Out-File -Encoding utf8 build/usage.json
```

Thay ID mẫu bằng ID phiên cần xem. Tạo thư mục `build/` trước khi xuất nếu chưa có. `--since` nhận ngày UTC hoặc timestamp ISO có múi giờ; có thể dùng cùng `--session`. Mặc định in Markdown theo loại tác vụ và model/giọng; JSON trả cùng số liệu. Không có endpoint hay màn hình quản trị.

- Request là lượt backend thử gọi provider, không phải lượt Android gọi API hay số lượt nội bộ của router. `OK` nghĩa là kết quả provider được chấp nhận, không bảo đảm bước lưu/upload sau đó thành công.
- Token lấy từ router, không tự ước lượng. Tổng chỉ cộng giá trị đã biết; bảng đếm riêng lượt AI thiếu tổng token. Dấu `—`/`null` là không có số liệu, khác `0`. p50/p95 đo lời gọi, tính cả lượt lỗi/gián đoạn được ghi.
- Ký tự TTS tính theo độ dài chuỗi JS trước khi bọc SSML.
- Không backfill. Lỗi ghi usage không chặn tác vụ chính; backend dừng đột ngột hoặc lỗi DB có thể làm thiếu dòng. Dùng DB thử riêng cho fixture; không gộp fixture vào số đo live.

## Kiểm thử bàn giao backend

Từ thư mục `backend/`, chạy suite với MongoDB thử riêng. Không dùng database demo/sản phẩm làm database test; test tạo và dọn database ngẫu nhiên trên MongoDB thử.

```powershell
$env:MONGODB_TEST_URI = 'mongodb://127.0.0.1:27017'
npm test
```

Suite mặc định không gọi dịch vụ trả phí. Kiểm tra phân trang, revision cũ, retry đồng thời, lease hết hạn, giữ chữ khi audio lỗi, và hỏi đáp không đọc chéo nhánh/tài khoản. Với 9Router đã cấu hình, test sau gọi Gemini ba lần từ cảnh fixture; xem [rubric và kết quả](../docs/story-evaluation.md):

```powershell
$env:MONGODB_TEST_URI = 'mongodb://127.0.0.1:27017'
$env:KIDOQUEST_TEST_ANSWER_LIVE = '1'
$env:AI_MODEL = 'ag/gemini-3.8-flash-low'
node --env-file=.env --test --test-name-pattern='answers three fixed' test/branch-api.db.test.js
Remove-Item Env:KIDOQUEST_TEST_ANSWER_LIVE
```

Chạy tiếp [luồng thật 3/5 cảnh](#kiểm-thử-toàn-luồng-api-kq-013) nếu cần kiểm lại Gemini/Azure, MP3, lưu vị trí và mở lại qua thư viện. [KQ-031](../docs/story-evaluation.md#kq-031--bộ-đánh-giá-trên-truyện-sinh-thật) có lượt đánh giá riêng trên 3 chủ đề, không gọi Azure. Không commit `.env`, credential, file MP3 hay log có thông tin đăng nhập.

## Kiểm thử chọn nhánh (KQ-012)

Từ thư mục `backend/`, đặt `MONGODB_TEST_URI` trỏ tới MongoDB thử riêng (đổi cổng nếu dùng cổng khác). Test tạo và dọn database ngẫu nhiên, không dùng `MONGODB_URI` trong `.env`.

```powershell
$env:MONGODB_TEST_URI = 'mongodb://127.0.0.1:27017'
node --test
```

Để gọi Gemini thật đúng một lần cho cảnh con (cảnh gốc dùng fixture), mở 9Router và chạy trong PowerShell riêng. Ví dụ sau dùng model đã kiểm chứng trên router hiện tại; nếu router khác, chọn ID Gemini từ danh sách model của router đó. Không ghi đè `.env`:

```powershell
$env:MONGODB_TEST_URI = 'mongodb://127.0.0.1:27017'
$env:KIDOQUEST_TEST_BRANCH_LIVE = '1'
$env:AI_MODEL = 'ag/gemini-3.8-flash-low'
node --env-file=.env --test --test-name-pattern='continues the selected branch once' test/branch-api.db.test.js
```

9Router có thể trả model khác với alias cấu hình. Kiểm tra `Model:` trong đầu ra trước khi ghi kết quả là Gemini. Test kiểm tra lưu cảnh và đọc lại; đối chiếu `choice` với `scene` để chấm ngữ nghĩa, không xem pass schema là pass nội dung.

## Kiểm thử toàn luồng API (KQ-013)

Cần MongoDB thử riêng, 9Router và Azure Speech đã cấu hình trong `.env`, cùng `ffmpeg` trong `PATH` để giải mã MP3. Test dùng API sản phẩm qua HTTP, không cần Android. Chạy từ thư mục `backend/`:

```powershell
$env:MONGODB_TEST_URI = 'mongodb://127.0.0.1:27017'
$env:AI_MODEL = 'ag/gemini-3.8-flash-low'
$env:KIDOQUEST_TEST_JOURNEY_LIVE = '3'
node --env-file=.env --test --test-name-pattern=journey test/scene-audio.db.test.js
if ($LASTEXITCODE -eq 0) {
    $env:KIDOQUEST_TEST_JOURNEY_LIVE = '5'
    node --env-file=.env --test --test-name-pattern=journey test/scene-audio.db.test.js
}
Remove-Item Env:KIDOQUEST_TEST_JOURNEY_LIVE
```

Mỗi lần chạy thành công gọi Gemini và Azure đúng một lần cho mỗi cảnh, gồm cả cảnh đầu. Alias model khớp 9Router hiện tại; kiểm tra tên model thực tế và đối chiếu lựa chọn với nội dung cảnh trong log. Test kiểm tra đăng nhập, cảnh theo `result.sceneId`, tệp MP3 giải mã được, quyền sở hữu, HTTP Range, kết thúc đúng độ sâu và mở lại không tạo job mới. Trần 15 cảnh dùng test fixture, không tiêu quota. Test tự dọn database và file thử, không hỗ trợ kiểm thử phát trên thiết bị.

## Audio sản phẩm (KQ-014)

Điền `AZURE_SPEECH_REGION` và `AZURE_SPEECH_KEY` trong `.env`, sau đó chạy `npm start`. Mặc định backend dùng `vi-VN-Harper:MAI-Voice-2.1` với style `audiobook`. Nếu `.env` đang đặt giọng cũ, xóa dòng `AZURE_SPEECH_VOICE` hoặc đặt `AZURE_SPEECH_VOICE=vi-VN-Harper:MAI-Voice-2.1`, rồi khởi động lại backend.

[MAI-Voice](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/mai-voices) đang public preview. Nếu tài nguyên Azure không dùng được Harper, đặt `AZURE_SPEECH_VOICE=vi-VN-HoaiMyNeural` và khởi động lại để dùng giọng cũ cho tác vụ audio mới. MP3 đã tạo và tác vụ đã lưu giữ nguyên giọng; backend không tự tạo lại audio hay tự đổi giọng khi retry. Thiếu cấu hình Azure không chặn lưu text; operation audio báo lỗi.

Backend ghi MP3 vào `STORY_MEDIA_DIR` (mặc định `build/story-audio` tính từ thư mục chạy). Dùng thư mục ghi được trên ổ NTFS hoặc filesystem hỗ trợ hard link; giữ thư mục khi restart/triển khai lại. MongoDB/Atlas không chứa byte MP3. Khi chạy nhiều instance, cần lưu trữ dùng chung; local hiện chỉ dùng cho một backend. Chưa cấu hình Cloudinary.

Để nghe thử qua API, lấy `audio.url` từ cảnh `ready` và tải bằng token của chủ phiên:

```powershell
curl.exe --fail -H "Authorization: Bearer $($login.accessToken)" "http://127.0.0.1:3000$($scene.audio.url)" -o scene.mp3
```

`$login` là kết quả signup/signin; `$scene` là cảnh từ `GET /api/v1/sessions/{sessionId}`. Chạy test fixture với MongoDB như ở mục trên. Để kiểm tra một lần gọi Azure thật (text dùng fixture, không cần 9Router):

```powershell
$env:MONGODB_TEST_URI = 'mongodb://127.0.0.1:27017'
$env:KIDOQUEST_TEST_AUDIO_LIVE = '1'
node --env-file=.env --test --test-name-pattern='live Azure Speech' test/scene-audio.db.test.js
```

## Chạy thử AI và giọng đọc

1. Mở 9Router. Kiểm tra `AI_BASE_URL`, `AI_MODEL` và `AI_API_KEY` trong `.env`.
2. Chạy `npm run pilot:story`. Lệnh gọi một lần qua giao diện OpenAI-compatible, kiểm tra JSON, in model/độ trễ/usage nếu router trả về và lưu cảnh vào `build/pilot/story.json`.
3. Điền `AZURE_SPEECH_REGION`, `AZURE_SPEECH_KEY` và tùy chọn `AZURE_SPEECH_VOICE`. Chạy `npm run pilot:tts` để đọc đúng cảnh đã lưu và xuất `build/pilot/story.mp3`. Khi TTS lỗi, chạy lại riêng lệnh này để giữ nguyên text.

4. Chạy `npm run pilot:media` rồi mở [story.mp3](http://127.0.0.1:3001/story.mp3) trong trình duyệt. Lệnh phục vụ file đã lưu qua HTTP trên máy hiện tại, kể cả yêu cầu tải từng đoạn. Dừng bằng Ctrl+C.

Thư mục `build/` và file `.env` được Git bỏ qua. MP3 trên ổ đĩa là storage của pilot cục bộ. Tích hợp Android (KQ-006) và lưu media theo từng cảnh (KQ-014) dùng cấu hình riêng khi triển khai.

## KQ-003 – Kết quả pilot

| Bước | Kết quả |
|---|---|
| Sinh truyện | 9Router alias `antigravity` trả `gemini-3.8-flash-n`, prompt `opening-vi-v1`, 16,974 giây. Router báo 4.096 token đầu vào và 176 token đầu ra, tổng 4.272 token. |
| Tạo giọng đọc | Azure Speech `vi-VN-HoaiMyNeural`, 2,186 giây, file MP3 155.376 byte. |
| Phục vụ media | Kiểm thử HTTP 200 trả đúng toàn bộ file với `Content-Type: audio/mpeg`. Yêu cầu 256 byte đầu nhận HTTP 206 và đúng dữ liệu. |

- Azure Speech F0 có 500.000 ký tự Neural TTS mỗi tháng và tối đa 20 lượt TTS thời gian thực mỗi phút. Theo dõi lượt gọi và ký tự trước SSML từ backend. Xem [hạn mức Azure](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/speech-services-quotas-and-limits#text-to-speech-quotas-and-limits-per-resource).
- Theo dõi số request và token trên dashboard 9Router. Hạn mức của kết nối Antigravity phụ thuộc tài khoản upstream; pilot chưa xác minh hạn mức của tài khoản AI. Kiểm tra hạn mức trước khi chạy nhiều phiên.
- Nghe lại MP3 qua HTTP đọc file sẵn, không gọi thêm AI hoặc TTS.


- [Tài liệu 9Router](https://github.com/decolua/9router)
- [Azure Text to Speech REST API](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/rest-text-to-speech)
- [Hợp đồng API dự thảo](../docs/api.md) và [JSON cho Compose Preview](../docs/fixtures/story-session.json)
## API thử cho Android (KQ-006)

Trong thư mục `backend`, chạy `npm run pilot:api` khi 9Router đang mở và `.env` đã có cấu hình Azure Speech. Base URL từ máy là `http://127.0.0.1:3002`; emulator cùng máy dùng `http://10.0.2.2:3002`. Android debug đã bật quyền INTERNET và cho phép HTTP với hai địa chỉ loopback của pilot. Ví dụ USB: chạy `adb reverse tcp:3002 tcp:3002` và build Android với `-PkidoquestPilotUrl=http://127.0.0.1:3002`. Đã kiểm chứng trên emulator, chưa thử USB trên máy thật.

| Endpoint | Request | Response |
|---|---|---|
| POST `/pilot/sessions` | `Idempotency-Key` và JSON `{"characterName":"Thỏ Bông","themeId":"forest"}` | 202 khi tạo, có `sessionId`, `operationId`, `status`, `step`. |
| GET `/pilot/operations/{operationId}` | — | `{operation}`. Khi `result.sceneId` xuất hiện, app có thể đọc cảnh ngay. |
| GET `/pilot/sessions/{sessionId}` | — | `{session, scenes}`. Đọc lại khi tác vụ kết thúc để cập nhật audio. |
| POST `/pilot/operations/{operationId}/retry` | Key riêng của lần thử và JSON `{"attempt":1}` (giá trị hiện tại từ operation) | 202 nếu chạy lại được. Nếu lỗi ở TTS thì dùng lại text đã lưu. |

Dùng một key mới cho mỗi lần bấm, giữ nguyên key khi gửi lại do mất mạng. Với yêu cầu lặp, backend trả lại trạng thái hiện tại (202 nếu còn chạy, 200 nếu đã kết thúc). Khi `audio.status` là `ready`, nối `audio.url` với base URL; URL là đường dẫn tương đối để dùng được từ cả máy và emulator. Máy chủ MP3 hỗ trợ HTTP Range.

Pilot lắng nghe trên loopback, giữ tối đa 10 phiên trong bộ nhớ, một tác vụ chạy tại một thời điểm và tối đa hai lần thử lại. Khởi động lại sẽ mất các phiên thử. Mỗi cảnh có hai lựa chọn để hiển thị; việc bấm lựa chọn chưa sinh cảnh con. Giữ API này cho phát triển cục bộ, vì nó không có xác thực và không lưu MongoDB. Xem [hợp đồng sản phẩm](../docs/api.md#luồng-tạo-cảnh-đầu-đã-duyệt) và [dữ liệu mẫu](../docs/fixtures/story-session.json) cho mẫu JSON đầy đủ.

Demo Android: mở bản debug, vào màn đăng nhập thử bằng một email đúng định dạng và mật khẩu bất kỳ, chọn **Tạo truyện**, nhập tên, chọn Rừng hoặc Vũ trụ và mục tiêu Giúp bạn bè rồi bấm **Tạo cảnh đầu tiên**. Chờ văn bản xuất hiện rồi bấm **Phát** khi MP3 sẵn sàng.

Trong giao diện Compose hiện tại, các lựa chọn khác mở màn truyện mẫu.
