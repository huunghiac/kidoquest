# Giao diện KidoQuest khi nhóm chưa biết thiết kế hoặc vẽ

Tài liệu thực hiện KQ-007, KQ-008, KQ-009 và KQ-028 trong [bảng task](../TASKS_KidoQuest.md). Đây là hướng dẫn chuẩn bị; chưa có bộ ảnh hoặc UI đã được nghiệm thu.

## 1. Cách tiếp cận

Nhóm có thể làm KidoQuest mà không tự vẽ tranh. Cần giải quyết riêng hai phần:

- **Bố cục và thao tác:** dựng bằng code Kotlin/Compose, thành phần Material 3 và một theme thống nhất.
- **Ảnh minh họa:** chọn một bộ có sẵn phù hợp hoặc chuẩn bị ảnh riêng; dùng ảnh như bìa/chủ đề, không yêu cầu một tranh riêng cho mỗi cảnh AI tạo.

Figma là tùy chọn. Với nhóm này, ưu tiên dựng bản xem thử ngay trong Android Studio bằng composable và `@Preview`. Dữ liệu Preview là dữ liệu mẫu; không gọi backend, Gemini hay TTS để render Preview.

## 2. Thành phần và màn hình

| Cần làm | Cách thực hiện P0 |
|---|---|
| Điều hướng chính | Thành phần Material 3 với nhãn ngắn, icon cùng bộ; chỉ hiển thị mục thực sự có chức năng |
| Bìa truyện | Một ảnh chủ đề, tên truyện và thông tin ngắn; không dựng card quá nhiều chi tiết |
| Lựa chọn hành động | Hai nút/khối lựa chọn rõ, chứa được câu dài; có trạng thái đang gửi/đã chọn |
| Nhập thông tin | Text field, chip chọn chủ đề/mục tiêu, nút tạo; dùng trạng thái lỗi thống nhất |
| Audio | Điều khiển play/pause, seek và tốc độ rõ; mini-player cùng trạng thái với màn đọc |
| Hỏi đáp | Bottom sheet có nội dung, gửi câu hỏi, câu trả lời và phần căn cứ dễ phân biệt |
| Hành trình nhánh | `LazyColumn` với các dòng cảnh thụt cấp, tên lựa chọn và đánh dấu nhánh đang xem; chưa cần Canvas hoặc đồ thị kéo/zoom |
| Loading/lỗi | Text ngắn giải thích bước hiện tại và hành động tiếp theo; không chỉ có spinner quay vô hạn |

Không cần học công cụ vẽ để làm wireframe: có thể bắt đầu bằng danh sách các khối màn hình, sơ đồ Mermaid và composable đơn giản. Chỉ bổ sung ảnh sau khi luồng và nội dung đã đúng.

## 3. Một bộ thiết kế đủ dùng

Định hướng hiện tại là cuốn truyện phiêu lưu: nền kem, xanh đêm và điểm nhấn cam. Đây là brief ban đầu để triển khai theme, không phải bảng màu đã được kiểm tra tương phản.

KQ-008 cần chốt:

- Một palette có các vai trò nền, chữ, primary, secondary và trạng thái lỗi; kiểm tra tương phản khi ghép màu thật.
- Font hệ thống hỗ trợ tiếng Việt trước; chưa cần tải hoặc phối nhiều font.
- Một hệ spacing dùng lặp lại, chẳng hạn 8/12/16/24dp; chữ theo typography role và sp, không đặt kích thước ngẫu nhiên từng màn.
- Một bộ icon, quy tắc góc bo và trạng thái nút/chip/card.
- Màn đọc ưu tiên chữ và hai lựa chọn; khi tăng font, nội dung vẫn cuộn và thao tác không bị che.

