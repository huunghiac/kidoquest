# KidoQuest

Ứng dụng Android nghe truyện tương tác bằng AI: chọn hành động, khám phá các nhánh và hỏi đáp dựa trên nội dung câu chuyện.

## Trạng thái

- **Đã xong:** Nền backend Express/MongoDB đã được kiểm tra với MongoDB thật. Pilot đã sinh truyện qua 9Router, tạo MP3 bằng Azure Speech và phục vụ file qua HTTP cục bộ (KQ-002, KQ-003).
- **Đang làm:** Project Kotlin/Compose đã Sync, build và chạy app mẫu trên emulator. Còn kiểm tra Compose Preview và máy thật (KQ-001). Hợp đồng API và JSON mẫu đã có bản nháp để hai bạn xem (KQ-004).
- **Chưa triển khai:** Màn hình truyện, API sản phẩm, xác thực, lưu phiên, truyện phân nhánh, hỏi đáp và phát audio trên Android. Mốc chạy trọn luồng Android → backend → AI/TTS vẫn đang chờ tích hợp.

Nhóm 2 người có quỹ 6 tuần. Xem [bảng task](TASKS_KidoQuest.md) để theo dõi phân công và bằng chứng hoàn thành.

## Tài liệu

- [Kế hoạch triển khai](PLAN_KidoQuest.md)
- [Checklist công việc](TASKS_KidoQuest.md)
- [Hướng dẫn UI và assets](docs/UI_ASSETS.md)
- [Danh mục skill](skill/README.md)
- [Hướng dẫn cho coding agent](AGENTS.md)

Mở `android/` trong Android Studio. Chạy backend riêng bằng Terminal theo [hướng dẫn backend](backend/README.md). Bản nháp [hợp đồng API](docs/api.md) có dữ liệu mẫu cho Compose Preview.

Thư mục `tk/` chứa tài liệu và mã tham khảo cục bộ, được bỏ qua bởi Git. Các tài liệu này không nằm trong bản clone của repository KidoQuest.
