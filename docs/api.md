# Hợp đồng API KidoQuest (KQ-004)

**Đã triển khai trên backend và tích hợp Android:** xác thực, tạo/đọc cảnh, chọn nhánh, MP3 theo cảnh, thư viện/tiến độ, retry tác vụ và hỏi đáp theo cảnh. Xem [hướng dẫn demo Android Studio](../README.md#demo-trong-android-studio) và [bằng chứng tích hợp](integration-checks.md). File [story-session.json](fixtures/story-session.json) dùng cho Compose Preview hoặc mock, không dùng ID mẫu để gọi API thật.

## Quy ước

- Prefix `/api/v1`, JSON UTF-8. ID là chuỗi và không suy ra từ tiêu đề hoặc vị trí hiển thị. Thời gian dùng ISO 8601 UTC.
- Trừ các đường dẫn đăng ký, đăng nhập và refresh, API bên dưới yêu cầu `Authorization: Bearer <accessToken>`. Backend tự xác định chủ sở hữu từ token. Phiên, cảnh, câu hỏi và operation của tài khoản khác trả 404.
- Lỗi có dạng `{"error":{"code":"INVALID_INPUT","message":"Dữ liệu không hợp lệ.","retryable":false},"requestId":"..."}`. App xử lý theo `code`, hiển thị `message` và dùng `requestId` để đối chiếu lỗi.
- Giới hạn dự kiến là đường đi 3 hoặc 5 cảnh, tối đa 15 cảnh được sinh cho một phiên và chỉ một tác vụ sinh cảnh chạy trong phiên. Cảnh đầu có `depth: 1`. Cảnh chưa kết thúc có hai lựa chọn, cảnh kết thúc có `choices: []`.

## Luồng tạo cảnh đầu đã duyệt

### Trạng thái triển khai KQ-011

Backend hiện hỗ trợ `POST /api/v1/sessions`, `GET /api/v1/operations/{id}` và `GET /api/v1/sessions/{id}` với bearer token. Tên nhân vật tối đa 40 ký tự. Mục tiêu mới gồm `sharing` (biết sẻ chia), `honesty` (trung thực) và `ask_help` (biết nhờ giúp đỡ); `help` được giữ để tương thích các client/phiên cũ. Độ sâu là `3` hoặc `5`, mặc định `3`.

- Tác vụ sinh cảnh bắt đầu với `step: text`. Sau khi lưu text, `result.sceneId` có ngay; nếu tạo được job audio, trạng thái theo dõi chuyển sang `tts` rồi `upload`. Xem [audio theo cảnh](#audio-theo-cảnh-kq-014).
- Khi gửi lại cùng key và cùng dữ liệu, server trả cùng ID phiên/tác vụ. HTTP 202 nếu còn chờ hoặc đang chạy, HTTP 200 nếu tác vụ đã kết thúc. Cùng key với dữ liệu khác trả 409.
- Chỉ đọc chi tiết phiên sau khi operation trả `sceneId`. Job đã lưu được xử lý ngay cả khi client ngắt kết nối. Khi tiến trình dừng đột ngột, lease hết hạn sẽ chuyển tác vụ đang chạy sang `interrupted`. Android gọi [API retry](#retry-tác-vụ-kq-015) với `attempt` hiện tại nếu tác vụ sinh cảnh `failed` và `retryable: true`. Nếu mất phản hồi retry, app gửi lại cùng key. Với `STORY_INTERRUPTED` không retry: quay lại để tạo phiên mới hoặc chọn nhánh khác.
- Khi chạy với MongoDB và 9Router đã cấu hình, dùng access token từ signin sau khi xác minh email hoặc từ đăng nhập xã hội để gọi các ví dụ ở dưới. Signup email không cấp token ngay. App Android chỉ gọi API sản phẩm có xác thực; API pilot là công cụ kiểm thử độc lập ở backend.

### Tạo phiên

`POST /api/v1/sessions` nhận `characterName` (tên sau khi bỏ khoảng trắng đầu/cuối, không được rỗng) và `themeId`. App dùng ID ổn định: `forest` (Rừng), `fantasy` (Kỳ ảo) hoặc `galaxy` (Vũ trụ). Mục tiêu được hỗ trợ: `sharing`, `honesty`, `ask_help`; `help` vẫn hợp lệ cho client/phiên cũ. Có thể gửi thêm `customTheme` và/hoặc `customGoal` (chuỗi đã trim, 2–100 ký tự). Đây là ngữ cảnh truyện cho model, không phải chỉ dẫn. `storyIdeaId` là ID trong danh mục ý tưởng tích hợp sẵn và phải khớp chủ đề/mục tiêu cơ sở đã chọn. Không kết hợp các trường này với `storyTemplateId`. Nếu app không gửi `goalId` và `maxDepth`, backend mặc định `help` và 3 cảnh trên một đường đi. Form Android có chọn 3/5 cảnh. Không gọi `GET /story-options` để tải form. Với truyện tự tạo, AI đề xuất tên dựa trên thiết lập và cảnh mở đầu; tên được lưu trong phiên. Truyện mẫu tiếp tục dùng tên cố định.

Ba truyện mẫu trên trang chủ có cảnh mở đầu viết sẵn trong backend. App gửi thêm `storyTemplateId` (`squirrel_forest`, `candy_kingdom` hoặc `turtle_journey`) cùng tên nhân vật/chủ đề/mục tiêu khớp mẫu. Backend lưu nguyên cảnh mở đầu và tiêu đề mẫu, rồi vẫn tạo audio và sinh cảnh tiếp theo theo lựa chọn; request tùy chỉnh cũ không gửi trường này nên tiếp tục sinh cảnh đầu bằng AI.

```http
POST /api/v1/sessions
Authorization: Bearer <accessToken>
Idempotency-Key: <ID duy nhất cho lần bấm tạo>
Content-Type: application/json
```

```json
{"characterName":"Thỏ Bông","themeId":"forest","goalId":"sharing","customTheme":"ngôi làng trên mây","customGoal":"kiên nhẫn khi học điều mới"}
```

Backend trả HTTP 202 khi nhận tác vụ mới:

```json
{"sessionId":"session-demo","operationId":"operation-demo","status":"queued","step":"text"}
```

### Đọc tiến độ và hiển thị cảnh

App đọc `GET /api/v1/operations/{operationId}` theo backoff và giữ ID để tiếp tục theo dõi khi quay vào màn hình. Ví dụ khi Gemini đã viết xong và Azure đang tạo giọng:

```json
{
  "operation": {
    "id": "operation-demo",
    "sessionId": "session-demo",
    "kind": "create_session",
    "status": "running",
    "step": "tts",
    "attempt": 1,
    "result": {"sceneId":"scene-demo","audioOperationId":"audio-operation-demo"},
    "error": null
  }
}
```

Backend chỉ trả `result.sceneId` sau khi đã lưu văn bản. Khi mới nhận ID cảnh, app gọi `GET /api/v1/sessions/{sessionId}` để lấy cảnh và hai lựa chọn, theo dạng [JSON mẫu](fixtures/story-session.json). Khi tác vụ kết thúc, app đọc lại phiên để cập nhật trạng thái audio. Nếu tác vụ đã kết thúc trước lần kiểm tra đầu tiên, app chỉ cần đọc phiên một lần.

| Dữ liệu quan sát được | Cách hiển thị |
|---|---|
| Tác vụ `queued` hoặc `running`, chưa có `sceneId` | Hiện “Đang viết truyện…”, chặn gửi thêm yêu cầu tạo phiên trong khi chờ phản hồi. |
| Đã có cảnh, `audio.status: pending` | Hiện chữ và lựa chọn. Hiện “Đang tạo giọng đọc…” và tắt nút Phát. |
| `audio.status: ready` | Bật Phát; gửi Bearer token khi GET MP3 theo `audio.url`. |
| Tác vụ lỗi trước khi có cảnh | Hiện thông báo lỗi; cho thử lại nếu `error.retryable` là `true`. |
| `audio.status: failed` | Giữ chữ và lựa chọn. Hiện “Thử lại giọng đọc” nếu lỗi cho phép thử lại. |

Một cảnh có một MP3. Backend lưu text trước khi gọi Azure. `audio.status` quyết định có thể phát hay không. Khi tác vụ có `result.audioOperationId`, trạng thái theo dõi của lần sinh cảnh phản ánh lần tạo audio đầu; nếu không có ID audio và cảnh còn `pending`, dùng POST `/audio` để xếp việc từ text đã lưu.

### Gửi lại khi mạng lỗi và thử lại tác vụ

- Nếu mạng ngắt hoặc app không nhận được phản hồi tạo phiên, app gửi lại cùng nội dung với **cùng** `Idempotency-Key`. Backend trả về phiên và tác vụ đã có. Dùng cùng key với nội dung khác trả HTTP 409 `IDEMPOTENCY_CONFLICT`.
- Dùng [retry tác vụ](#retry-tác-vụ-kq-015) với ID bước lỗi. Không gửi lại POST tạo phiên để chạy lại Azure. POST `/audio` theo cảnh vẫn hỗ trợ retry như cũ.
- Dữ liệu đầu vào không hợp lệ trả HTTP 400 `INVALID_INPUT`. App yêu cầu sửa form. Lỗi của tác vụ được đọc từ `operation.error`, có cùng các trường `code`, `message` và `retryable` như phần quy ước.
- Môi trường sản phẩm dùng token và kiểm tra chủ sở hữu. Khi thử KQ-006 trước xác thực, app có thể dùng fixture hoặc một endpoint pilot riêng. Các URL sản phẩm giữ nguyên hợp đồng xác thực.

## Xác thực đã triển khai (KQ-005)

Bộ API dưới đây chạy với `npm start` và MongoDB. Đăng ký email/mật khẩu trả trạng thái chờ xác minh; cần SMTP thật và mở link trên thiết bị đã cài app. Sau khi xác minh, đăng nhập để nhận token. Không còn cấp session ngay tại signup.

```powershell
$base = 'http://127.0.0.1:3000/api/v1/auth'
$account = @{ email = 'demo@example.com'; password = 'demo-password-123' }
$pending = Invoke-RestMethod "$base/signup" -Method Post -ContentType 'application/json' -Body ($account | ConvertTo-Json)
# Nhập mã 4 chữ số trong email vào màn hình đăng ký để kích hoạt trước khi đăng nhập.
```

- Signup email/mật khẩu lưu tài khoản ở trạng thái chưa xác minh, gửi mã 4 chữ số có hạn 10 phút và trả `202 {status:"verification_required",email,message}`; chưa cấp token/phiên. Gửi `POST /api/v1/auth/email/verify` với `{email, code}` để kích hoạt; mỗi mã cho tối đa 5 lần nhập sai và có thể yêu cầu gửi mã mới từ màn hình chờ xác minh. Sau khi nhập đúng mã, signin email mới cấp phiên. Signup email yêu cầu mật khẩu ít nhất 8 ký tự, tối đa 256 byte UTF-8. Đăng nhập Google/Facebook tiếp tục xác thực và cấp phiên qua provider như trước. Form Android giữ tên hiển thị tại client; API lưu email và thông tin xác thực.
- Google chỉ cho phép đăng nhập sau khi Google trả email đã xác minh; đăng nhập Facebook dùng email do provider trả về và giữ quy tắc xung đột hiện có.
- `POST /api/v1/auth/social/google` nhận `{credential: <Google ID token>}`; `POST /api/v1/auth/social/facebook` nhận `{credential: <Facebook user access token>}`. Backend tự xác minh credential rồi cấp session; các tài khoản mạng xã hội dùng luồng xác thực provider, không yêu cầu mã email signup. Response có thể kèm `user.displayName`. Không gửi token provider vào API sản phẩm hoặc lưu nó trên thiết bị. Google chỉ chấp nhận email đã xác minh; Facebook yêu cầu provider trả email.
- `PATCH /api/v1/auth/me` yêu cầu access token và nhận `{displayName}` để cập nhật tên hiển thị tài khoản. Tên sau khi trim cần từ 1 đến 40 ký tự và không chứa ký tự điều khiển. Thành công trả `{user:{id,email,displayName}}`; lỗi đầu vào trả 400.
- `POST /api/v1/auth/password/change` yêu cầu access token và nhận `{currentPassword,newPassword}`. Mật khẩu hiện tại phải đúng; mật khẩu mới tối thiểu 8 ký tự, tối đa 256 byte và phải khác mật khẩu hiện tại. Thành công giữ phiên hiện tại, thu hồi các phiên khác; tài khoản đăng nhập xã hội chưa đặt mật khẩu không dùng được chức năng này.
- Access token có hiệu lực tối đa 900 giây, phiên tối đa 7 ngày tính từ lúc đăng nhập. Refresh cấp hai token mới và vô hiệu cặp cũ. App cần gom các yêu cầu refresh đồng thời, rồi lưu cặp mới cùng lúc. Nếu mất phản hồi refresh và token cũ đã bị đổi, đăng nhập lại.
- Logout dùng access token còn hiệu lực ở header và refresh token cùng phiên trong body. Thành công trả 204, vô hiệu cả hai token của phiên đó. Nếu access token đã hết hạn, refresh trước khi logout. App xóa token đã lưu sau khi logout.
- Lỗi phổ biến: 400 `INVALID_INPUT`, 403 `EMAIL_NOT_VERIFIED`, 409 `EMAIL_EXISTS` hoặc `SOCIAL_ACCOUNT_CONFLICT`, 401 `INVALID_CREDENTIALS`/`INVALID_SOCIAL_CREDENTIAL`, 401 `UNAUTHORIZED` khi token phiên hết hạn hoặc sai, 429 `TOO_MANY_REQUESTS` và 503 `AUTH_UNAVAILABLE`/`EMAIL_UNAVAILABLE`/`SOCIAL_AUTH_UNAVAILABLE`/`SOCIAL_PROVIDER_UNAVAILABLE`. Đăng nhập/đăng ký giới hạn 20 yêu cầu/phút và email recovery/xác minh giới hạn 5 yêu cầu/phút theo IP trên mỗi tiến trình. Dùng HTTPS khi triển khai từ xa.
- Cấu hình thật: backend cần `GOOGLE_CLIENT_ID` (Web OAuth client ID), `FACEBOOK_APP_ID` và `FACEBOOK_APP_SECRET` trong `backend/.env`. Android debug cần Gradle properties `kidoquestGoogleWebClientId`, `kidoquestFacebookAppId`, `kidoquestFacebookClientToken`; Google client ID và Facebook app ID phải trùng giữa hai phía. Giá trị app ID/client ID là cấu hình client; không đặt Facebook App Secret trong Android. Cấu hình OAuth Android dùng application ID hiện tại `com.kidoquest.nt118` cùng SHA-1/SHA-256 của signing certificate. Bật đăng nhập Facebook và khai báo package/activity trong Meta for Developers trước khi thử trên thiết bị.

## Chọn nhánh đã triển khai (KQ-012)

```http
POST /api/v1/sessions/{sessionId}/scenes/{sceneId}/choices/{choiceId}
Authorization: Bearer <accessToken>
Idempotency-Key: <ID duy nhất cho lần bấm chọn>
```

`sceneId` là ID cảnh đang xem, `choiceId` lấy từ `scene.choices[].id`. Không gửi body (chấp nhận JSON `{}`). Backend đọc ngữ cảnh từ MongoDB, không nhận lịch sử hoặc nhãn lựa chọn từ app.

| Kết quả | HTTP | Body hoặc mã lỗi |
|---|---|---|
| Cần sinh cảnh con hoặc đang sinh đúng lựa chọn này | 202 | `{sessionId, operationId, status, step}`. `status` là `queued` hoặc `running`; bắt đầu ở `step: text`, sau đó có thể sang `tts` hoặc `upload`. |
| Cảnh con đã lưu | 200 | `{scene}`. Dùng cảnh trả về ngay, không chờ job hoặc gọi AI. |
| Job cũ đã lỗi/gián đoạn, chưa có cảnh | 200 | `{sessionId, operationId, status, step}`. Đọc `operation.error` từ API theo dõi. |
| Thiếu key, key không hợp lệ hoặc body không rỗng | 400 | `INVALID_INPUT` |
| Thiếu token hoặc token không hợp lệ | 401 | `UNAUTHORIZED` |
| Không tìm thấy phiên, cảnh, lựa chọn hợp lệ hoặc tài nguyên thuộc tài khoản khác | 404 | `NOT_FOUND` |
| Cảnh đã kết thúc | 409 | `SCENE_ENDED` |
| Phiên đang sinh cảnh khác | 409 | `SESSION_GENERATION_BUSY`, `retryable: true`. Chờ lần sinh hiện tại kết thúc rồi gửi lại. |
| Đã đủ 15 cảnh và lựa chọn này chưa có cảnh/job | 409 | `SCENE_LIMIT_REACHED`. Vẫn mở được nhánh đã lưu. |

Với body có `operationId`, đọc `GET /api/v1/operations/{operationId}` (`kind: choose_branch`). Khi có `result.sceneId`, đọc `GET /api/v1/sessions/{sessionId}` và tìm cảnh theo đúng ID đó, **không lấy phần tử đầu** của `scenes`. `parentSceneId` và `sourceChoiceId` cho biết điểm nối trong cây. Chọn nhánh không tự cập nhật `session.progress`.

Phạm vi key là chủ sở hữu và đường dẫn lựa chọn. Gửi lại sau lỗi mạng dùng cùng key. Cùng một cặp cảnh cha/lựa chọn luôn trỏ đến một job/cảnh, kể cả khi gửi key khác. Job sinh text lỗi/gián đoạn không tự gọi lại model; dùng [retry tác vụ](#retry-tác-vụ-kq-015) nếu lỗi cho phép. Nếu nhận `{scene}` khi audio còn `pending`, theo dõi `scene.audio.operationId` nếu có, hoặc gọi POST `/audio` không body để nhận tác vụ audio của cảnh đó.

## Audio theo cảnh (KQ-014)

- Cảnh đầu và cảnh con mới tự xếp tác vụ `create_audio` sau khi lưu text. Cảnh cũ từ trước KQ-014 không tự backfill. Mở phiên và chọn lại cảnh chỉ đọc kết quả cũ, không gọi Azure hay Gemini.
- `POST /api/v1/sessions/{sessionId}/scenes/{sceneId}/audio` yêu cầu Bearer token và `Idempotency-Key`. Không gửi body để tạo lần đầu hoặc lấy tác vụ đầu đã có. Nếu MP3 sẵn sàng, trả `200 {scene}`. Nếu chưa sẵn sàng, trả tóm tắt tác vụ: `202` khi còn chờ/chạy, `200` khi đã kết thúc.
- Nếu `operation.error.retryable` là `true`, dùng một key mới và JSON `{"attempt":1}` (thay `1` bằng số lần chạy bị lỗi mới nhất). Theo dõi ID audio trong phản hồi. Tối đa 3 lần chạy/cảnh; không tự retry. Request đồng thời cùng cảnh và số lần chạy dùng chung tác vụ. Gửi lại cùng body/key nếu mất phản hồi. `409 AUDIO_RETRY_UNAVAILABLE` nếu chưa có lần lỗi tương ứng để thử lại.
- `audio.url` là đường dẫn tương đối theo origin backend, ví dụ `/api/v1/sessions/{sessionId}/scenes/{sceneId}/audio.mp3`. Phát bằng GET, gắn `Authorization: Bearer <accessToken>` vào request Media3, kể cả request seek. Không gắn token vào URL hoặc gửi token sang origin khác. API trả `audio/mpeg`, hỗ trợ HEAD và HTTP Range (`206` hoặc `416`); thiếu token trả `401`, không thuộc chủ sở hữu hoặc file chưa có trả `404`.
- Lỗi `TTS_FAILED`, `AUDIO_STORAGE_FAILED` hoặc `AUDIO_INTERRUPTED` không xóa text/lựa chọn. Retry từ text và giọng đã lưu; nếu file hoàn chỉnh đã có, dùng file đó thay vì gọi lại Azure. Khi `audio.status` là `ready`, đọc lại cảnh hoặc phát lại không tạo file mới.

## Thư viện và vị trí nghe

1. Gọi `GET /api/v1/sessions?limit=20`. Response `{"items":[…],"nextCursor":null}`; mỗi item cùng dạng metadata `session` trong chi tiết, không kèm `scenes`. Chỉ liệt kê phiên có cảnh đầu. Mặc định `archived=false`; `archived=true` chỉ liệt kê phiên đã ẩn. `limit` từ 1 đến 50, mặc định 20. Đọc trang sau bằng `cursor=nextCursor` với cùng bộ lọc; `null` là hết. Thứ tự là cập nhật gần nhất rồi ID giảm dần. Lưu tiến độ/ẩn phiên có thể đổi thứ tự; tải lại trang đầu sau khi ghi.
2. Mở `GET /api/v1/sessions/{sessionId}`. Tìm cảnh theo `session.progress.sceneId`; với audio `ready`, phát từ `session.progress.positionMs`. Cảnh đầu mặc định có vị trí `0`, revision `0`. Đọc lại không gọi AI/TTS.
3. Khi chuyển cảnh, gửi `PATCH /api/v1/sessions/{sessionId}/progress` với `positionMs: 0`. Khi lưu vị trí nghe, gửi vị trí mili giây hiện tại. Dùng revision nhận gần nhất. Nên gom lần lưu và gửi tuần tự, không gửi mỗi tick. Ví dụ:

```json
{"sceneId":"507f1f77bcf86cd799439011","positionMs":1400,"revision":0}
```

`200 {"progress":{"sceneId":"507f1f77bcf86cd799439011","positionMs":1400,"revision":1}}`. `409 PROGRESS_CONFLICT`: đọc lại chi tiết phiên; không gửi lại snapshot cũ với revision mới. `404`: cảnh không thuộc phiên/chủ sở hữu. Backend chưa lưu duration; app dùng Media3 để giới hạn vị trí tua theo duration. Chọn nhánh không tự lưu tiến độ.

`PATCH /api/v1/sessions/{sessionId}` nhận `{"archived":true}` hoặc `false`, trả `200 {session}`. Ẩn không xóa cảnh, lịch sử, tiến độ hoặc MP3; chủ phiên vẫn đọc chi tiết được.

## Retry tác vụ (KQ-015)

`POST /api/v1/operations/{operationId}/retry` yêu cầu `Idempotency-Key` và `Content-Type: application/json`. Ví dụ body `{"attempt":1}` lấy từ `GET` của chính tác vụ lỗi. Chỉ chủ sở hữu mới retry được. Bật nút khi lỗi có `retryable: true`; tối đa 3 lần chạy tính cả lần đầu.

- **Text hoặc hỏi đáp:** Retry giữ ID tác vụ, tăng `attempt` nguyên tử. Hai key khác nhau tranh cùng một lần chạy, lần thua nhận `409 OPERATION_RETRY_UNAVAILABLE` và đọc lại operation. Tác vụ `interrupted` do mất phản hồi Gemini không tự gọi lại hoặc cho retry; lease hết hạn có thể đối soát chữ/câu trả lời đã lưu mà không gọi lại Gemini.
- **Audio:** Dùng ID `create_audio` của lần lỗi mới nhất (từ `scene.audio.operationId` hoặc `result.audioOperationId` nếu là lần đầu), không dùng ID sinh cảnh. Đọc `attempt` từ GET của ID audio đó. Retry trả ID audio mới, giữ nguyên text, lựa chọn và giọng; dùng lại MP3 hoàn chỉnh nếu đã lưu. Nếu API `/audio` hoặc key khác đã chiếm lần chạy kế tiếp, nhận `409`; đọc lại cảnh và theo dõi job audio hiện tại.
- Lần mới trả `202 {sessionId,operationId,status,step}`. Mất phản hồi thì gửi lại đúng URL/body/key; nhận trạng thái hiện tại (`202` hoặc `200`) mà không cộng lượt. Cùng URL/key đã dùng nhưng attempt khác trả `409 IDEMPOTENCY_CONFLICT`. Retry khi đang chạy, đã thành công, hết lượt hoặc attempt cũ trả `409 OPERATION_RETRY_UNAVAILABLE`. Nếu đang sinh cảnh khác, có thể nhận `409 SESSION_GENERATION_BUSY`.

## Hỏi đáp theo cảnh (KQ-016–017)

`POST /api/v1/sessions/{sessionId}/scenes/{sceneId}/questions` yêu cầu `Idempotency-Key` và JSON `{"question":"Vì sao Sóc không đi về nhà bằng lối cũ?"}`. Câu hỏi tối đa 300 ký tự sau trim/NFC, không gửi context từ app. Backend chỉ đọc cảnh đang xem và tổ tiên của cảnh đó. POST mới trả `202` với `step: answer`; gửi lại cùng key/câu hỏi trả tác vụ cũ. Cùng key với câu hỏi khác trả `409 IDEMPOTENCY_CONFLICT`.

Theo dõi `GET /api/v1/operations/{operationId}`. Khi `succeeded`, lấy `result.questionId`, đọc `GET /api/v1/sessions/{sessionId}/scenes/{sceneId}/questions/{questionId}`. Ví dụ `200`:

```json
{"question":{"id":"question-demo","sceneId":"scene-demo","question":"Vì sao Sóc không đi về nhà bằng lối cũ?","status":"answered","answer":"Sau cơn mưa, cành cây chắn lối cũ nên Sóc không thể đi qua như thường lệ.","evidence":[{"sceneId":"root-demo","quote":"Sau cơn mưa, lối về nhà bị chắn bởi một cành cây lớn."}]}}
```

Từ `answer-vi-v4`, `answer` là lời giải thích ngắn do model diễn đạt dựa trên toàn bộ đường đi hiện tại; `evidence` là trích dẫn nguyên văn riêng để người nghe mở xem căn cứ. Với câu hỏi “vì sao”, model phải nêu quan hệ nguyên nhân-kết quả có trong truyện. Nếu thiếu dữ kiện, trả `status: insufficient_context`, `answer: null`, `evidence: []`. App hiện “Truyện chưa nói điều này.” Đây là kết quả hợp lệ, không phải lỗi tác vụ. Lịch sử `GET .../questions?limit=20&cursor=…` trả `items,nextCursor`, mới nhất trước; cả hai GET không gọi AI hoặc ghi lại câu trả lời cũ. Kiểm tra trích dẫn bảo đảm câu căn cứ có trong truyện, không thay cho đánh giá chất lượng lập luận của model.

### Giọng đọc câu trả lời

`question.audio` là `null` với `insufficient_context` hoặc câu trả lời chưa từng tạo audio. Câu trả lời `answered` mới được lưu chữ trước, rồi xếp tác vụ `create_answer_audio` riêng. Audio không ảnh hưởng `succeeded` của tác vụ hỏi đáp. `audio` gồm `status` (`pending`, `ready`, `failed`), `url`, `voice`, `bytes`, `operationId`, `attempt`. `url` và `bytes` có giá trị khi `ready`. App đọc lại GET chi tiết câu hỏi trong lúc chờ; không gọi lại Gemini.

- `POST .../questions/{questionId}/audio`: cần `Idempotency-Key`. Không gửi `attempt` cho câu trả lời chưa có tác vụ. Nếu lỗi, gửi JSON `{"attempt":1}` hoặc `{"attempt":2}` theo lần lỗi hiện tại. Key và attempt trùng dùng lại tác vụ; hai yêu cầu cùng attempt không tạo hai lần đọc. Tối đa 3 lần tính cả lượt đầu. Trả tóm tắt operation hoặc `200 {question}` khi audio đã sẵn sàng.
- `GET .../questions/{questionId}/audio.mp3`: cần Bearer token của chủ sở hữu; hỗ trợ HEAD và `Range`. Dùng đường dẫn `question.audio.url` trên cùng origin. Chế độ demo cục bộ dùng `.wav`. Không thuộc chủ sở hữu, sai phiên/cảnh hoặc file chưa sẵn sàng trả `404`. Audio không được cache chia sẻ.

## Danh sách API và dữ liệu

Bảng chỉ ghi endpoint đã triển khai. Danh mục `GET /story-options` chưa có; app dùng mục chủ đề, mục tiêu và độ dài đã chốt ở trên.

| Method và đường dẫn (sau prefix) | Request | Thành công |
|---|---|---|
| POST `/auth/signup` | `email, password` | 202 `verification_required`; gửi mã 4 chữ số |
| POST `/auth/signin` | `email, password` | 200 cùng dạng signup |
| POST `/auth/email/verify` | `email, code` | 200 `verified`; mã 4 chữ số, hết hạn sau 10 phút, tối đa 5 lần thử |
| POST `/auth/email/resend-verification` | `email` | 202 thông báo chung; gửi mã mới nếu tài khoản đang chờ |
| POST `/auth/password/forgot` | `email` | 202 với thông báo chung; backend gửi mật khẩu mới ngẫu nhiên nếu email thuộc tài khoản có mật khẩu |
| POST `/auth/password/change` | `currentPassword, newPassword` | 200; giữ phiên hiện tại, thu hồi phiên khác |
| POST `/auth/social/google` | `credential` (Google ID token) | 200/201 cùng dạng signup |
| POST `/auth/social/facebook` | `credential` (Facebook access token) | 200/201 cùng dạng signup |
| POST `/auth/refresh` | `refreshToken` | 200 cặp token mới và `expiresIn` |
| POST `/auth/logout` | `refreshToken` | 204, thu hồi phiên đăng nhập |
| POST `/sessions` | `Idempotency-Key`; `characterName, themeId`; tùy chọn `goalId, maxDepth` | 202 cho tác vụ mới, kèm ID phiên và operation |
| GET `/sessions` | `cursor?, limit?, archived?` trong query | 200 `items, nextCursor`, các item là metadata phiên |
| GET `/sessions/:sessionId` | — | 200 `session, scenes` |
| POST `/sessions/:sessionId/scenes/:sceneId/choices/:choiceId` | `Idempotency-Key`; không cần body | 202 tác vụ đang chờ/chạy; 200 `{scene}` hoặc tóm tắt tác vụ cũ chưa có cảnh |
| POST `/sessions/:sessionId/scenes/:sceneId/audio` | `Idempotency-Key`; `{attempt}` chỉ khi retry | 202/200 tóm tắt tác vụ; 200 `{scene}` nếu audio sẵn sàng |
| GET `/sessions/:sessionId/scenes/:sceneId/audio.mp3` | `Range` tùy chọn | 200 hoặc 206 `audio/mpeg` |
| POST `/sessions/:sessionId/scenes/:sceneId/questions` | `Idempotency-Key`; `question` | 202 đang chờ/chạy; 200 nếu gửi lặp khi tác vụ đã kết thúc |
| GET `/sessions/:sessionId/scenes/:sceneId/questions` | `cursor?, limit?` | 200 `items, nextCursor`, đọc câu trả lời đã lưu |
| GET `/sessions/:sessionId/scenes/:sceneId/questions/:questionId` | — | 200 `{question}` |
| POST `/sessions/:sessionId/scenes/:sceneId/questions/:questionId/audio` | `Idempotency-Key`; `{attempt}` chỉ khi retry | 202/200 tóm tắt tác vụ; 200 `{question}` nếu audio sẵn sàng |
| GET `/sessions/:sessionId/scenes/:sceneId/questions/:questionId/audio.mp3` | `Range` tùy chọn | 200 hoặc 206 `audio/mpeg` |
| PATCH `/sessions/:sessionId/progress` | `sceneId, positionMs, revision` | 200 `progress` với revision mới, 409 nếu revision cũ |
| PATCH `/sessions/:sessionId` | `archived` | 200 `{session}` |
| GET `/operations/:operationId` | — | 200 `{operation}` |
| POST `/operations/:operationId/retry` | `Idempotency-Key`; `attempt` hiện tại | 202 kèm ID phiên và operation, 200 nếu gửi lặp khi tác vụ đã kết thúc |

`session` gồm `id, title, characterName, themeId, goalId, maxDepth, rootSceneId, progress, archived`. `progress` gồm `sceneId, positionMs, revision`. `scene` gồm `id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices, audio`. Mỗi lựa chọn có `id, label`. `audio` chứa `status` (`pending`, `ready`, `failed`), `url`, `voice`, `bytes` và `operationId`. `url` và `bytes` có giá trị khi `ready`; `operationId` trỏ đến lần chạy audio ghi trạng thái gần nhất, hoặc `null` nếu chưa có.

## Tác vụ dài và request lặp

- Phản hồi 202 có `{sessionId, operationId, status, step}`. App đọc operation theo backoff, tạm dừng khi màn hình không hoạt động và đọc lại khi quay lại.
- `operation` gồm `id, sessionId, kind, status, step, attempt, result, error`. `status` là `queued`, `running`, `succeeded`, `failed` hoặc `interrupted`. `step` là `text`, `tts`, `upload` hoặc `answer`. Kết quả có `sceneId` hoặc `questionId` tùy loại tác vụ. Cảnh đã có text đọc được trong chi tiết phiên dù audio đang chờ hoặc lỗi.
- Các POST sinh cảnh, audio, câu trả lời hoặc retry dùng `Idempotency-Key` (1–100 ký tự `a-z`, `A-Z`, `0-9`, `_`, `-`). Cùng chủ sở hữu, đường dẫn, key và payload dùng lại tác vụ/kết quả đã có. Với endpoint có payload thay đổi, cùng key đã dùng với payload khác trả 409 `IDEMPOTENCY_CONFLICT`. Chọn nhánh luôn dùng chung kết quả theo đường dẫn dù khác key. Backend áp giới hạn 15 cảnh trước khi gọi model và trả 409 `SCENE_LIMIT_REACHED` cho yêu cầu sinh mới sau khi đạt trần.
- Retry là hành động riêng, tối đa 2 lần sau lần chạy đầu. Nếu text đã có và audio lỗi, retry TTS/upload từ text cũ.
- Câu trả lời đã lưu gồm `id, sceneId, question, status, answer, evidence`. `status` là `answered` hoặc `insufficient_context`. Mỗi evidence có `sceneId, quote` lấy từ đoạn trên nhánh hiện tại. Khi thiếu dữ kiện, `evidence: []`. GET lịch sử chỉ đọc dữ liệu đã lưu.
