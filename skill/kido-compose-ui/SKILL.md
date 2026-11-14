---
name: kido-compose-ui
description: Xây dựng và đánh giá màn hình Kotlin Jetpack Compose cho app sách nói thiếu nhi của workspace này, bao gồm UI state, thiết kế Material 3, điều hướng và kiểm tra hình ảnh. Dùng khi làm giao diện Android; không dùng để dựng website hoặc chỉnh tài liệu báo cáo.
metadata:
  origin: project-local
---

# Kotlin/Compose cho app sách nói

## Xác định đúng nền

Đọc đề xuất hiện tại và module Android được giao. App mới dùng Kotlin/Compose; mã Java/XML trong `tk/Audiobook` phục vụ tìm hiểu hành vi và hợp đồng API. Nếu chưa có module Compose, xác định vị trí app mới từ cấu trúc workspace và yêu cầu hiện tại, rồi dựng phần cần dùng. Không chuyển cả nguồn tham khảo chỉ để thêm một màn hình.

Đối chiếu Compose BOM, Kotlin, AGP và JDK thực tế trước khi thêm API. Tách quyết định nâng công cụ build khỏi quyết định sửa bố cục. Chỉ thêm thư viện mà luồng đã chọn cần.

## State và tích hợp

- Màn hình nhận `UiState` và các callback hành động; ViewModel giữ trạng thái nghiệp vụ, repository giao tiếp backend. Tránh thêm nhiều tầng trừu tượng cho một luồng nhỏ.
- Thu thập state theo lifecycle. Dùng state cục bộ cho trạng thái giao diện đơn giản; dùng `rememberSaveable` cho dữ liệu nhỏ cần khôi phục. Dùng ID phiên/cảnh để tải lại nội dung dài đã lưu.
- Gọi tạo truyện, TTS hoặc lưu phiên từ hành động có chủ đích; không gọi API trong thân composable hay effect có key thay đổi theo tiến độ audio.
- Phân biệt đang tải truyện, đang tạo audio, sẵn sàng và lỗi từng bước. Khi retry TTS, giữ văn bản và lựa chọn đã có.
- Điều hướng bằng ID và trạng thái cần thiết, không truyền toàn bộ cây truyện/audio qua route. Kiểm tra back, xoay màn hình, thoát và mở lại.

## Thiết kế và nội dung thật

Tạo theme Material 3, spacing, typography và trạng thái thành phần dùng chung. Tôn trọng phong cách người dùng chọn; bảng màu trong đề xuất là gợi ý. Dùng nội dung tiếng Việt thật, tiêu đề dài, cảnh nhiều đoạn và thông báo lỗi để thiết kế, không chỉ dữ liệu ngắn đẹp.

Trang kể chuyện ưu tiên nội dung, điều khiển nghe và hai lựa chọn. Cảnh trang trí phải hỗ trợ câu chuyện; trạng thái đang gọi AI phải nhìn thấy rõ. Tách ảnh minh họa chuẩn bị sẵn và ảnh thực sự được tạo cho phiên khi mô tả sản phẩm.

Giữ mục tiêu chạm tối thiểu 48dp, nhãn rõ cho điều khiển biểu tượng, trạng thái lựa chọn có ý nghĩa với TalkBack, chữ theo sp và tương phản dễ đọc. Xử lý insets và bàn phím; tránh vừa để Scaffold xử lý vừa cộng lại cùng một inset. Giữ chữ không bị cắt khi tăng font. Không tự cắt ngắn nội dung truyện để che lỗi layout.

Khi cần, đọc skill `adaptive` hoặc `edge-to-edge` qua danh mục của workspace. Với vấn đề hiệu năng có bằng chứng, đọc `jetpack-compose-performance` và đối chiếu phiên bản API trước khi áp dụng.

## Kiểm chứng

Build phần đã đổi; kiểm tra luồng chính trên thiết bị/emulator và quan sát ảnh của các màn hình đã triển khai. Kiểm tra loading/error/retry, nội dung dài, font lớn và kích thước màn hình khác nhau phù hợp phạm vi. Dùng Compose UI tests cho trạng thái/hành động quan trọng khi cần; build thành công chưa chứng minh giao diện đã được kiểm tra bằng mắt.

Trong tiến độ, ghi task và bằng chứng hoàn thành; không tự gán ngày hoặc người phụ trách.

## Nguồn tham khảo

Skill viết riêng cho workspace, không phải một bản upstream tải nguyên gốc.

- [Compose UI architecture](https://developer.android.com/develop/ui/compose/architecture): đọc khi chọn chủ sở hữu state và luồng sự kiện.
- [State in Compose](https://developer.android.com/develop/ui/compose/state): đọc khi cần khôi phục state hoặc xử lý side effect.
- [Compose accessibility](https://developer.android.com/develop/ui/compose/accessibility/api-defaults): đọc khi xây điều khiển và semantics.
