# Hướng dẫn cho agent trong đồ án

## Bối cảnh đã thống nhất

- Đồ án nhóm 2 người, quỹ thực hiện 6 tuần.
- App mới dùng **Kotlin + Jetpack Compose**. Backend tham khảo dùng Node.js/Express/MongoDB; thay đổi stack backend khi có yêu cầu hoặc lý do được thống nhất.
- Nhóm làm việc bằng **Android Studio**: mở project Gradle ở `android/`, chạy backend riêng bằng Terminal. Nhóm chưa biết thiết kế/vẽ; dùng Material 3, Compose Preview và bộ assets có sẵn theo `docs/UI_ASSETS.md`, không tự thêm yêu cầu Figma hay vẽ tranh từng cảnh.
- `tk/Audiobook/` là mã nguồn Java/XML của đồ án cũ, không phải bằng chứng app Compose đã được triển khai. Giữ nguồn tham khảo khi xây app mới; xác định đúng thư mục triển khai trước khi sửa mã.
- Người dùng đã chọn **KidoQuest**. Đọc `PLAN_KidoQuest.md` để lấy phạm vi/kiến trúc và `TASKS_KidoQuest.md` để theo dõi task. `tk/DeXuatDoAn.md` giữ khảo sát ban đầu và barem; plan mới là căn cứ triển khai hiện tại.
- Mã KidoQuest nằm ở `android/` và `backend/` tại root. Giữ `tk/Audiobook` làm nguồn tham khảo. Xem mục tình trạng triển khai trong `TASKS_KidoQuest.md` để phân biệt app mẫu, pilot và chức năng sản phẩm.
- File tiến độ ghi task/checklist và điều kiện hoàn thành, không chia lịch ngày/tuần. Người dùng đã chốt hai vai trò Android/trải nghiệm và backend/AI trong TASKS_KidoQuest.md; chưa gắn vai trò với tên cụ thể.

## Skill theo công việc

Các skill của workspace nằm trong `skill/`. Khi công việc khớp một dòng dưới đây, đọc `SKILL.md` tương ứng và chỉ mở tài liệu phụ liên quan; không nạp toàn bộ danh mục.

| Công việc | Skill cần đọc |
|---|---|
| Xây màn hình Kotlin/Compose, UI state, theme và kiểm tra giao diện | `skill/kido-compose-ui/SKILL.md` |
| Bố cục theo kích thước cửa sổ, giữ trạng thái khi xoay/resize | `skill/adaptive/SKILL.md` |
| System bars, bàn phím che ô nhập, padding/insets | `skill/edge-to-edge/SKILL.md` |
| Điều tra giật, recomposition, danh sách hoặc hiệu ứng chậm | `skill/jetpack-compose-performance/SKILL.md` |
| Quyền micro, manifest, luồng từ chối quyền hoặc rà soát IPC được yêu cầu | `skill/android-permissions-security/SKILL.md` |
| Phát truyện, Media3, điều khiển nền, tiếp tục nghe và bản tải | `skill/audiobook-playback/SKILL.md` |
| Express route, middleware, xác thực và xử lý lỗi API | `skill/nodejs-backend-patterns/SKILL.md` |
| Mongoose/MongoDB schema, quan hệ cảnh/nhánh, index và truy vấn | `skill/mongodb-schema-design/SKILL.md` |
| Gemini API/SDK, structured output hoặc thay đổi tích hợp model | `skill/gemini-api-dev/SKILL.md` |
| Phiên truyện phân nhánh, thử lựa chọn khác, hỏi đáp theo cảnh | `skill/interactive-story-state/SKILL.md` |
| Đánh giá prompt/model, chất lượng truyện và độ bám căn cứ | `skill/llm-evaluation/SKILL.md` |

## Cách áp dụng các skill upstream

- Yêu cầu người dùng và stack của dự án là căn cứ lựa chọn giải pháp. Ví dụ TypeScript trong skill Node.js không phải yêu cầu chuyển backend JavaScript sang TypeScript.
- Đối chiếu API với dependency đang dùng và tài liệu chính thức. Danh sách model/SDK hoặc API Compose trong bản skill đã ghim có thể thay đổi; không tự nâng đồng loạt dependency/model chỉ để khớp ví dụ.
- Kiểm tra prerequisites của skill trước khi dùng. Bộ `adaptive` giả định Navigation 3 và có cả desktop/foldable; nếu app chưa dùng nền đó, chọn phần tương thích hoặc tài liệu Android phù hợp, không tự chuyển hệ điều hướng hay mở rộng thiết bị hỗ trợ.
- Tận dụng thông tin từ mã nguồn/tài liệu trước khi hỏi lại. Skill MongoDB có luồng khảo sát production; với đồ án mới, có thể phân tích access pattern từ API và model hiện có, không cần mua Atlas tier hay cài MCP để bắt đầu.
- Chỉ thực hiện audit, migration, benchmark, cài công cụ hoặc thao tác cơ sở dữ liệu trong phạm vi công việc được yêu cầu. Một skill được tải về không tự mở rộng quyền thao tác.
- Với đánh giá truyện sáng tạo, ưu tiên nhất quán nhân vật, ảnh hưởng lựa chọn, căn cứ câu trả lời, độ trễ và lỗi. BLEU/ROUGE trong skill đánh giá là ví dụ, không phải thước đo mặc định cho mọi truyện.
- Cấu trúc/nguồn tải được ghi trong `skill/README.md` và `skill/sources.lock.json`. Đây là skill chỉ dẫn cho agent, không phải thư viện được đóng gói vào APK.
