# Hợp đồng API KidoQuest (bản nháp KQ-004)

**KQ-004 đang chờ hai bạn thống nhất.** Bản nháp đã có đường dẫn, quy tắc đọc tác vụ, retry và request lặp. Trước khi tích hợp, hai bạn cần chốt schema request/response, mã lỗi và cách theo dõi tác vụ.

Backend hiện có `GET /health` và `GET /ready`. Luồng AI/TTS đã thử bằng lệnh cục bộ. Các đường dẫn sản phẩm `/api/v1` bên dưới chưa được triển khai. File [story-session.json](fixtures/story-session.json) có dữ liệu minh họa dùng cho Compose Preview hoặc mock.

## Quy ước

- Prefix `/api/v1`, JSON UTF-8. ID là chuỗi và không suy ra từ tiêu đề hoặc vị trí hiển thị. Thời gian dùng ISO 8601 UTC.
- Trừ các đường dẫn đăng ký, đăng nhập và refresh, API bên dưới yêu cầu `Authorization: Bearer <accessToken>`. Backend tự xác định chủ sở hữu từ token. Phiên, cảnh, câu hỏi và operation của tài khoản khác trả 404.
- Lỗi có dạng `{"error":{"code":"INVALID_INPUT","message":"Dữ liệu không hợp lệ.","retryable":false},"requestId":"..."}`. App xử lý theo `code`, hiển thị `message` và dùng `requestId` để đối chiếu lỗi.
- Giới hạn dự kiến là đường đi 3 hoặc 5 cảnh, tối đa 15 cảnh được sinh cho một phiên và chỉ một tác vụ sinh cảnh chạy trong phiên. Cảnh đầu có `depth: 1`. Cảnh chưa kết thúc có hai lựa chọn, cảnh kết thúc có `choices: []`.

## Đường dẫn và dữ liệu

| Method và đường dẫn (sau prefix) | Request | Thành công |
|---|---|---|
| POST `/auth/signup` | `email, password` | 201 `user, accessToken, refreshToken, expiresIn` (giây) |
| POST `/auth/signin` | `email, password` | 200 cùng dạng signup |
| POST `/auth/refresh` | `refreshToken` | 200 cặp token mới và `expiresIn` |
| POST `/auth/logout` | `refreshToken` | 204, thu hồi phiên đăng nhập |
| GET `/story-options` | — | 200 `themes, goals` (mảng `id,label`), `lengths` (mảng số) |
| POST `/sessions` | `characterName, themeId, goalId, maxDepth` | 202 kèm ID phiên và operation |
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