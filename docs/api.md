# Hợp đồng API KidoQuest (KQ-004)

**Đã duyệt luồng tạo cảnh đầu, hiển thị văn bản và phát MP3.** Mục bên dưới ghi hợp đồng để Android và backend triển khai. Xác thực đã triển khai. Thư viện, chọn nhánh, hỏi đáp và các API còn lại tiếp tục theo bản nháp.

Backend hiện có `GET /health`, `GET /ready`, bốn endpoint xác thực và ba endpoint tạo/đọc cảnh đầu của KQ-011. Audio đã chạy trong pilot cục bộ; API sản phẩm sẽ nối audio ở KQ-014. File [story-session.json](fixtures/story-session.json) có dữ liệu minh họa dùng cho Compose Preview hoặc mock.

## Quy ước

- Prefix `/api/v1`, JSON UTF-8. ID là chuỗi và không suy ra từ tiêu đề hoặc vị trí hiển thị. Thời gian dùng ISO 8601 UTC.
- Trừ các đường dẫn đăng ký, đăng nhập và refresh, API bên dưới yêu cầu `Authorization: Bearer <accessToken>`. Backend tự xác định chủ sở hữu từ token. Phiên, cảnh, câu hỏi và operation của tài khoản khác trả 404.
- Lỗi có dạng `{"error":{"code":"INVALID_INPUT","message":"Dữ liệu không hợp lệ.","retryable":false},"requestId":"..."}`. App xử lý theo `code`, hiển thị `message` và dùng `requestId` để đối chiếu lỗi.
- Giới hạn dự kiến là đường đi 3 hoặc 5 cảnh, tối đa 15 cảnh được sinh cho một phiên và chỉ một tác vụ sinh cảnh chạy trong phiên. Cảnh đầu có `depth: 1`. Cảnh chưa kết thúc có hai lựa chọn, cảnh kết thúc có `choices: []`.

## Luồng tạo cảnh đầu đã duyệt

### Trạng thái triển khai KQ-011

Backend hiện hỗ trợ `POST /api/v1/sessions`, `GET /api/v1/operations/{id}` và `GET /api/v1/sessions/{id}` với bearer token. Tên nhân vật tối đa 40 ký tự. Bản này hỗ trợ mục tiêu `help`, độ sâu `3` hoặc `5`, mặc định `3`.

- KQ-011 xử lý bước `text`. Khi tác vụ `succeeded`, `result.sceneId` trỏ đến cảnh đã lưu. Ở mốc này `audio.status` vẫn là `pending` và `audio.url` là `null`. Bước TTS và phát MP3 của API sản phẩm được nối ở KQ-014.
- Khi gửi lại cùng key và cùng dữ liệu, server trả cùng ID phiên/tác vụ. HTTP 202 nếu còn chờ hoặc đang chạy, HTTP 200 nếu tác vụ đã kết thúc. Cùng key với dữ liệu khác trả 409.
- Chỉ đọc chi tiết phiên sau khi operation trả `sceneId`. Job đã lưu được xử lý ngay cả khi client ngắt kết nối. Khi tiến trình dừng đột ngột, lease hết hạn sẽ chuyển tác vụ đang chạy sang `interrupted`. Nút retry của API sản phẩm thuộc KQ-015.
- Khi chạy với MongoDB và 9Router đã cấu hình, dùng access token từ signup/signin để gọi các ví dụ ở dưới. API pilot Android tiếp tục dùng đường dẫn riêng.

### Tạo phiên

`POST /api/v1/sessions` nhận `characterName` (tên sau khi bỏ khoảng trắng đầu/cuối, không được rỗng) và `themeId`. App dùng ID ổn định: `forest` (Rừng), `fantasy` (Kỳ ảo) hoặc `galaxy` (Vũ trụ). Chủ đề Tiền sử để sau bản đầu. Nếu app không gửi `goalId` và `maxDepth`, backend mặc định lần lượt là `help` (giúp đỡ) và `3` cảnh tối đa trên một đường đi. Form đầu chỉ hiển thị tên và chủ đề.

```http
POST /api/v1/sessions
Authorization: Bearer <accessToken>
Idempotency-Key: <ID duy nhất cho lần bấm tạo>
Content-Type: application/json
```

```json
{"characterName":"Thỏ Bông","themeId":"forest"}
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
    "result": {"sceneId":"scene-demo"},
    "error": null
  }
}
```

Backend chỉ trả `result.sceneId` sau khi đã lưu văn bản. Khi mới nhận ID cảnh, app gọi `GET /api/v1/sessions/{sessionId}` để lấy cảnh và hai lựa chọn, theo dạng [JSON mẫu](fixtures/story-session.json). Khi tác vụ kết thúc, app đọc lại phiên để cập nhật trạng thái audio. Nếu tác vụ đã kết thúc trước lần kiểm tra đầu tiên, app chỉ cần đọc phiên một lần.

