# KidoQuest

Ứng dụng Android nghe truyện tương tác bằng AI: chọn hành động, khám phá các nhánh và hỏi đáp dựa trên nội dung câu chuyện.

## Bàn giao cho bạn Android

**Bắt đầu:** Đọc [hướng dẫn tích hợp](docs/android-handoff.md), lấy nhánh [`kidoquest/backend-handoff`](https://github.com/huunghiac/kidoquest/tree/kidoquest/backend-handoff) và [chạy demo 3 cảnh](#demo-trong-android-studio). Bản gốc đã push tại `fa84aab` (cũng có trên `origin/main`). Nếu nhánh của bạn còn ở mốc này, cần đồng bộ bản cập nhật có `SavedJourneyScreen`, prompt v2 và checklist kiểm chứng trước khi nối các phần đó.

### Cần biết trước khi nối

- **Đã chạy trên Android:** Pixel_8 API 37 đi đủ 5 cảnh qua API sản phẩm, phát/tua MP3 và chọn lại cảnh cuối trong cùng phiên mà không sinh lại. Cảnh 2 phát được sau retry `TTS_FAILED` **qua API, chưa qua UI**. Đã kiểm đổi tài khoản và khôi phục đăng nhập; chưa kiểm khôi phục truyện/cảnh/vị trí. [Bằng chứng debug](docs/integration-checks.md#bằng-chứng-trên-bản-debug-pixel_8-api-37--30112026).
- **Backend có sẵn:** Xác thực, truyện 3/5 cảnh, MP3, thư viện/tiến độ, retry và hỏi đáp theo cảnh. Các đường dẫn API dùng prefix `/api/v1`; Media3 gửi Bearer token cho cả lượt đọc byte range. `GET /story-options` chưa có; giữ bộ lựa chọn trong form hiện tại. [Hợp đồng API](docs/api.md).
- **Cây hành trình:** `SavedJourneyScreen` đã có UI và test trong bản cập nhật, chưa nối vào luồng thật. Nút **Về cảnh trước** không thay cho cây. Bạn Android giữ thư viện, tiếp tục nghe và player; hai bên chốt điểm mở cây theo `sessionId`/`sceneId`.
- **AI tách khỏi tiến độ Android:** KQ-031 v2 đã chạy đủ 10 ca, 30/30 câu hỏi đạt. Lỗi an toàn `galaxy-3b` đã sửa và [kiểm riêng với v3](docs/story-evaluation.md#kiểm-lại-galaxy-3b-với-prompt-v3). Task vẫn mở vì chưa xác nhận chi phí và còn phụ thuộc KQ-030. Phần prompt và đánh giá do bạn backend/AI phụ trách.

### Việc bạn Android làm tiếp

1. **Thư viện và tiếp tục nghe — KQ-022/024.** Thay dữ liệu mẫu bằng `GET /sessions`; dùng `GET /sessions/{sessionId}` để mở đúng `progress.sceneId` và tua đến `positionMs` khi audio sẵn sàng. Hỗ trợ phân trang, trạng thái rỗng và ẩn/hiện phiên. Không gọi `POST /sessions` khi mở truyện đã lưu. Gửi `PATCH /sessions/{sessionId}/progress` tuần tự, đặt vị trí `0` khi chuyển cảnh; gặp `409 PROGRESS_CONFLICT`, đọc lại phiên thay vì ghi snapshot cũ với revision mới. Nối trong màn cảnh trước, nghiệm thu khôi phục sau khi kiểm lifecycle và player.
2. **Nối cây hành trình — KQ-023.** Dùng `scenes` từ chi tiết phiên và ID cảnh đang xem. `onOpenScene(sceneId)` mở cảnh/audio đã lưu; `onTryChoice(sceneId, choiceId)` dùng luồng chọn nhánh hiện có. Kiểm hai nhánh cùng còn, mở cảnh cũ không sinh chữ/MP3, đủ 15 cảnh chỉ chặn sinh mới. [Ranh giới callback](docs/integration-checks.md#kq-023--ranh-giới-cây-hành-trình).
3. **Nối retry và hỏi đáp — KQ-015/025.** Mất phản hồi POST thì gửi lại đúng URL/body/key. Chỉ hiện retry khi `retryable: true`; retry MP3 bằng ID `create_audio`, `attempt` hiện tại và key mới, rồi theo dõi ID mới. Hỏi đáp lưu theo ID phiên/cảnh gốc, không gắn kết quả sang cảnh vừa chuyển. Đọc lại lịch sử bằng GET; `insufficient_context` hiện “Truyện chưa nói điều này”, không coi là lỗi để retry.
4. **Hoàn thiện player và UI — KQ-021/026–028.** Một player owner với Media3 service/controller, mini-player, audio focus và phát khi khóa màn hình. Kiểm refresh/đổi tài khoản không lộ phiên cũ; kiểm chữ lớn, TalkBack, insets/bàn phím, back/rotation và trạng thái chờ/lỗi bằng Compose.
5. **Chạy nghiệm thu cùng bạn backend — KQ-030/032.** Đi đủ 5 cảnh, lưu vị trí khác `0`, thoát app và mở lại từ thư viện: đúng truyện/cảnh/vị trí, không sinh AI/TTS. Kiểm retry trên UI, mất mạng, restart backend, phát nền và máy thật/LAN sau khi cấu hình kết nối. Ghi thiết bị, build, kết quả và ca lỗi theo [checklist tích hợp](docs/integration-checks.md) trước khi chốt demo/APK.

[Bảng task](TASKS_KidoQuest.md) giữ phân công, phụ thuộc và điều kiện hoàn thành. Không đánh dấu task app xong chỉ vì API hoặc prototype đã chạy.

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
4. Ở cảnh cuối, bấm **Về cảnh trước**, chọn lại cùng hành động. Cảnh và MP3 đã lưu mở lại trong cùng phiên, không tạo tác vụ mới. Bước này không phải tính năng thư viện hay tiếp tục nghe sau khi thoát app. Sau khi nối các phần trên, chạy lại với **5 cảnh** theo checklist KQ-030; không dùng kết quả demo 3 cảnh để đánh dấu đạt khôi phục, retry trên UI hoặc phát nền.

[Hợp đồng API](docs/api.md) mô tả luồng sản phẩm và có dữ liệu mẫu cho Compose Preview.

Thư mục `tk/` chứa tài liệu và mã tham khảo cục bộ, được bỏ qua bởi Git. Các tài liệu này không nằm trong bản clone của repository KidoQuest.
