# KidoQuest

Ứng dụng Android nghe truyện tương tác bằng AI: chọn hành động, khám phá các nhánh và hỏi đáp dựa trên nội dung câu chuyện.

## Bắt đầu bàn giao

**Bạn Android: đọc [hướng dẫn tích hợp](docs/android-handoff.md) trước.** Lấy mã từ nhánh [`kidoquest/backend-handoff`](https://github.com/huunghiac/kidoquest/tree/kidoquest/backend-handoff), chạy lại demo 3 cảnh rồi nối thư viện và tiếp tục nghe.

- **Backend sẵn sàng:** Xác thực, truyện 3/5 cảnh, MP3, thư viện/tiến độ, retry và hỏi đáp theo cảnh. Luồng Gemini/Azure 3 và 5 cảnh đã chạy ở tầng API; Gemini đạt 3/3 câu hỏi mẫu. [Hợp đồng API](docs/api.md) · [Kiểm thử backend](backend/README.md#kiểm-thử-bàn-giao-backend).
- **Android đã demo:** Đăng nhập, đi 3 cảnh, chọn nhánh, phát/tạm dừng/tua và mở lại cảnh **trong cùng phiên** trên Pixel_8. Không dùng API pilot. [Cách chạy demo](#demo-trong-android-studio).
- **Android chưa nối:** Thư viện/khôi phục sau khi thoát app, hỏi đáp, retry tác vụ sản phẩm và phát nền/mini-player. Chưa xác nhận 5 cảnh trong app hay chạy trên máy thật/LAN. `GET /story-options` chưa triển khai; đánh giá KQ-031 còn mở.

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