| Dữ liệu quan sát được | Cách hiển thị |
|---|---|
| Tác vụ `queued` hoặc `running`, chưa có `sceneId` | Hiện “Đang viết truyện…”, chặn gửi thêm yêu cầu tạo phiên trong khi chờ phản hồi. |
| Đã có cảnh, `audio.status: pending` | Hiện chữ và lựa chọn. Hiện “Đang tạo giọng đọc…” và tắt nút Phát. |
| `audio.status: ready` | Bật nút Phát và dùng URL MP3 trong `audio.url`. |
| Tác vụ lỗi trước khi có cảnh | Hiện thông báo lỗi; cho thử lại nếu `error.retryable` là `true`. |
| `audio.status: failed` | Giữ chữ và lựa chọn. Hiện “Thử lại giọng đọc” nếu lỗi cho phép thử lại. |

Một cảnh có một MP3. Backend lưu văn bản trước khi gửi TTS. Trong lúc server tạo giọng, app tiếp tục hiển thị bản văn đã lưu. Tác vụ chỉ báo `succeeded` khi MP3 đã sẵn sàng.

### Gửi lại khi mạng lỗi và thử lại tác vụ

- Nếu mạng ngắt hoặc app không nhận được phản hồi tạo phiên, app gửi lại cùng nội dung với **cùng** `Idempotency-Key`. Backend trả về phiên và tác vụ đã có. Dùng cùng key với nội dung khác trả HTTP 409 `IDEMPOTENCY_CONFLICT`.
- Sau lỗi có thể thử lại, app gọi `POST /api/v1/operations/{operationId}/retry` với `{"attempt":1}` (số lần chạy hiện tại) và một key mới cho lần bấm thử lại đó. Nếu lỗi xảy ra ở bước TTS hoặc lưu MP3, backend sử dụng văn bản đã lưu để làm tiếp. Nếu mạng ngắt khi gửi yêu cầu thử lại, gửi lại **cùng** key của lần bấm đó.
- Dữ liệu đầu vào không hợp lệ trả HTTP 400 `INVALID_INPUT`. App yêu cầu sửa form. Lỗi của tác vụ được đọc từ `operation.error`, có cùng các trường `code`, `message` và `retryable` như phần quy ước.
- Môi trường sản phẩm dùng token và kiểm tra chủ sở hữu. Khi thử KQ-006 trước xác thực, app có thể dùng fixture hoặc một endpoint pilot riêng. Các URL sản phẩm giữ nguyên hợp đồng xác thực.

## Xác thực đã triển khai (KQ-005)

Bốn endpoint trong bảng bên dưới chạy với `npm start` và MongoDB. Ví dụ đăng ký thử từ PowerShell:

```powershell
$base = 'http://127.0.0.1:3000/api/v1/auth'
$account = @{ email = 'demo@example.com'; password = 'demo-password-123' }
$login = Invoke-RestMethod "$base/signup" -Method Post -ContentType 'application/json' -Body ($account | ConvertTo-Json)
$tokens = Invoke-RestMethod "$base/refresh" -Method Post -ContentType 'application/json' -Body (@{ refreshToken = $login.refreshToken } | ConvertTo-Json)
Invoke-RestMethod "$base/logout" -Method Post -ContentType 'application/json' -Headers @{ Authorization = "Bearer $($tokens.accessToken)" } -Body (@{ refreshToken = $tokens.refreshToken } | ConvertTo-Json)
```

- Signup và signin trả `{user:{id,email}, accessToken, refreshToken, expiresIn}`. Email được trim và chuyển thành chữ thường. Signup yêu cầu ít nhất 8 ký tự mật khẩu, tối đa 256 byte UTF-8. Form Android có thể giữ trường tên hiển thị cho UI; API KQ-005 lưu email và thông tin xác thực.
- Access token có hiệu lực tối đa 900 giây, phiên tối đa 7 ngày tính từ lúc đăng nhập. Refresh cấp hai token mới và vô hiệu cặp cũ. App cần gom các yêu cầu refresh đồng thời, rồi lưu cặp mới cùng lúc. Nếu mất phản hồi refresh và token cũ đã bị đổi, đăng nhập lại.
- Logout dùng access token còn hiệu lực ở header và refresh token cùng phiên trong body. Thành công trả 204, vô hiệu cả hai token của phiên đó. Nếu access token đã hết hạn, refresh trước khi logout. App xóa token đã lưu sau khi logout.
- Lỗi phổ biến: 400 `INVALID_INPUT`, 409 `EMAIL_EXISTS`, 401 `INVALID_CREDENTIALS` khi sai thông tin đăng nhập, 401 `UNAUTHORIZED` khi token hết hạn hoặc sai, 429 `TOO_MANY_REQUESTS` và 503 `AUTH_UNAVAILABLE`. API signup/signin giới hạn 20 yêu cầu/phút theo IP trên mỗi tiến trình. Dùng HTTPS khi triển khai từ xa.

