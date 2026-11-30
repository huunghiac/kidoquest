# Bàn giao cho bạn Android

Nhánh gốc tích hợp: `kidoquest/backend-handoff`. [Hợp đồng API](api.md) ghi payload, status và mã lỗi. [Checklist](../TASKS_KidoQuest.md#tình-trạng-triển-khai) ghi task và bằng chứng.

## 1. Lấy mã và chạy thử

Nếu đã clone repo, đứng ở root và tạo nhánh làm việc từ bản bàn giao:

```powershell
git fetch origin
git switch -c kidoquest/android-integration origin/kidoquest/backend-handoff
```

Nếu nhánh làm việc đã có, chuyển về nhánh đó và tích hợp bản bàn giao theo quy trình Git nhóm; không tạo lại nhánh.

1. Chạy MongoDB và 9Router. Trong `backend/`, chạy `npm ci`. Tạo `.env` từ `.env.example` nếu chưa có, điền MongoDB, Gemini và Azure theo [hướng dẫn backend](../backend/README.md#cài-đặt-và-chạy-backend). Dùng model Gemini được router cung cấp; giá trị `antigravity` trong mẫu không phải alias đã kiểm chứng. Không đưa khóa vào APK hoặc Git.
2. Chạy `npm start`. Trên máy chạy backend, `Invoke-RestMethod http://127.0.0.1:3000/ready` phải trả `status: ready`. Lệnh này chỉ kiểm tra MongoDB, không kiểm tra Gemini/Azure. Nếu API truyện trả `503`, xem log và đợi dòng `MongoDB, auth and opening indexes ready.`
3. Mở `android/` trong Android Studio, cài SDK 37 nếu được yêu cầu, chọn build `debug` và chạy emulator. App gọi `http://10.0.2.2:3000`, trỏ về máy chạy emulator. Không dùng `localhost` trong emulator, không chạy `pilot:api` thay backend sản phẩm.
4. Đăng ký tài khoản thử của riêng mình. Tạo truyện **Rừng xanh – Giúp đỡ bạn bè – 3 cảnh**, chọn nhánh, phát/tạm dừng/tua. Ở cảnh cuối, về cảnh trước rồi chọn lại. Cảnh và MP3 phải được dùng lại. Đây là mở lại **trong cùng phiên**, chưa phải khôi phục sau khi thoát app.

## 2. Phần đã có và phần cần nối

| Phần | Hiện tại | Việc Android tiếp theo |
|---|---|---|
| Xác thực | Email/mật khẩu đã nối; demo đăng nhập thật | Kiểm thử signup, refresh, logout và đổi tài khoản. Google/Facebook là nút chờ, không chặn bàn giao. |
| Tạo, chọn nhánh, nghe | `CreateStoryActivity`, `PilotStoryViewModel` và `StoryAudioDataSource` dùng API sản phẩm khi đăng nhập, dù tên lớp còn chữ `Pilot` | Giữ Bearer token cho GET MP3 và byte range. Lỗi audio không làm mất chữ. |
| Tiếp tục nghe và thư viện — KQ-022/024 | Backend có API; thư viện Android còn dùng dữ liệu mẫu, mở thẻ vẫn vào màn tạo | Tải phiên theo tài khoản, mở theo `sessionId`, lưu và khôi phục cảnh/vị trí. |
| Cây hành trình — KQ-023 | `SavedJourneyScreen` đã dựng cây từ `parentSceneId` và `sourceChoiceId`; chưa có điểm mở trong luồng thật | Nối vào màn truyện qua `sessionId`/`sceneId`; [ranh giới callback](integration-checks.md#kq-023--ranh-giới-cây-hành-trình). Mở cảnh cũ không sinh lại. |
| Hỏi đáp — KQ-025 | Backend đã lưu/đọc kết quả; UI sheet là prototype | Nối theo phiên/cảnh; hiện câu trả lời kèm trích dẫn hoặc trạng thái thiếu dữ kiện. |
| Retry — KQ-015 | Backend có API; Android chưa nối retry tác vụ sản phẩm | Phân biệt gửi lại do mất phản hồi và thử lại tác vụ đã lỗi. |
| Phát nền — KQ-021 | Media3 phát trong màn cảnh | Còn service/controller, audio focus, mini-player và kiểm thử khóa màn hình. |

## 3. Thứ tự nối đề xuất

1. **Thư viện và tiếp tục:** `GET /sessions`, rồi `GET /sessions/{sessionId}`. Tìm `session.progress.sceneId` trong `scenes`; tua đến `positionMs` khi audio `ready`. Không gọi `POST /sessions` khi mở phiên cũ. Ghi tuần tự qua `PATCH /sessions/{sessionId}/progress`; khi chuyển cảnh đặt vị trí `0`. Gặp `409 PROGRESS_CONFLICT` thì đọc lại chi tiết, không gửi snapshot cũ với revision mới. Làm luồng trong màn cảnh trước; kiểm thử lifecycle và phát nền trước khi đóng task. [Chi tiết](api.md#thư-viện-và-vị-trí-nghe).
2. **Cây hành trình:** Sau khi mở được phiên theo ID, chốt điểm vào cây với bạn backend và nối hai callback. Kiểm nhánh khác không làm mất nhánh cũ và trần 15 cảnh chỉ chặn sinh mới. [Ranh giới callback](integration-checks.md#kq-023--ranh-giới-cây-hành-trình).
3. **Retry:** Mất phản hồi POST thì gửi lại đúng URL/body/key. Tác vụ đã lỗi và `error.retryable: true` thì gửi `POST /operations/{operationId}/retry` với **key mới** và `attempt` của lần lỗi. Với audio, dùng ID `create_audio`, không dùng ID sinh text; theo dõi ID audio mới trả về. [Chi tiết](api.md#retry-tác-vụ-kq-015).
4. **Hỏi đáp:** Khi POST, lưu cả `sessionId`, `sceneId` lẫn ID tác vụ. Lấy `result.questionId`, đọc chi tiết từ **cùng cảnh**, không gắn kết quả vào cảnh mới nếu người dùng đã chuyển. Mở lại sheet dùng GET lịch sử. Từ `answer-vi-v2`, `answer` trùng đoạn trích đầu; vẫn đọc được câu trả lời cũ. `insufficient_context` là kết quả hợp lệ, không bật retry. [Chi tiết](api.md#hỏi-đáp-theo-cảnh-kq-016017).
5. **Player và nghiệm thu:** Hoàn thiện phát nền, rồi kiểm phiên 5 cảnh, thoát/mở lại đúng cảnh/vị trí, mất mạng, đổi tài khoản và máy thật/LAN. Các đường dẫn API trên dùng prefix `/api/v1`. [Thứ tự ưu tiên và tiêu chí](../README.md#việc-bạn-android-làm-tiếp).

## 4. Bằng chứng và giới hạn

- **Backend:** MongoDB 8.0.38, 17 test đạt; 16 test live tắt mặc định trong bản cập nhật. Gemini/Azure thật đã chạy phiên 3 và 5 cảnh qua API. [Đánh giá Gemini v2](story-evaluation.md#kết-quả-đủ-10-ca-với-prompt-v2) ghi 10 ca/30 câu và lỗi an toàn còn mở; không phải kết quả kiểm thử Android.
- **Android:** Pixel_8 đã đi đủ 5 cảnh, phát/tua và mở lại cảnh kết thúc. Cảnh 2 cần retry qua API rồi phát lại. Build debug, lint, 9 unit test và 8 instrumentation test đạt. Chưa kiểm khôi phục cảnh/vị trí khi thoát hoặc chạy trên máy thật/LAN. [Bằng chứng](integration-checks.md#bằng-chứng-trên-bản-debug-pixel_8-api-37--30112026); ảnh/log không nằm trong repo.
- **Chưa có trên API:** `GET /story-options`, tìm kiếm/thống kê hoàn thành toàn thư viện và duration MP3. Form dùng `forest`, `fantasy`, `galaxy`, mục tiêu `help`, độ sâu 3 hoặc 5. `isEnding` thuộc cảnh, không phải trạng thái hoàn thành toàn phiên. Media3 lấy duration để giới hạn vị trí tua.
- **Môi trường:** MP3 lưu trên ổ đĩa backend; giữ thư mục media cùng dữ liệu MongoDB để nghe lại. Debug hiện chỉ nhận `10.0.2.2` hoặc `127.0.0.1`; LAN/HTTPS và release từ xa cần bổ sung cấu hình. [Các cách kết nối dự kiến](../PLAN_KidoQuest.md#kết-nối-app-với-backend).

## 5. Điều kiện chốt tích hợp

- [ ] Đi đủ 5 cảnh, nghe MP3 và tới cảnh kết thúc. Lưu vị trí khác `0`, thoát rồi mở lại từ thư viện: đúng truyện, cảnh và vị trí, không phát sinh tác vụ AI/TTS.
- [ ] Mô phỏng hai màn hình lưu cùng revision: bản cũ nhận `409`, app đọc lại thay vì ghi đè. Ẩn phiên rồi mở bộ lọc đã ẩn; dữ liệu vẫn còn.
- [ ] Mất phản hồi POST: gửi lại cùng key không thêm lượt. Retry lỗi audio theo ID audio; chữ và lựa chọn không đổi. Mở lại lịch sử hỏi đáp không gọi Gemini; câu hỏi ngoài nhánh hiện thiếu dữ kiện.
- [ ] Sau khi cấu hình kết nối cho máy thật, thử lại qua Wi-Fi/LAN, kể cả đóng/mở app và khóa màn hình. Ghi thiết bị, cấu hình và kết quả vào checklist.
