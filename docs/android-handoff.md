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
| Cây hành trình — KQ-023 | Backend trả cảnh đã lưu; UI cây là prototype | Dựng cây từ `scenes`, dùng `parentSceneId` và `sourceChoiceId`. Mở cảnh cũ không sinh cảnh mới. |
| Hỏi đáp — KQ-025 | Backend đã lưu/đọc kết quả; UI sheet là prototype | Nối theo phiên/cảnh; hiện câu trả lời kèm trích dẫn hoặc trạng thái thiếu dữ kiện. |
| Retry — KQ-015 | Backend có API; Android chưa nối retry tác vụ sản phẩm | Phân biệt gửi lại do mất phản hồi và thử lại tác vụ đã lỗi. |
| Phát nền — KQ-021 | Media3 phát trong màn cảnh | Còn service/controller, audio focus, mini-player và kiểm thử khóa màn hình. |

## 3. Thứ tự nối đề xuất

1. **Thư viện và tiếp tục:** `GET /sessions`, rồi `GET /sessions/{sessionId}`. Tìm `session.progress.sceneId` trong `scenes`; tua đến `positionMs` khi audio `ready`. Không gọi `POST /sessions` khi mở phiên cũ. Ghi tuần tự qua `PATCH /sessions/{sessionId}/progress`; khi chuyển cảnh đặt vị trí `0`. Gặp `409 PROGRESS_CONFLICT` thì đọc lại chi tiết, không gửi snapshot cũ với revision mới. Làm luồng trong màn cảnh trước; kiểm thử lifecycle và phát nền trước khi đóng task. [Chi tiết](api.md#thư-viện-và-vị-trí-nghe).
2. **Retry:** Mất phản hồi POST thì gửi lại đúng URL/body/key. Tác vụ đã lỗi và `error.retryable: true` thì gửi `POST /operations/{operationId}/retry` với **key mới** và `attempt` của lần lỗi. Với audio, dùng ID `create_audio`, không dùng ID sinh text; theo dõi ID audio mới trả về. [Chi tiết](api.md#retry-tác-vụ-kq-015).
3. **Hỏi đáp:** Khi POST, lưu cả ID tác vụ lẫn ID cảnh đang xem. Lấy `result.questionId`, đọc chi tiết từ **cùng cảnh**, không gắn kết quả vào cảnh mới nếu người dùng đã chuyển. Mở lại sheet dùng GET lịch sử. [Chi tiết](api.md#hỏi-đáp-theo-cảnh-kq-016017).
4. **Tích hợp:** Thử nhánh khác không mất nhánh cũ; thử phiên 5 cảnh trên app, thoát/mở lại, mất mạng, đổi tài khoản, máy thật và phát nền. Các đường dẫn API trên dùng prefix `/api/v1`.

## 4. Bằng chứng và giới hạn

- **Backend:** MongoDB 8.0.38, 16 test đạt; 5 test live tắt mặc định. Gemini/Azure thật đạt phiên 3 và 5 cảnh: lưu/đọc vị trí `1200` ms, Range đúng byte, mở lại không tạo tác vụ mới. Gemini đạt 3/3 câu hỏi mẫu, chưa thay cho KQ-031. [Kiểm thử](../backend/README.md#kiểm-thử-bàn-giao-backend) · [Kết quả hỏi đáp](story-evaluation.md).
- **Android:** Demo 3 cảnh trên Pixel_8; build debug, lint, 7 unit test và 7 instrumentation test đạt ở lần demo. Chưa thử phiên 5 cảnh trên app, khôi phục sau khi thoát app hoặc chạy trên máy thật/LAN. Ảnh và log demo không có trong repo.
- **Chưa có trên API:** `GET /story-options`, tìm kiếm/thống kê hoàn thành toàn thư viện và duration MP3. Form dùng `forest`, `fantasy`, `galaxy`, mục tiêu `help`, độ sâu 3 hoặc 5. `isEnding` thuộc cảnh, không phải trạng thái hoàn thành toàn phiên. Media3 lấy duration để giới hạn vị trí tua.
- **Môi trường:** MP3 lưu trên ổ đĩa backend; giữ thư mục media cùng dữ liệu MongoDB để nghe lại. Debug hiện chỉ nhận `10.0.2.2` hoặc `127.0.0.1`; LAN/HTTPS và release từ xa cần bổ sung cấu hình. [Các cách kết nối dự kiến](../PLAN_KidoQuest.md#kết-nối-app-với-backend).

## 5. Điều kiện chốt tích hợp

- [ ] Đi đủ 5 cảnh, nghe MP3 và tới cảnh kết thúc. Lưu vị trí khác `0`, thoát rồi mở lại từ thư viện: đúng truyện, cảnh và vị trí, không phát sinh tác vụ AI/TTS.
- [ ] Mô phỏng hai màn hình lưu cùng revision: bản cũ nhận `409`, app đọc lại thay vì ghi đè. Ẩn phiên rồi mở bộ lọc đã ẩn; dữ liệu vẫn còn.
- [ ] Mất phản hồi POST: gửi lại cùng key không thêm lượt. Retry lỗi audio theo ID audio; chữ và lựa chọn không đổi. Mở lại lịch sử hỏi đáp không gọi Gemini; câu hỏi ngoài nhánh hiện thiếu dữ kiện.
- [ ] Sau khi cấu hình kết nối cho máy thật, thử lại qua Wi-Fi/LAN, kể cả đóng/mở app và khóa màn hình. Ghi thiết bị, cấu hình và kết quả vào checklist.