## Danh sách API và dữ liệu

Bảng ghi cả hợp đồng xác thực đã triển khai và các API truyện đang chuẩn bị.

| Method và đường dẫn (sau prefix) | Request | Thành công |
|---|---|---|
| POST `/auth/signup` | `email, password` | 201 `user, accessToken, refreshToken, expiresIn` (giây) |
| POST `/auth/signin` | `email, password` | 200 cùng dạng signup |
| POST `/auth/refresh` | `refreshToken` | 200 cặp token mới và `expiresIn` |
| POST `/auth/logout` | `refreshToken` | 204, thu hồi phiên đăng nhập |
| GET `/story-options` | — | 200 `themes, goals` (mảng `id,label`), `lengths` (mảng số) |
| POST `/sessions` | `characterName, themeId`; tùy chọn `goalId, maxDepth` | 202 cho tác vụ mới, kèm ID phiên và operation |
| GET `/sessions` | `cursor?, limit?, archived?` trong query | 200 `items, nextCursor`, các item là metadata phiên |
| GET `/sessions/:sessionId` | — | 200 `session, scenes` |
| POST `/sessions/:sessionId/scenes/:sceneId/choices/:choiceId` | — | 202 nếu cần sinh, 200 `{scene}` nếu đã có nhánh |
| POST `/sessions/:sessionId/scenes/:sceneId/audio` | — | 202 nếu cần tạo, 200 `{scene}` nếu audio đã có |
| POST `/sessions/:sessionId/scenes/:sceneId/questions` | `question` | 202 kèm ID phiên và operation |
| GET `/sessions/:sessionId/scenes/:sceneId/questions` | `cursor?, limit?` | 200 `items, nextCursor`, đọc câu trả lời đã lưu |
| PATCH `/sessions/:sessionId/progress` | `sceneId, positionMs, revision` | 200 `progress` với revision mới, 409 nếu revision cũ |
| PATCH `/sessions/:sessionId` | `archived` | 200 `{session}` |
| GET `/operations/:operationId` | — | 200 `{operation}` |
| POST `/operations/:operationId/retry` | `attempt` hiện tại | 202 kèm ID phiên và operation, 409 nếu attempt đã đổi hoặc operation không còn retry được |

`session` gồm `id, title, characterName, themeId, goalId, maxDepth, rootSceneId, progress, archived`. `progress` gồm `sceneId, positionMs, revision`. `scene` gồm `id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices, audio`. Mỗi lựa chọn có `id, label`. `audio` chứa `status` (`pending`, `ready`, `failed`), `url` và `voice`; `url` chỉ có khi `ready`.

## Tác vụ dài và request lặp

- Phản hồi 202 có `{sessionId, operationId, status, step}`. App đọc operation theo backoff, tạm dừng khi màn hình không hoạt động và đọc lại khi quay lại.
- `operation` gồm `id, sessionId, kind, status, step, attempt, result, error`. `status` là `queued`, `running`, `succeeded`, `failed` hoặc `interrupted`. `step` là `text`, `tts`, `upload` hoặc `answer`. Kết quả có `sceneId` hoặc `questionId` tùy loại tác vụ. Cảnh đã có text đọc được trong chi tiết phiên dù audio đang chờ hoặc lỗi.
- Các POST sinh cảnh, audio, câu trả lời hoặc retry dùng `Idempotency-Key`. Cùng chủ sở hữu, đường dẫn, key và payload trả lại tác vụ/kết quả đã có, kể cả tác vụ đã lỗi. Cùng key với payload khác trả 409 `IDEMPOTENCY_CONFLICT`. Backend áp giới hạn 15 cảnh trước khi gọi model và trả 409 `SCENE_LIMIT_REACHED` cho yêu cầu sinh mới sau khi đạt trần.
- Retry là hành động riêng, chỉ tiếp tục bước lỗi còn thiếu. Nếu text đã có và audio lỗi, retry TTS/upload từ text cũ. Dự thảo giới hạn 2 lần retry sau lần chạy đầu. Backend giữ `interrupted` khi chưa xác định được provider đã xử lý đến bước nào.
- Câu trả lời đã lưu gồm `id, sceneId, question, status, answer, evidence`. `status` là `answered` hoặc `insufficient_context`. Mỗi evidence có `sceneId, quote` lấy từ đoạn trên nhánh hiện tại. Khi thiếu dữ kiện, `evidence: []`. GET lịch sử chỉ đọc dữ liệu đã lưu.