# KidoQuest backend

## Trạng thái backend

- **Đã xong:** KQ-002 đã kiểm tra `/health` và `/ready` với MongoDB thật. KQ-003 đã chạy pilot sinh truyện, tạo MP3 và phục vụ file qua HTTP cục bộ. Xem kết quả và cách chạy ở bên dưới.
- **Có bản nháp:** KQ-004 đã có hợp đồng API và JSON mẫu, chờ nhóm thống nhất để các API sản phẩm được triển khai.
- **Chưa triển khai:** Xác thực, lưu phiên/cảnh/nhánh, hỏi đáp, lưu media theo từng cảnh và tích hợp Android. Pilot chạy bằng lệnh trong terminal.

## Cài đặt và chạy backend

Cần Node.js từ 22.11 và npm. Chạy các lệnh sau trong thư mục `backend/`:

```powershell
npm ci
npm test
npm start
```

Nếu máy chưa có `.env`, sao chép `.env.example` rồi điền cấu hình. Giữ `.env` hiện tại nếu đã cấu hình 9Router. Thêm `MONGODB_URI` trỏ đến MongoDB local hoặc database thử của nhóm. Mặc định server chỉ lắng nghe trên loopback tại cổng 3000.

- `GET http://127.0.0.1:3000/health` trả 200 khi Express đang chạy.
- `GET http://127.0.0.1:3000/ready` trả 200 khi ping MongoDB thành công, 503 khi thiếu cấu hình hoặc mất kết nối.

Nếu dùng Docker Desktop cho MongoDB local, chạy MongoDB trong terminal riêng:

```powershell
docker run --rm --name kidoquest-mongo -p 127.0.0.1:27017:27017 -v kidoquest-mongo-data:/data/db mongo:8.0
```

Thêm `MONGODB_URI=mongodb://127.0.0.1:27017/kidoquest` vào `.env`, rồi chạy hoặc khởi động lại backend.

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

- Azure Speech F0 có 500.000 ký tự Neural TTS mỗi tháng và tối đa 20 lượt TTS thời gian thực mỗi phút. Theo dõi lượt gọi và số ký tự gửi từ backend. Xem chi phí thực tế trong **Cost Management → Cost analysis**, lọc theo tài nguyên Speech. Số ký tự đếm trong app phục vụ ước tính. [Bảng giá Azure Speech](https://azure.microsoft.com/en-us/pricing/details/speech/) · [Hạn mức Azure](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/speech-services-quotas-and-limits#text-to-speech-quotas-and-limits-per-resource) · [Cost Analysis](https://learn.microsoft.com/en-us/azure/cost-management-billing/costs/quick-acm-cost-analysis)
- Theo dõi số lần gọi và trường `usage` do 9Router trả về. Hạn mức của kết nối Antigravity phụ thuộc tài khoản upstream. Pilot chưa xác minh số hạn mức hoặc chi phí thực tế của tài khoản AI. Kiểm tra ở giao diện quản lý kết nối/tài khoản trước khi chạy nhiều phiên.
- Nghe lại MP3 qua HTTP đọc file sẵn, không gọi thêm AI hoặc TTS.


- [Tài liệu 9Router](https://github.com/decolua/9router)
- [Azure Text to Speech REST API](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/rest-text-to-speech)
- [Hợp đồng API dự thảo](../docs/api.md) và [JSON cho Compose Preview](../docs/fixtures/story-session.json)