Material 3 cung cấp thành phần và theme theo color, typography, shape để tái sử dụng. Xem [Material 3 trong Compose](https://developer.android.com/develop/ui/compose/designsystems/material3).

Không cần hoàn thiện mọi phong cách hoặc nhiều theme để bắt đầu. Chốt một phương án trước, áp dụng nhất quán rồi kiểm tra bằng ảnh màn hình.

## 4. Bộ hình tối thiểu

| Tài nguyên | Số lượng dự kiến | Cách dùng |
|---|---:|---|
| Ảnh bìa/chủ đề | 3 | Dùng cho thiết lập, bìa phiên và màn đọc như hình đại diện chủ đề |
| Hình trang chủ/trạng thái rỗng | 0–1 | Tùy bố cục; có thể dùng lại ảnh cùng bộ nếu phù hợp |
| Icon thao tác | Một bộ dùng chung | Play, pause, back, thư viện, hỏi đáp, tiếp tục |

Ảnh phải phù hợp ý nghĩa hiển thị. Một hình khu rừng có thể làm bìa cho truyện rừng, nhưng không nên trình bày như ảnh AI vừa vẽ đúng hành động của nhân vật tại cảnh đó.

Nguồn có thể tham khảo là [Storyset](https://storyset.com/faqs): trang này cho phép chọn màu/lớp hiển thị và tải SVG hoặc PNG; bản miễn phí yêu cầu attribution. Chọn một style rồi giữ nguyên cho toàn app, lưu đường dẫn và thông báo sử dụng của tài nguyên thực tế được chọn.

Để tích hợp đơn giản, dùng PNG/WebP đã tối ưu vào Android resources. Nếu chọn SVG, kiểm tra khả năng import thành Vector Drawable; không mặc định mọi SVG trên web dùng trực tiếp được bằng `painterResource`. Không cần hiệu ứng hoạt hình từ website để hoàn thành P0.

Nếu chuẩn bị ảnh bằng AI, tạo bộ ảnh cố định cùng phong cách rồi kiểm tra trước khi đóng gói; không biến việc sinh ảnh theo thời gian thực thành điều kiện để truyện chạy. Tính năng ảnh bìa AI trong app vẫn là KQ-039/P1.

## 5. Quy trình xem và sửa trong Android Studio

1. Dựng màn hình với state mẫu: nội dung bình thường, tên dài, đang tạo text, đã có text/đang tạo audio, lỗi text, lỗi TTS và phiên rỗng.
2. Viết `@Preview` cho các state cần kiểm tra; Preview không tạo API call trả phí.
3. Xem trên kích thước nhỏ/lớn và font tăng, sửa chữ tràn, nút bị che, bố cục quá dày hoặc khó phân biệt.
4. Chạy app trên emulator/điện thoại để thử chạm, bàn phím, cuộn, điều hướng và phát âm thanh. Preview đẹp chưa chứng minh các thao tác này chạy đúng.
5. Chụp ảnh màn hình của bản đang chạy, quan sát cả chuỗi màn hình và sửa điểm không thống nhất.

Tham khảo [Compose Preview](https://developer.android.com/develop/ui/compose/tooling/previews) cho cách xem trạng thái và kích thước trong Android Studio.

## 6. Tiêu chí hoàn thành

- Các màn hình dùng chung theme và phong cách minh họa.
- Chữ tiếng Việt, nội dung dài và font lớn không làm mất thao tác.
- Điều khiển có nhãn/semantics phù hợp và vùng chạm đủ lớn.
- Luồng loading/lỗi/thử lại thể hiện đúng bước thực tế, không che lỗi bằng hiệu ứng.
- Bộ ảnh thực tế được dùng có nguồn và attribution cần thiết; chưa chọn ảnh thì không ghi đã hoàn thành.
- Đã quan sát ảnh màn hình và thử luồng trên thiết bị, không chỉ dựa vào build/Preview.

Phần khó cần ưu tiên của KidoQuest là trạng thái nhánh, AI/TTS và playback. Chọn cách chuẩn bị UI/ảnh như trên giúp nhóm tập trung vào các phần đó mà vẫn có giao diện chỉn chu.
