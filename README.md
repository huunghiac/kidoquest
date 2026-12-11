# KidoQuest

Ứng dụng Android nghe truyện tương tác bằng AI: chọn hành động, khám phá các nhánh và hỏi đáp dựa trên nội dung câu chuyện.

## Trạng thái và bắt đầu

Phần E Android (KQ-019–KQ-028) đã triển khai và kiểm chứng trên Pixel_8 AVD. Bằng chứng playback nền/audio focus, tiếp tục đúng vị trí sau force-stop, thư viện và UI được ghi trong [checklist tích hợp](docs/integration-checks.md); trạng thái đầy đủ nằm ở [bảng task](TASKS_KidoQuest.md).

Mở thư mục `android/` trong Android Studio để build ứng dụng Compose. Chạy backend riêng trong Terminal theo [hướng dẫn backend](backend/README.md). Cấu hình AI/TTS chỉ trong `backend/.env`; không đưa khóa vào APK hoặc Git. Khi thiếu khóa, xem [ca kiểm thử bằng dữ liệu mẫu](docs/integration-checks.md#kq-030--mất-kết-nối-và-phục-hồi-trên-pixel_8); không xem fixture là kết quả sinh truyện hoặc giọng đọc thật.

Các hạng mục còn mở về máy thật/LAN, nghiệm thu toàn sản phẩm và nâng cấp tùy chọn được liệt kê trong [KQ-032–KQ-040](TASKS_KidoQuest.md).

## Tài liệu

- [Kế hoạch triển khai](PLAN_KidoQuest.md)
- [Checklist công việc](TASKS_KidoQuest.md)
- [Ca kiểm thử tích hợp và chuẩn bị nghiệm thu](docs/integration-checks.md)
- [Cách chạy và chấm đánh giá AI](docs/story-evaluation.md#kq-031--bộ-đánh-giá-trên-truyện-sinh-thật)
- [Hướng dẫn UI và assets](docs/UI_ASSETS.md)
- [Danh mục skill](skill/README.md)
- [Hướng dẫn cho coding agent](AGENTS.md)

## Demo trong Android Studio

1. Khởi động MongoDB và 9Router. Cấu hình `backend/.env` theo [hướng dẫn backend](backend/README.md), gồm `MONGODB_URI`, Gemini và Azure Speech. Với 9Router đã kiểm chứng, dùng alias `ag/gemini-3.8-flash-low`; kiểm tra model thực tế vì alias có thể trả model khác. Trong `backend/`, chạy `npm ci` nếu chưa cài dependency, rồi `npm run demo:check`. Lệnh kiểm tra MongoDB, danh sách model 9Router và khóa Azure Speech, không sinh truyện hay MP3. Sau đó chạy `npm start` và kiểm tra `http://127.0.0.1:3000/ready` trả 200. Nếu demo báo `STORY_FAILED` dù preflight đạt, kiểm tra lỗi sinh nội dung và quota trong 9Router; danh sách model không chứng minh model đang phục vụ.
2. Mở `android/` trong Android Studio, cài SDK 37 nếu được yêu cầu, chọn build `debug`, chọn Pixel_8 Emulator và bấm **Run**. App debug gọi API sản phẩm tại `http://10.0.2.2:3000`; không chạy `npm run pilot:api` cho demo này. `10.0.2.2` chỉ dùng trên emulator; máy thật qua LAN cần cấu hình địa chỉ backend và kết nối riêng.
3. Đăng ký tài khoản thử hoặc đăng nhập. Tạo hành trình **Rừng xanh – Giúp đỡ bạn bè – 5 cảnh**. Đọc chữ trong lúc chờ giọng đọc; bấm **Phát** rồi thử tạm dừng/tua. Chọn hành động đến cảnh 5, mở **Xem hành trình** để thử nhánh khác và hỏi **Vì sao?** trong cảnh đang xem.
4. Mở **Thư viện** để tiếp tục một phiên đã lưu. Kiểm tra tiến độ sau khi force-stop theo [ca thử lại trên Pixel_8](docs/integration-checks.md#thử-lại-demo-trên-pixel_8--07122026). Nếu sinh truyện lỗi và có nút **Thử lại**, dùng nút đó. Nếu tác vụ bị gián đoạn, chọn nhánh khác hoặc tạo truyện mới. Demo AI/TTS thật cần cấu hình khóa riêng; không lấy kết quả fixture làm bằng chứng Gemini.

[Hợp đồng API](docs/api.md) mô tả luồng sản phẩm và có dữ liệu mẫu cho Compose Preview.

Đăng nhập Google/Facebook cần tạo OAuth apps và cấu hình riêng theo [hướng dẫn xác thực](docs/api.md#xác-thực-đã-triển-khai-kq-005). Không cấu hình thì hai nút báo trạng thái chưa sẵn sàng; email/mật khẩu vẫn dùng bình thường. Không đưa Facebook App Secret vào Android hoặc Git.

Thư mục `tk/` chứa tài liệu và mã tham khảo cục bộ, được bỏ qua bởi Git. Các tài liệu này không nằm trong bản clone của repository KidoQuest.
