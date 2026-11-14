---
name: audiobook-playback
description: Xây và sửa phát sách nói trong app Kotlin Compose, gồm Media3, UI điều khiển, tiến độ nghe, audio theo cảnh và nghe bản tải. Dùng khi tác vụ liên quan playback hoặc audio lifecycle; không dùng cho sinh truyện hay hệ thống video.
metadata:
  origin: project-local
---

# Phát truyện và lifecycle âm thanh

## Kiểm tra trước khi sửa

Tìm chủ sở hữu player thực tế, màn hình đang điều khiển nó và định danh nội dung đang phát. Nguồn Java tham khảo có cả `AudioPlaybackManager` và logic trong `PlayerActivity`; xem hành vi cần giữ thay vì bê nguyên hai cơ chế sang app mới.

App mới ưu tiên AndroidX Media3 khi triển khai playback mới; kiểm tra dependency/API đang dùng trước. Thao tác sửa nhỏ trên nền đã tồn tại không tự yêu cầu migration cả hệ thống.

## Một nguồn trạng thái

- UI Compose quan sát trạng thái player và gửi lệnh; không tạo player mới mỗi lần recomposition hoặc mỗi lần mở mini-player.
- Nếu có phát nền, đặt quyền sở hữu playback phù hợp ở service/session và dùng controller cho UI. Kiểm tra foreground-service requirements theo target SDK và tài liệu hiện tại.
- Lưu định danh sách/phiên/cảnh/chương, vị trí, tốc độ và trạng thái cần tiếp tục. Không dùng URL audio làm định danh duy nhất.
- Audio của nhánh nào gắn với cảnh/nhánh đó; khi đổi nhánh, không để audio cũ tiếp tục dưới văn bản mới. Khi chỉ điều hướng xem lại, giữ hành vi phát/dừng theo thiết kế đã chốt.
- Chuẩn bị nguồn phát bất đồng bộ; chỉ seek khi player đã sẵn sàng và chặn giá trị ngoài duration. Phân biệt buffering, lỗi tải, paused và ended.
- Lưu tiến độ theo nhịp phù hợp và tại chuyển cảnh/dừng; tránh gọi backend mỗi tick hiển thị thanh tiến độ. Xử lý bản cập nhật cũ đến muộn không ghi đè cảnh đang nghe.

## TTS và bản tải

Tách trạng thái tạo văn bản khỏi tạo audio. Audio lỗi cho phép tạo lại audio của cùng cảnh, không tự tạo nội dung truyện mới. Cache theo định danh nội dung và giọng; thay giọng không được vô tình phát cache của giọng trước.

Nếu task có offline, chỉ đánh dấu tải xong sau khi có đủ tệp và metadata. Không coi cache streaming bị dọn bất kỳ lúc nào là bản tải bền vững. Giữ thao tác xóa bản tải tách khỏi xóa truyện trên server. Trạng thái offline không được hứa vẫn gọi AI hoặc TTS trên mạng được.

## Tình huống cần kiểm chứng

Kiểm tra play/pause/seek, chuyển chương/cảnh, mở mini-player, xoay màn hình, màn hình khóa, cuộc gọi hoặc mất audio focus, rút tai nghe và mất mạng. Tập trung những tình huống mà phạm vi thay đổi ảnh hưởng. Khi đã triển khai offline, thử bật chế độ máy bay và nghe bản đã tải.

Phân biệt kiểm thử bằng nguồn audio mẫu với kiểm thử audio thật do pipeline TTS tạo. Báo đúng phần chưa chạy trên thiết bị.

## Nguồn tham khảo

Skill viết riêng cho dự án, dựa trên hành vi cần có và tài liệu Android; không kèm SDK hoặc script bên ngoài.

- [Media3 background playback](https://developer.android.com/media/media3/session/background-playback): đọc khi triển khai service/session, lifecycle và notification.
- [Media3 downloading media](https://developer.android.com/media/media3/exoplayer/downloading-media): đọc khi task có tải và nghe ngoại tuyến.
