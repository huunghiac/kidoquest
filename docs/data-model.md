# Mô hình dữ liệu truyện (KQ-010)

Mongoose quản lý bốn collection qua `createStoryModels(connection)` trong `backend/src/story-models.js`. ID tham chiếu bên trong DB dùng ObjectId. API sẽ chuyển sang chuỗi. Model dành cho backend sản phẩm, chạy độc lập với pilot KQ-006.

| Model | Dữ liệu và cách truy vấn |
|---|---|
| StorySession | Tên, chủ đề, mục tiêu, độ sâu, cảnh đầu và tiến độ nghe. Thư viện lọc theo owner và archived, sắp theo updatedAt và ID. |
| StoryScene | Nội dung, cảnh cha, lựa chọn nguồn, hai nút chọn và metadata MP3. Đọc theo owner và phiên. Unique index trên sessionId, parentSceneId, sourceChoiceId giữ một cảnh gốc và một cảnh con cho mỗi lựa chọn. |
| GenerationOperation | Phạm vi, request fingerprint, trạng thái, số lần thử, lease và kết quả. Unique index owner/scope/key ngăn tạo trùng tác vụ. Job tạo cảnh đầu giữ thiết lập đã chuẩn hóa trong `openingInput` để worker có thể chạy sau khi nhận yêu cầu. |
| SceneQuestion | Câu hỏi, câu trả lời và trích dẫn theo cảnh. Lịch sử lọc bằng owner, phiên và cảnh. |

Khi nối API, lấy ownerId từ phiên xác thực. Server còn phải kiểm tra cảnh cha thuộc cùng phiên, lựa chọn tồn tại trong cảnh cha, độ sâu và giới hạn tổng số cảnh. Worker phải claim tác vụ bằng cập nhật nguyên tử trước khi gọi AI. Unique index chỉ bảo vệ dữ liệu đã lưu. Tiến độ phải cập nhật với điều kiện revision hiện tại.

Chạy `npm test` trong `backend`. Để chạy test MongoDB thật, đặt `MONGODB_TEST_URI` trước khi chạy. Test tạo database tên ngẫu nhiên với tiền tố `kidoquest_test_` và dọn database đó sau khi chạy. Tài khoản MongoDB thử cần quyền tạo index và xóa database thử.