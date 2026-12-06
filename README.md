# KidoQuest

Ứng dụng Android nghe truyện tương tác bằng AI: chọn hành động, khám phá các nhánh và hỏi đáp dựa trên nội dung câu chuyện.

## Trạng thái và bắt đầu

Phần E Android (KQ-019–KQ-028) đã triển khai và kiểm chứng trên Pixel_8 AVD. Bằng chứng playback nền/audio focus, tiếp tục đúng vị trí sau force-stop, thư viện và UI được ghi trong [checklist tích hợp](docs/integration-checks.md); trạng thái đầy đủ nằm ở [bảng task](TASKS_KidoQuest.md).

Mở thư mục `android/` trong Android Studio để build ứng dụng Compose. Chạy backend riêng trong Terminal theo [hướng dẫn backend](backend/README.md). Cấu hình AI/TTS chỉ trong `backend/.env`; không đưa khóa vào APK hoặc Git. Khi thiếu khóa, xem [ca kiểm thử bằng dữ liệu mẫu](docs/integration-checks.md#kq-030--mất-kết-nối-và-phục-hồi-trên-pixel_8); không xem fixture là kết quả sinh truyện hoặc giọng đọc thật.

Các hạng mục nghiệm thu toàn sản phẩm, máy thật/LAN và đánh giá chi phí còn mở được liệt kê riêng trong [KQ-031–KQ-040](TASKS_KidoQuest.md).

## Tài liệu

- [Kế hoạch triển khai](PLAN_KidoQuest.md)
- [Checklist công việc](TASKS_KidoQuest.md)
- [Ca kiểm thử tích hợp và chuẩn bị nghiệm thu](docs/integration-checks.md)
- [Cách chạy và chấm đánh giá AI](docs/story-evaluation.md#kq-031--bộ-đánh-giá-trên-truyện-sinh-thật)
- [Hướng dẫn UI và assets](docs/UI_ASSETS.md)
- [Danh mục skill](skill/README.md)
- [Hướng dẫn cho coding agent](AGENTS.md)

## Demo trong Android Studio

1. Khởi động MongoDB và 9Router. Cấu hình `backend/.env` theo [hướng dẫn backend](backend/README.md), gồm `MONGODB_URI`, Gemini và Azure Speech. Với 9Router đã kiểm chứng, dùng alias `ag/gemini-3.8-flash-low`; kiểm tra model thực tế vì alias có thể trả model khác. Trong `backend/`, chạy `npm ci` nếu chưa cài dependency, rồi `npm start`. Kiểm tra `http://127.0.0.1:3000/ready` trả 200.
2. Mở `android/` trong Android Studio, cài SDK 37 nếu được yêu cầu, chọn build `debug`, chọn Pixel_8 Emulator và bấm **Run**. App debug gọi API sản phẩm tại `http://10.0.2.2:3000`; không chạy `npm run pilot:api` cho demo này. `10.0.2.2` chỉ dùng trên emulator; máy thật qua LAN cần cấu hình địa chỉ backend và kết nối riêng.
3. Đăng ký tài khoản thử hoặc đăng nhập. Tạo hành trình **Rừng xanh – Giúp đỡ bạn bè – 3 cảnh**. Đọc chữ trong lúc chờ giọng đọc; bấm **Phát** rồi thử tạm dừng/tua. Cuộn qua đoạn truyện để chọn hành động và tiếp tục đến cảnh 3.
4. Mở **Thư viện** để tiếp tục một phiên đã lưu. Kiểm tra tiến độ sau khi force-stop theo [ca kiểm thử KQ-021/KQ-022](docs/integration-checks.md#kq-021kq-022kq-024kq-028--kiểm-thử-phần-e-trên-pixel_8). Demo AI/TTS thật cần cấu hình khóa riêng; các ca fixture chỉ xác minh tích hợp ứng dụng, player và API.

[Hợp đồng API](docs/api.md) mô tả luồng sản phẩm và có dữ liệu mẫu cho Compose Preview.

Thư mục `tk/` chứa tài liệu và mã tham khảo cục bộ, được bỏ qua bởi Git. Các tài liệu này không nằm trong bản clone của repository KidoQuest.
