# KidoQuest

Ứng dụng Android nghe truyện tương tác bằng AI: chọn hành động, khám phá các nhánh và hỏi đáp dựa trên nội dung câu chuyện.

## Trạng thái

- **Đã xong:** Nền backend Express/MongoDB đã được kiểm tra với MongoDB thật. Pilot đã sinh truyện qua 9Router, tạo MP3 bằng Azure Speech và phục vụ file qua HTTP cục bộ (KQ-002, KQ-003).
- **Sẵn sàng bàn giao backend:** Xác thực, truyện 3/5 cảnh, MP3, thư viện/vị trí nghe, retry và hỏi đáp theo cảnh. Đã kiểm tra MongoDB thật, luồng Gemini/Azure và ba câu hỏi mẫu qua Gemini. Xem [hợp đồng API](docs/api.md) và [kiểm thử](backend/README.md#kiểm-thử-bàn-giao-backend).
- **Đã demo sản phẩm trên Pixel_8 Emulator:** Đăng nhập thật, tạo truyện 3 cảnh, chọn nhánh, phát/tạm dừng/tua MP3 có xác thực và mở lại cảnh đã lưu. Không dùng API pilot. Xem [cách chạy demo](#demo-trong-android-studio).
- **Còn lại trên Android:** Máy thật và Wi-Fi/LAN, phát nền/mini-player, nối thư viện/tiến độ, hỏi đáp và retry tổng quát. Chưa kiểm thử đường đi 5 cảnh trên app.

Nhóm 2 người có quỹ 6 tuần. Xem [bảng task](TASKS_KidoQuest.md) để theo dõi phân công và bằng chứng hoàn thành.

## Tài liệu

- [Kế hoạch triển khai](PLAN_KidoQuest.md)
- [Checklist công việc](TASKS_KidoQuest.md)
- [Hướng dẫn UI và assets](docs/UI_ASSETS.md)
- [Danh mục skill](skill/README.md)
- [Hướng dẫn cho coding agent](AGENTS.md)

## Demo trong Android Studio

1. Khởi động MongoDB và 9Router. Cấu hình `backend/.env` theo [hướng dẫn backend](backend/README.md), gồm `MONGODB_URI`, Gemini và Azure Speech. Với 9Router đã kiểm chứng, dùng alias `ag/gemini-3.8-flash-low`; kiểm tra model thực tế vì alias có thể trả model khác. Trong `backend/`, chạy `npm ci` nếu chưa cài dependency, rồi `npm start`. Kiểm tra `http://127.0.0.1:3000/ready` trả 200.
2. Mở `android/` trong Android Studio, chọn build `debug`, chọn Pixel_8 Emulator và bấm **Run**. App debug gọi API sản phẩm tại `http://10.0.2.2:3000`; không chạy `npm run pilot:api` cho demo này.
3. Đăng ký tài khoản thử hoặc đăng nhập. Tạo hành trình **Rừng xanh – Giúp đỡ bạn bè – 3 cảnh**. Đọc chữ trong lúc chờ giọng đọc; bấm **Phát** rồi thử tạm dừng/tua. Cuộn qua đoạn truyện để chọn hành động và tiếp tục đến cảnh 3.
4. Ở cảnh cuối, bấm **Về cảnh trước**, chọn lại cùng hành động. Cảnh và MP3 đã lưu mở lại trong cùng phiên, không tạo tác vụ mới. Bước này không phải tính năng thư viện hay tiếp tục nghe sau khi thoát app.

[Hợp đồng API](docs/api.md) mô tả luồng sản phẩm và có dữ liệu mẫu cho Compose Preview.

Thư mục `tk/` chứa tài liệu và mã tham khảo cục bộ, được bỏ qua bởi Git. Các tài liệu này không nằm trong bản clone của repository KidoQuest.
