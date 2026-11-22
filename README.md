# KidoQuest

Ứng dụng Android nghe truyện tương tác bằng AI: chọn hành động, khám phá các nhánh và hỏi đáp dựa trên nội dung câu chuyện.

## Trạng thái

- **Đã xong:** Nền backend Express/MongoDB đã được kiểm tra với MongoDB thật. Pilot đã sinh truyện qua 9Router, tạo MP3 bằng Azure Speech và phục vụ file qua HTTP cục bộ (KQ-002, KQ-003).
- **Đang làm:** Project Kotlin/Compose đã Sync, build và chạy app mẫu trên emulator. Còn kiểm tra Compose Preview và máy thật (KQ-001). Hợp đồng API tạo cảnh đầu và phát MP3 đã được duyệt. Các API còn lại ở mức bản nháp (KQ-004).
- **Chưa triển khai:** API truyện sản phẩm, lưu phiên, truyện phân nhánh và hỏi đáp. Backend đã có API xác thực, còn nối form Android. Luồng tạo cảnh và phát MP3 đã chạy trên emulator qua API thử (KQ-006).

Nhóm 2 người có quỹ 6 tuần. Xem [bảng task](TASKS_KidoQuest.md) để theo dõi phân công và bằng chứng hoàn thành.

## Tài liệu

- [Kế hoạch triển khai](PLAN_KidoQuest.md)
- [Checklist công việc](TASKS_KidoQuest.md)
- [Hướng dẫn UI và assets](docs/UI_ASSETS.md)
- [Danh mục skill](skill/README.md)
- [Hướng dẫn cho coding agent](AGENTS.md)

Mở `android/` trong Android Studio. Chạy backend riêng bằng Terminal theo [hướng dẫn backend](backend/README.md). [Hợp đồng API](docs/api.md) có luồng tạo cảnh đầu đã duyệt và dữ liệu mẫu cho Compose Preview.

Thư mục `tk/` chứa tài liệu và mã tham khảo cục bộ, được bỏ qua bởi Git. Các tài liệu này không nằm trong bản clone của repository KidoQuest.
