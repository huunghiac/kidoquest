# Mô hình dữ liệu truyện (KQ-010)

Mongoose quản lý năm collection qua `createStoryModels(connection)` trong `backend/src/story-models.js`. ID tham chiếu bên trong DB dùng ObjectId. API sẽ chuyển sang chuỗi. Model dành cho backend sản phẩm, chạy độc lập với pilot KQ-006.

| Model | Dữ liệu và cách truy vấn |
|---|---|
| StorySession | Tên, chủ đề, mục tiêu, độ sâu, cảnh đầu và tiến độ nghe. Thư viện lọc theo owner và archived, sắp theo updatedAt và ID. |
| StoryScene | Nội dung, cảnh cha, lựa chọn nguồn, hai nút chọn và metadata MP3. Đọc theo owner và phiên. Unique index trên sessionId, parentSceneId, sourceChoiceId giữ một cảnh gốc và một cảnh con cho mỗi lựa chọn. |
| GenerationOperation | Phạm vi, request fingerprint, trạng thái, số lần thử, lease và kết quả. Job tạo cảnh đầu giữ thiết lập đã chuẩn hóa trong `openingInput`. Job `choose_branch` giữ `parentSceneId` và `sourceChoiceId`, không lưu lại lịch sử. |
| SceneQuestion | Câu hỏi, câu trả lời và trích dẫn theo cảnh. Lịch sử lọc bằng owner, phiên và cảnh. |
| AiUsage | Một dòng cho mỗi lần backend gọi AI/TTS: owner, phiên, operation, attempt, cảnh nếu đã có, loại tác vụ, provider, model/giọng, version prompt, kết quả, token/ký tự và độ trễ. Không lưu prompt, truyện, câu hỏi, câu trả lời hay khóa. Index theo thời gian và theo phiên + thời gian. |

API chọn nhánh lấy ownerId từ xác thực, kiểm tra cảnh cha cùng phiên, lựa chọn, độ sâu và số cảnh. Worker truy ngược tới root, chỉ gửi đường đi đã chọn. Index unique owner/scope/key giữ idempotency theo request. Hai partial unique index trên operation bảo vệ thêm: một job `choose_branch` cho mỗi cặp cảnh cha/lựa chọn, và tối đa một job sinh cảnh `queued`/`running` trong một phiên. Worker claim job bằng cập nhật nguyên tử trước khi gọi AI; unique index trên cảnh là lớp chặn lưu trùng, không thay thế việc claim. Tiến độ cập nhật bằng điều kiện owner/phiên/revision và tăng revision trong cùng thao tác; xác thực cảnh cùng phiên trước khi ghi. Thư viện lọc phiên đã có root, phân trang theo `updatedAt` và `_id`.

KQ-014: `StoryScene.audio` lưu trạng thái, URL, giọng, hash SHA-256 của text, kích thước file và ID/số lần chạy audio gần nhất. MP3 nằm ngoài MongoDB, định danh file theo cảnh, hash text và giọng. Tác vụ `create_audio` lấy text từ `result.sceneId` theo owner/phiên, giữ giọng đã chọn và có partial unique index (`result.sceneId`, `audioAttempt`) để không tạo trùng lần chạy, kể cả khác key. Tác vụ sinh cảnh lưu `audioOperationId` cho lần audio đầu để API theo dõi cả hai bước mà không giữ khóa sinh text trong lúc chờ TTS.

KQ-015: Retry text/hỏi đáp cập nhật nguyên tử ngay trên operation (trạng thái, attempt, key đã chấp nhận). Mảng `retries` có tối đa hai mục. Retry audio giữ lịch sử từng lần chạy, dùng unique index theo cảnh/attempt. Sau khi lease hết hạn, chỉ phục hồi từ dữ liệu đã lưu; chưa có text/câu trả lời thì giữ `interrupted`.

KQ-016–017: Operation `answer_question` giữ `questionInput` (cảnh, câu hỏi) và `result.questionId`. `SceneQuestion._id` dùng cùng ID với operation để tránh lưu lặp và đối soát sau gián đoạn. Câu trả lời lưu model, prompt version và trích dẫn nguyên văn đã kiểm qua đường đi. Index phân trang lịch sử theo owner/phiên/cảnh/`createdAt`/`_id`.

KQ-042: `SceneQuestion.audio` tùy chọn lưu `status`, `url`, `voice`, `contentHash`, `bytes`, `operationId` và `attempt`. `create_answer_audio` dùng worker/lease của audio cảnh, nhưng tra `result.questionId` theo chủ sở hữu và phiên, đọc `answer`, lưu file ở namespace `answer-{questionId}`. Partial unique index (`result.questionId`, `audioAttempt`) ngăn trùng lượt chạy. Không cần backfill câu trả lời cũ; người dùng có thể yêu cầu đọc lại câu trả lời đã lưu. Không tạo audio cho `insufficient_context`.

Chạy `npm test` trong `backend`. Để chạy test MongoDB thật, đặt `MONGODB_TEST_URI` trước khi chạy. Test tạo database tên ngẫu nhiên với tiền tố `kidoquest_test_` và dọn database đó sau khi chạy. Tài khoản MongoDB thử cần quyền tạo index và xóa database thử.