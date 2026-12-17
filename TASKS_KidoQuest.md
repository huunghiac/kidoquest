# Task triển khai KidoQuest

Nguồn phạm vi và quyết định kỹ thuật: [PLAN_KidoQuest.md](PLAN_KidoQuest.md). Quỹ đồ án 6 tuần, nhóm 2 người. Phân chia theo vai trò bên dưới; không gán lịch hoặc tên cụ thể trong bảng này.

P0: cần hoàn thành để nghiệm thu bản lõi. P1: nâng cấp tùy chọn sau khi bản lõi đạt G4. ID là mã task; task chỉ được đánh dấu xong khi có đầu ra và bằng chứng phù hợp. Dấu `—` ở phụ thuộc nghĩa là có thể bắt đầu theo quyết định đã chốt.

Đã rà lại theo quy trình Android Studio. Đọc mục “Quy trình làm việc trong Android Studio” trong plan và [hướng dẫn UI/assets](docs/UI_ASSETS.md). Dùng Compose Preview cho prototype; không bắt buộc Figma hoặc tự vẽ minh họa. Các task triển khai vẫn chưa hoàn thành chỉ vì đã rà soát kế hoạch.

## Phân chia đã thống nhất

| Vai trò | Phạm vi phụ trách chính | Task chính |
|---|---|---|
| Bạn 1 — Android và trải nghiệm | Kotlin/Compose, bố cục và assets, kết nối API trên app, Media3, thư viện và các trạng thái giao diện | KQ-001, KQ-007 đến KQ-009, KQ-019 đến KQ-028 |
| Bạn 2 — Backend và AI | Node.js/Express, MongoDB, xác thực, API, Gemini/TTS, lưu truyện phân nhánh và đánh giá AI | KQ-002 đến KQ-005, KQ-010 đến KQ-018, KQ-029 |
| Hai bạn phối hợp | Chốt hợp đồng API, chạy luồng app–server–AI/TTS, kiểm thử tích hợp, báo cáo và demo | KQ-004, KQ-006, KQ-030 đến KQ-035, KQ-040 |

KQ-004: bạn backend quyết định hợp đồng API, bạn Android dùng hợp đồng để triển khai và phản hồi vướng mắc tích hợp. Các task P1 KQ-036 đến KQ-039 chỉ phân công khi nhóm chọn thực hiện sau mốc G4. Có thể điều chỉnh việc kiểm thử, nội dung mẫu hoặc báo cáo nếu một phần bị quá tải. Vai trò Bạn 1/Bạn 2 chưa gắn với tên cụ thể.

## Tình trạng triển khai

| Trạng thái | Task | Kết quả hiện có hoặc việc còn thiếu |
|---|---|---|
| Đã xong | KQ-000, KQ-002, KQ-003, KQ-005, KQ-007–KQ-014 | Express/MongoDB, xác thực, pilot AI/TTS, luồng API tạo cảnh/chọn nhánh/tải MP3 và nền giao diện Compose đã kiểm chứng. |
| Hoàn thành phần E | KQ-019–KQ-028 | Tích hợp và UI Android đã kiểm chứng trên Pixel_8, gồm phát khi khóa màn hình, audio focus, khôi phục tiến độ, phân trang và ẩn/hiện phiên. |
| Đang làm | KQ-001, KQ-006 | App mẫu và pilot đã chạy trên Pixel_8; còn Preview tổng thể (KQ-001), máy thật và LAN. |
| Hoàn thành phía backend | KQ-015–KQ-018, KQ-029 | API thư viện/tiến độ, retry và hỏi đáp đã kiểm tra bằng MongoDB 8.0.38 và smoke test live. Không đồng nghĩa Android đã nối. |
| Đã tích hợp bản lõi | KQ-004 | Android dùng API đã chốt cho truyện, hỏi đáp, retry và tiến độ. Form dùng lựa chọn có sẵn; `GET /story-options` không làm trong bản lõi. |
| Đạt trên giả lập | KQ-030 | [Ca mất kết nối và phục hồi](docs/integration-checks.md#kq-030--mất-kết-nối-và-phục-hồi-trên-pixel_8): chọn nhánh không trùng, retry audio từ UI, mở lại đúng cảnh/vị trí sau force-stop và restart backend. |
| Chưa kiểm chứng toàn sản phẩm | KQ-032–KQ-035, KQ-040 | Hoãn máy thật/LAN và nghiệm thu bàn giao. Luồng AI/TTS 5 cảnh đã kiểm trên Pixel_8; chưa kiểm trên máy thật hoặc máy thành viên còn lại. |
| Đã xong | KQ-031 | [Lượt v3 qua alias `gemini`](docs/story-evaluation.md#đánh-giá-v3-qua-alias-gemini--0708122026): 10/10 phiên hoàn tất sau lượt bổ sung `forest-3b`, 30/30 câu đạt rubric. Pixel_8 đạt 21/21 test sau đổi timeout. Ghi độ trễ, số request, token Gemini và ký tự Azure trước SSML. |
| Tùy chọn, chưa chọn | KQ-036 đến KQ-039 | Xem xét sau mốc G4. |

Điểm bắt đầu cho bạn Android: [hướng dẫn chạy trong Android Studio](README.md#demo-trong-android-studio). Phần E đã hoàn tất trên emulator; kiểm tra máy thật/LAN và các điều kiện nghiệm thu tại Phần F trước khi chốt bàn giao.

## A. Dựng nền và kiểm tra tính khả thi — P0

- [x] **KQ-000 — Ghi nhận lựa chọn sản phẩm và nền tảng.** KidoQuest, Kotlin/Compose, backend Node.js/MongoDB, quỹ 6 tuần; kế hoạch theo task. Bằng chứng: lựa chọn của người dùng và plan trong workspace.

| Xong | ID | Task | Phụ thuộc | Đầu ra/tiêu chí hoàn thành |
|---|---|---|---|---|
| [ ] | KQ-001 | Tạo project Android Studio Empty Activity tại `android/` | KQ-000 | Một module app Kotlin/Compose, wrapper và bộ Kotlin/Compose/AGP/JDK tương thích; Sync, Preview, build và Run trên thiết bị; không dùng template Views/XML |
| [x] | KQ-002 | Khởi tạo backend KidoQuest tại `backend/` | KQ-000 | Express/MongoDB test chạy được; health, env mẫu và lệnh cài/chạy bằng Terminal riêng; phần lấy từ repo cũ có ghi nguồn |
| [x] | KQ-003 | Thử Gemini, TTS và media storage bằng tài khoản nhóm | KQ-002 | Text và audio thật; ghi model/voice, latency, quota và cách theo dõi số request, token Gemini và ký tự TTS; không cần công bố secret |
| [x] | KQ-004 | Viết hợp đồng API và schema request/response | KQ-002 | `docs/api.md`, operation/lỗi/idempotency, retry chủ động và đọc lại hỏi đáp; phân biệt request lặp với lần thử lại; thống nhất giới hạn phiên |
| [x] | KQ-005 | Xây xác thực tối thiểu | KQ-002, KQ-004 | Signup/signin/refresh/logout; password hash, hết hạn/revoke phiên và test; không gửi mật khẩu qua email |
| [ ] | KQ-006 | Chạy luồng thử AI → TTS → điện thoại | KQ-001, KQ-003, KQ-004 | Base URL cấu hình được cho emulator/USB/LAN; Internet permission và HTTP debug đúng; text/audio thật phát được, phân biệt pilot với phiên hoàn chỉnh |

### Ghi nhận backend

- **KQ-002:** [hướng dẫn chạy](backend/README.md), Express/Mongoose, file env mẫu và lockfile. Hai test đã qua. Server thật trả 200 ở `/health`; `/ready` trả 503 khi chưa cấu hình database và 200 sau khi ping MongoDB 8.0 qua Docker. Mã bootstrap viết mới.
- **KQ-003:** Pilot AI → TTS → lưu và phục vụ MP3 qua HTTP cục bộ đã đạt. Người dùng chạy `gemini-3.8-flash-n` (16.974 ms) và `vi-VN-HoaiMyNeural` (2.186 ms, 155.376 byte). Kiểm tra URL trả 200 và trùng file gốc, yêu cầu Range trả 206. [Hướng dẫn phát thử, hạn mức và cách theo dõi usage](backend/README.md#kq-003--kết-quả-pilot). Lưu trữ media cloud theo từng cảnh tiếp tục ở KQ-014; phát trên Android tiếp tục ở KQ-006.
- **KQ-004, đã duyệt luồng tạo cảnh đầu:** [hợp đồng API](docs/api.md#luồng-tạo-cảnh-đầu-đã-duyệt) và [JSON mẫu cho Compose Preview](docs/fixtures/story-session.json). Form gửi tên và chủ đề, mặc định giúp đỡ và 3 cảnh. App hiện chữ trong lúc TTS tạo MP3. Hợp đồng hiện bao gồm chọn nhánh, audio, tiến độ, retry và hỏi đáp. Không triển khai `GET /story-options` trong bản lõi.

- **KQ-006:** APK debug và unit test đã qua. Trên Pixel_8, đã mở app từ màn chào mừng, đi qua form đăng nhập thử, tạo cảnh Rừng và phát MP3 do Azure Speech tạo trực tiếp. Log Android xác nhận Media3 bắt đầu phát. Ảnh cục bộ tại `android/build/reports/pilot-demo/`. Thiết bị thật và LAN chưa kiểm chứng.

- **KQ-005:** Signup, signin, refresh và logout đã chạy với MongoDB 8.0. Kiểm thử đăng ký đồng thời trùng email, sai mật khẩu, hết hạn, refresh đồng thời và thu hồi phiên đều qua. Android còn nối form theo KQ-026. Xem [API xác thực](docs/api.md#xác-thực-đã-triển-khai-kq-005).

### Ghi nhận kiểm tra project Android

Bản Android sau khi hợp nhất Compose đã build APK và chạy unit test thành công. Đã sửa hai lỗi thiếu `includeSubdomains` trong cấu hình HTTP debug. Lint chạy lại với 0 lỗi, 77 cảnh báo và 2 gợi ý. Báo cáo cục bộ ở `android/app/build/reports/lint-results-debug.html`.

Đã mở project trong Android Studio và xác nhận Sync thành công sau khi sửa. Build APK, unit test (1 test) và lint đã chạy thành công; lint còn 11 cảnh báo, không có lỗi. APK đã cài và mở trên Pixel_8, hiển thị Hello Android!, không có crash từ tiến trình app trong lần thử.

Đã khôi phục SDK 36.1 thiếu tệp và chỉnh compileSdk lên 37 theo yêu cầu thư viện; giữ minSdk 24, targetSdk 36. Đường dẫn hiện dùng subject nên đã bỏ overridePathCheck. Bằng chứng cục bộ ở android/build/reports/verification/ và android/app/build/. Chưa kiểm tra riêng Compose Preview hoặc chạy trên điện thoại thật; giữ KQ-001 chưa đánh dấu hoàn thành toàn bộ.

## B. Thiết kế trải nghiệm — P0

| Xong | ID | Task | Phụ thuộc | Đầu ra/tiêu chí hoàn thành |
|---|---|---|---|---|
| [x] | KQ-007 | Phác luồng và khối bố cục toàn bộ hành trình | KQ-000 | Danh sách màn hình/sơ đồ và bố cục đơn giản có back, tiếp tục, hỏi đáp, thử nhánh khác/lỗi; không yêu cầu kỹ năng vẽ hoặc Figma |
| [x] | KQ-008 | Chốt theme Material 3 và chọn bộ ảnh có sẵn | KQ-007 | Một theme/icon style, font tiếng Việt, ba bìa/chủ đề và tối đa một ảnh bổ sung; ghi nguồn/attribution; kiểm tra tương phản; không cần tranh riêng cho từng cảnh |
| [x] | KQ-009 | Dựng prototype Compose Preview với nội dung thật | KQ-001, KQ-004, KQ-008 | State mẫu cho cảnh dài, lựa chọn, loading/lỗi text/TTS; không gọi AI/API trong Preview; quan sát và chỉnh trước khi tích hợp; lưu ảnh chụp làm bằng chứng theo `docs/UI_ASSETS.md` |

### Ghi nhận thiết kế trải nghiệm

- **KQ-007:** Đã lập [tài liệu luồng và khối bố cục](docs/ui-flow.md) cho 8 màn hình/sheet P0 (`S1`–`S8`), sơ đồ Mermaid toàn bộ hành trình (gồm back an toàn, tiếp tục phiên, hỏi "Vì sao?", thử nhánh khác, đường lỗi/retry và chạm trần 15 cảnh) cùng wireframe theo khối và trạng thái cho từng màn hình.
- **KQ-008:** Đã chốt theme Material 3 trong `android/app/src/main/java/com/example/kidoquest/theme/` (`Color.kt`, `Type.kt`, `Theme.kt`) và ghi chuẩn tại [hướng dẫn UI/assets](docs/UI_ASSETS.md). Sửa cặp màu nút hành động từ `#7DA68A`/`#50A873` (`2.73:1`–`2.92:1`) sang `KidoGreen` (`#2E6F4E`, `6.00:1` với chữ trắng), chuẩn hóa `KidoShapes`, typography tiếng Việt, bộ icon vector (`ic_nav_library.xml`, `ic_pause.xml`, `ic_replay_10.xml`, `ic_question_bubble.xml` cùng `material-icons-core`) và `StoryCoverCard`/`KidoBottomNavBar` trong `StoryComponents.kt`. Chốt 3 bìa chủ đề (`forest`, `fantasy`, `galaxy`) + 1 ảnh bổ sung (`cover_turtle_journey.png`) kèm ghi nhận nguồn nội bộ repo (`0f32721`). `ThemeContrastTest` và `ExampleUnitTest` (3/3 test) đã qua.
- **KQ-009 (hoàn thành):** Prototype Compose không gọi mạng trong `StoryFlowPrototypeScreens.kt` gồm cảnh dài nhiều đoạn, lựa chọn, trạng thái gửi/loading/lỗi/retry text và audio, kết thúc nhánh, chạm trần 15 cảnh, sheet Hỏi "Vì sao?" đủ 4 trạng thái, cây hành trình, font `1.5x` và màn `320x640dp`; có preview tìm kiếm rỗng trên `LibraryScreen.kt` và bộ UI test `StoryPrototypeUiTest.kt`. Đã mở Android Studio, quan sát 11 Compose Preview trước lần chỉnh này; hiện có thêm Preview hành trình chạm trần mặc định và biến thể chữ lớn `1.5x`. Màn `JourneyTreeScreen` được làm đồng bộ với trang chủ/màn truyện: bìa chủ đề từ asset sẵn có, nền kem, điểm nhấn xanh KidoGreen, phân cấp lựa chọn theo thẻ và nút về trang chủ cùng màu. `connectedDebugAndroidTest` trên Pixel_6a API 36 trước lần chỉnh UI này đạt **5/5 test, 0 lỗi** (4 UI test và 1 instrumentation test). Báo cáo: `android/app/build/reports/androidTests/connected/debug/index.html`. Unit test trước đó đạt 3/3. Ảnh Preview: `android/build/reports/KQ009-journey-preview.png` (hành trình thường), `android/build/reports/KQ009-journey-cap.png` (chạm giới hạn), `android/build/reports/KQ009-journey-cap-large-font.png` (chạm giới hạn, chữ lớn).

## C. Dữ liệu, sinh truyện và audio — P0

| Xong | ID | Task | Phụ thuộc | Đầu ra/tiêu chí hoàn thành |
|---|---|---|---|---|
| [x] | KQ-010 | Xây model và index cho phiên/cảnh/operation/câu hỏi | KQ-004 | `docs/data-model.md`, schema và test DB riêng; root/child không trùng; truy vấn theo owner đúng |
| [x] | KQ-011 | Tạo phiên và cảnh đầu bằng operation | KQ-003, KQ-005, KQ-010 | POST tạo phiên, trạng thái job, output kiểm tra schema; lưu cảnh đầu và đọc lại được |
| [x] | KQ-012 | Sinh cảnh con theo lựa chọn và tái sử dụng nhánh | KQ-011 | Lựa chọn hợp lệ mới tạo; bấm lại đọc kết quả cũ; gửi lặp/đồng thời không lưu hai cảnh con cho cùng lựa chọn; retry chủ động thuộc KQ-015 |
| [x] | KQ-013 | Áp giới hạn và kết thúc phiên theo đường đi | KQ-012 | Kiểm chứng 3 cảnh trước rồi 5 cảnh; leaf không có choices; chạm cap chỉ chặn sinh mới, vẫn xem/nghe nhánh cũ |
| [x] | KQ-014 | Tạo/lưu audio riêng cho từng cảnh | KQ-003, KQ-011 | Audio URL/metadata gắn đúng text/voice; retry TTS không sinh lại text; cảnh đã có audio không gọi lặp |
| [x] | KQ-015 | Hoàn thiện lỗi và khôi phục operation | KQ-012, KQ-014 | Endpoint retry kiểm tra owner/trạng thái/attempt; request lặp không tự chạy lại; timeout/restart/upload lỗi giữ phần đã lưu, không retry vô hạn |

KQ-010: [Mô hình dữ liệu](docs/data-model.md) và kiểm thử MongoDB 8.0 đã qua. Kiểm tra unique index cảnh gốc, hai request tạo trùng một nhánh, idempotency key và truy vấn theo owner. API sử dụng model ở các task tiếp theo.

KQ-011: [API tạo cảnh đầu](docs/api.md#trạng-thái-triển-khai-kq-011) đã chạy với MongoDB 8.0 và Gemini qua 9Router. Năm bài test backend qua; kiểm tra gửi lặp, xung đột key, đọc lại dữ liệu và quyền theo tài khoản. Audio theo cảnh thuộc KQ-014.

KQ-012: [Hợp đồng chọn nhánh](docs/api.md#chọn-nhánh-đã-triển-khai-kq-012) đã chốt. Suite backend với MongoDB 8.0.38: 8 test đạt, 1 test live bỏ qua theo mặc định. Đã kiểm tra gửi đồng thời cùng/khác key chỉ gọi generator một lần cho cùng lựa chọn, chọn lại đọc cảnh cũ, lựa chọn khác giữ nguyên nhánh cũ, không dùng ngữ cảnh nhánh anh em, quyền theo tài khoản và không chạy lại tác vụ lỗi. Test live riêng với cảnh gốc fixture và model `gemini-3.8-flash-n` qua 9Router đạt: 17,444 giây từ POST đến đọc cảnh con. Cảnh con thể hiện đúng lựa chọn nhờ Bác Gấu dời cành cây. Android đã nối API trong màn cảnh (KQ-020); cây hành trình KQ-023 chưa triển khai; backend đã có retry KQ-015. [Cách chạy test](backend/README.md#kiểm-thử-chọn-nhánh-kq-012).

KQ-013: [Kiểm thử toàn luồng API](backend/README.md#kiểm-thử-toàn-luồng-api-kq-013) đạt trên MongoDB 8.0.38. 9Router trả model `gemini-3.8-flash-n`; Azure dùng `vi-VN-HoaiMyNeural`. Phiên 3 cảnh mất 78,3 giây, phiên 5 cảnh mất 104,9 giây, tính từ POST tạo phiên tới khi kiểm tra mở lại xong. Cả 8 MP3 giải mã được bằng `ffmpeg`, HTTP Range trả đúng byte. Cảnh cuối không có lựa chọn và POST chọn tiếp trả `409 SCENE_ENDED`. Đã đối chiếu nội dung 6 cảnh con với lựa chọn trước đó; các hành động được thực hiện trong cảnh kế và tình huống được giải quyết ở cảnh cuối. Mở lại giữ ID/text/byte MP3, không tạo job hay gọi thêm Gemini/Azure. Fixture chạm trần 15 cảnh vẫn mở và tải được audio cũ; suite mặc định 12 đạt, 4 test live bỏ qua. Không kiểm thử Media3 trong gói này.

KQ-014: [API MP3 theo cảnh](docs/api.md#audio-theo-cảnh-kq-014) đã kiểm tra trên MongoDB 8.0.38. Fixture kiểm tra text có trước TTS, đọc MP3/Range đúng cảnh và đúng chủ sở hữu, mở lại sau restart, retry audio không sinh text và dùng lại file đã lưu. Test Azure Speech thật với text fixture trả 24.336 byte MP3 qua API sản phẩm. MP3 lưu tại backend; còn tích hợp Bearer token khi phát trên Android.

Giọng mặc định KQ-014 đã đổi sang Harper `audiobook` cho audio mới, không đổi MP3 đã lưu. [Bằng chứng Azure live](docs/integration-checks.md#đổi-giọng-mặc-định-sang-harper-audiobook--10122026). KQ-038 vẫn mở vì chưa có tính năng chọn giọng trên app.

## D. Hỏi đáp và đánh giá AI — P0

| Xong | ID | Task | Phụ thuộc | Đầu ra/tiêu chí hoàn thành |
|---|---|---|---|---|
| [x] | KQ-016 | Xây API hỏi “Vì sao?” theo đường đi hiện tại | KQ-005, KQ-012 | Server tải ancestor path; câu trả lời chỉ nhận ngữ cảnh được phép; không nhận cây tùy ý từ client |
| [x] | KQ-017 | Kiểm tra evidence và phản hồi thiếu thông tin | KQ-016 | ID/câu trích hợp lệ; ngoài truyện/nhánh khác không thành căn cứ; đọc lại lịch sử câu trả lời không gọi AI |
| [x] | KQ-018 | Tạo bộ đánh giá prompt và rubric | KQ-013, KQ-017 | Input cố định, tiêu chí nhất quán/ảnh hưởng lựa chọn/căn cứ; lưu model/prompt version; tách mock và live |

- **KQ-015:** [API retry](docs/api.md#retry-tác-vụ-kq-015) đã qua test MongoDB: đúng owner/attempt, gửi lặp và đồng thời, giới hạn lượt, khôi phục chữ khi lease hết hạn, và dùng lại file MP3 hoàn chỉnh khi metadata audio lỗi.
- **KQ-016–018:** [Rubric và smoke test](docs/story-evaluation.md). API hỏi đáp lưu kết quả, loại trích dẫn sai hoặc ngoài nhánh và đọc lại không gọi AI. Gemini thật đạt ba ca mẫu. [Lượt KQ-031](docs/story-evaluation.md#kết-quả-10-phiên--30112026) ghi lỗi còn mở ở mẫu rộng hơn.

## E. Tích hợp ứng dụng và hoàn thiện UI — P0

| Xong | ID | Task | Phụ thuộc | Đầu ra/tiêu chí hoàn thành |
|---|---|---|---|---|
| [x] | KQ-019 | Màn thiết lập và tạo phiên | KQ-005, KQ-009, KQ-011 | Compose/ViewModel gọi API thật, hiển thị text/audio đang tạo, chặn gửi trùng và đọc lại operation |
| [x] | KQ-020 | Màn cảnh truyện và lựa chọn | KQ-012, KQ-013, KQ-019 | Đúng text/nhánh, tiến độ và hai lựa chọn; xử lý ending/lỗi; recomposition không tạo cảnh mới |
| [x] | KQ-021 | Media3 service/controller và mini-player | KQ-014, KQ-019 | Một player owner; phát/dừng/seek/tốc độ, chuyển màn, khóa màn hình và audio focus đúng |
| [x] | KQ-022 | Lưu và khôi phục tiến độ nghe | KQ-020, KQ-021 | Thoát/mở lại đúng cảnh và vị trí; revision cũ không ghi đè chuyển cảnh; nghe lại không gọi AI/TTS |
| [x] | KQ-023 | Danh sách hành trình phân nhánh và thử lựa chọn khác | KQ-012, KQ-020 | Compose LazyColumn phân cấp chỉ hiện nhánh đã sinh, đánh dấu đường xem; không cần Canvas/graph engine; thử lại không sửa nhánh trước hoặc lẫn audio |
| [x] | KQ-024 | Trang chủ và thư viện phiên | KQ-005, KQ-022 | Danh sách theo tài khoản, phân trang/empty state, tiếp tục và ẩn/hiện phiên; một số phiên mẫu hợp lệ |
| [x] | KQ-025 | Sheet hỏi đáp theo cảnh | KQ-017, KQ-020 | Gửi câu hỏi, theo dõi operation, hiện answer/evidence hoặc thiếu dữ kiện; đổi cảnh không gắn nhầm câu trả lời |
| [x] | KQ-026 | Màn xác thực và tài khoản tối thiểu | KQ-005, KQ-009 | Form/lỗi hợp lệ, restore auth, refresh hết hạn và logout; nội dung riêng không hiện sau đổi tài khoản |
| [x] | KQ-027 | Kiểm tra accessibility, insets và state | KQ-020, KQ-023, KQ-024, KQ-025, KQ-026 | Chữ lớn, tiếng Việt dài, TalkBack, mục tiêu chạm, bàn phím, back và rotation dùng được |
| [x] | KQ-028 | Hoàn thiện hình ảnh và chuyển trạng thái | KQ-021, KQ-027 | Minh họa/theme thống nhất, chuyển cảnh/press/loading rõ; quan sát ảnh các màn hình; không dùng hiệu ứng che độ trễ |
| [ ] | KQ-041 | Tích hợp đăng nhập Google và Facebook | KQ-026 | Android lấy token từ SDK chính thức; backend xác minh token rồi cấp session KidoQuest; xử lý liên kết/xung đột email; cấu hình OAuth riêng và kiểm thử trên Pixel_8 |
| [ ] | KQ-042 | Popup sau cảnh, hỏi bằng micro và đọc câu trả lời | KQ-014, KQ-020, KQ-025 | Đã nối Compose, `SpeechRecognizer` và tác vụ Harper riêng; kiểm thử nhận dạng `vi-VN` bằng giọng thật, từ chối quyền và mất mạng trước khi nghiệm thu |

### Ghi nhận phần E — bổ sung tích hợp Android

- **KQ-019:** Tạo phiên Compose đã gọi API thật, giữ Idempotency-Key, theo dõi operation và chặn `create`/`choose` khi đang xử lý.
- **KQ-020:** Màn cảnh giữ scene ID, hai lựa chọn, cảnh kết thúc, lỗi text/audio và `openParent`; recomposition không gửi lại API lựa chọn.
- **KQ-021:** Một ExoPlayer trong `MediaSessionService`, dùng chung giữa màn cảnh, mini-player và điều khiển hệ thống. Khi cảnh mới chưa có audio, app dừng và bỏ audio cảnh trước. Với WAV fixture qua API xác thực và MongoDB, Pixel_8 vẫn phát khi tắt màn hình và khi Keyguard đang hiển thị. Lệnh pause qua media session hoạt động khi đang khóa.
- **KQ-022:** Service tuần tự hóa ghi tiến độ, ràng buộc bản ghi theo tài khoản và kiểm tra revision. Mở lại dùng cùng dữ liệu phiên để xác định cảnh/vị trí. Trên Pixel_8, dừng tiến trình rồi mở lại từ thư viện khôi phục cảnh 2 tại 7.770 ms. Sau khi mở lại và đi tới cảnh kết đã lưu, backend vẫn có 4 cảnh và 0 tác vụ sinh nội dung cho phiên thử.
- **KQ-023:** `SavedJourneyScreen` đã được mở từ màn cảnh, chỉ đọc cây scene đã lưu; mở cảnh cũ không tạo tác vụ và callback thử nhánh gọi API/Idempotency hiện có.
- **KQ-024:** Thư viện tải theo `nextCursor` và bộ lọc hiện/ẩn của API, có thao tác hiện lại và tải lại khi lỗi. Trang chủ lấy phiên gần nhất của tài khoản và mở trực tiếp theo `sessionId`. Các bìa mẫu ở mục khám phá mở thiết lập hành trình mới.
- **KQ-025:** Sheet hỏi đáp Compose gửi `POST questions`, theo dõi operation, đọc câu trả lời/trích dẫn và lịch sử theo cảnh. Đã kiểm Gemini thật trên Pixel_8; câu **Vì sao?** có hai đoạn trích nguyên văn từ truyện.
- **KQ-026:** Form đăng nhập/đăng ký, restore session sau force-stop, refresh 401, logout và account isolation đã được kiểm thử bằng unit test và luồng UI trên Pixel_8; signup, logout, tạo tài khoản khác và mở lại app đều hoạt động. Unit test xác nhận request/progress không dùng token hoặc snapshot tài khoản khác; kiểm tra API trước đó xác nhận tài khoản khác không đọc được phiên cũ.
- **KQ-041:** Luồng SDK, xác minh backend, cấp session và test đã được nối; task còn mở đến khi điền Google/Facebook app credentials ở môi trường riêng và xác nhận đăng nhập thật trên Pixel_8. Facebook App Secret chỉ đặt trong `backend/.env`, không đưa vào APK.
- **KQ-027:** Đã rà và áp dụng edge-to-edge/insets, `adjustResize`, cuộn màn hình có nhập liệu, trạng thái loading/lỗi và nhãn TalkBack cho điều khiển player/seek; font theo `sp`, nội dung truyện cuộn được. Trên Pixel_8 đã thử fontScale 1.5 ở 320x640dp, bật TalkBack và kiểm tra nhãn, nhập liệu/Back, cùng xoay form và xác nhận nickname được giữ.
- **KQ-028:** Dùng bộ minh họa đã chốt trong [UI_ASSETS.md](docs/UI_ASSETS.md). Cảnh, giọng đọc và lựa chọn cùng cuộn, điều khiển có thể xuống dòng và trạng thái đang mở cảnh nằm gần nút chọn. Đã quan sát các trạng thái sẵn sàng, đệm audio và cảnh kết có lỗi giọng đọc trên Pixel_8, cùng trình phát ở 320 × 640 dp với chữ 150%.
- Bằng chứng build trên bản debug: `assembleDebug`, `testDebugUnitTest` (15 test), `lintDebug` (0 lỗi) và `connectedDebugAndroidTest` (21 test đạt trên Pixel_8 API 37), gồm audio focus, kết nối lại controller và xung đột revision. Xem [log kiểm thử tích hợp](docs/integration-checks.md#thử-lại-demo-trên-pixel_8--07122026).

### Ghi nhận demo API sản phẩm và giới hạn kiểm thử

- **KQ-026 (đã kiểm tra):** `BuildConfig.API_URL`, `AuthSessionStore` và `AuthRepository` đã nối với các màn đăng nhập/đăng ký/hồ sơ/trang chủ/thư viện; có restore, refresh có mutex, logout thu hồi server/xóa local và lỗi hiển thị. Trên Pixel_8 đã đăng ký, đăng nhập, đăng xuất, đổi sang tài khoản khác và xác nhận profile mới; force-stop/mở lại app giữ đúng session. Unit test bao phủ refresh 401, logout khi access token hết hạn/server lỗi và ngăn request bằng token tài khoản khác.
- **KQ-019/KQ-020 (demo API sản phẩm trước đó):** Android gọi `POST /api/v1/sessions` và API chọn nhánh bằng ID thật với Bearer token, `Idempotency-Key`; theo dõi operation rồi đọc đúng `sceneId`. Khóa nút trong lúc mở cảnh, ẩn lựa chọn ở cảnh cuối. **Về cảnh trước** đọc cảnh cha và cho chọn lại. Bằng chứng demo 3 cảnh bên dưới là lượt kiểm thử cũ; kiểm tra Phần E mới nhất được ghi riêng phía trên.
- **KQ-021/KQ-022:** Bằng chứng tích hợp trên Pixel_8 dùng audio fixture phục vụ qua endpoint thật, cùng mã xác thực và byte range dùng cho MP3 sản phẩm. Xem [kiểm thử tích hợp](docs/integration-checks.md#kq-021kq-022kq-024kq-028--kiểm-thử-phần-e-trên-pixel_8).
- **Bằng chứng demo Pixel_8:** Phiên **Rừng xanh – Giúp đỡ bạn bè – 3 cảnh** qua API sản phẩm `http://10.0.2.2:3000`, MongoDB 8.0.38, Gemini `gemini-3.8-flash-n` qua 9Router và Azure `vi-VN-HoaiMyNeural`. Cả 3 MP3 phát được; đã kiểm tra tạm dừng, tua, cảnh cuối không có lựa chọn. Chọn lại cảnh 3 trả đúng nội dung/MP3 đã lưu; MongoDB vẫn có 3 cảnh và 6 tác vụ (3 chữ, 3 audio), không có tác vụ mới. API MP3 trả `401` khi thiếu token, `206` cho Range với byte khớp file gốc; sau chọn lại, nội dung cảnh và MP3 khớp từng byte. Chọn tiếp từ cảnh cuối trả `409 SCENE_ENDED`. `assembleDebug`, `lintDebug`, 7 unit test và 7 instrumentation test trên Pixel_8 đạt. Ảnh và log cục bộ trong `android/build/reports/product-demo/` (không commit, có thể mất khi clean).
- **Phạm vi kiểm chứng:** `/ready` chỉ xác nhận MongoDB sẵn sàng. Lượt fixture kiểm lỗi và phục hồi; lượt Gemini/Azure thật kiểm sinh truyện, hỏi đáp, MP3 và mở lại không gọi lại dịch vụ. Xem [bằng chứng Gemini và Azure trên Pixel_8](docs/integration-checks.md#gemini-và-azure-thật-trên-pixel_8--07122026). Chưa kiểm tra điện thoại thật hoặc LAN.

## F. Kiểm chứng và bàn giao — P0

| Xong | ID | Task | Phụ thuộc | Đầu ra/tiêu chí hoàn thành |
|---|---|---|---|---|
| [x] | KQ-029 | Test quyền dữ liệu, đồng thời và idempotency | KQ-015, KQ-017 | Test lựa chọn lạ, tài khoản khác, request trùng/khác payload, retry đồng thời và cap; không mất/ghi đè nhánh hoặc tự chạy lại khi chỉ xem |
| [x] | KQ-030 | Test lỗi mạng và lifecycle toàn luồng (Pixel_8 AVD) | KQ-022, KQ-025, KQ-026, KQ-029 | Mất mạng, app process chết, backend restart và phục hồi từng bước; giữ text nếu audio lỗi |
| [x] | KQ-031 | Chạy đánh giá AI thật, đo độ trễ và usage | KQ-018, KQ-030 | 10 phiên live và 30/30 câu đạt rubric; 21/21 test Pixel_8 sau đổi timeout. Ghi lỗi, lượt gọi, token và ký tự Azure trước SSML; không dùng mock làm số đo live. |
| [ ] | KQ-032 | Kiểm tra máy thật và trải nghiệm sử dụng | KQ-028, KQ-030 | Ảnh/video luồng chính, font lớn/màn hình khác, phát nền; phản hồi người dùng thử nếu có và giới hạn khảo sát |
| [ ] | KQ-033 | Chuẩn bị môi trường demo và hướng dẫn Android Studio | KQ-031, KQ-032 | Ghi cách mở `android/`, Sync/Run, chạy backend riêng, emulator/USB/LAN hoặc HTTPS; nêu rõ server phải hoạt động; kiểm tra API/media/quota trước demo |
| [ ] | KQ-034 | Hoàn thiện báo cáo, slide và sơ đồ | KQ-031, KQ-032 | Đối chiếu barem, phần kế thừa/phần mới, số đo và ảnh đúng bản chạy; nêu hạn chế thực tế |
| [ ] | KQ-035 | Đóng gói APK/source và chạy lại trên máy còn lại | KQ-033, KQ-034 | Mở Android Studio, Sync/build/Run với SDK và env của máy còn lại; APK cài được; wrapper được giữ, không kèm local.properties/secret; tài liệu và evidence khớp mã |

**Bằng chứng bàn giao KQ-029:** MongoDB 8.0.38: 16 test đạt, 5 test live không bật trong suite mặc định. Chạy riêng luồng Gemini/Azure 3 cảnh (62,8 giây) và 5 cảnh (109,3 giây): giải mã MP3, Range đúng byte, lưu vị trí 1200 ms, đọc lại qua thư viện và không tăng số tác vụ khi mở lại. Smoke test hỏi đáp Gemini thật đạt 3/3 ca. Xem [hướng dẫn kiểm thử](backend/README.md#kiểm-thử-bàn-giao-backend).

## G. Nâng cấp tùy chọn — P1

Chỉ chọn task dưới đây khi KQ-031, KQ-032 và KQ-033 đạt (mốc G4), các lỗi P0 quan trọng đã đóng. Không cần làm đủ bốn task để nghiệm thu bản lõi.

| Xong | ID | Task | Phụ thuộc | Đầu ra/tiêu chí hoàn thành |
|---|---|---|---|---|
| [ ] | KQ-036 | STT cho ý tưởng và câu hỏi | KQ-031, KQ-032, KQ-033 | Xin quyền đúng lúc; nhận dạng, sửa text, retry và từ chối quyền; vẫn dùng bằng nhập chữ được |
| [ ] | KQ-037 | Nghe lại phiên đã tải offline | KQ-031, KQ-032, KQ-033 | Tải đủ metadata/audio, trạng thái hoàn tất, xóa bản tải; airplane mode nghe được; không hứa AI offline |
| [ ] | KQ-038 | Chọn thêm giọng TTS | KQ-031, KQ-032, KQ-033 | Giọng đã thử hoạt động; audio/cache phân biệt theo giọng; thay giọng không đổi text |
| [ ] | KQ-039 | Tạo ảnh bìa AI theo phiên | KQ-031, KQ-032, KQ-033 | Lưu ảnh dùng lại; ghi số request tạo ảnh và token nếu router báo; ảnh lỗi có fallback, không chặn phiên đang nghe |

## H. Chốt phiên bản

- [ ] **KQ-040 — Nghiệm thu bản cuối.** Phụ thuộc KQ-035 và mọi task P1 đã thực sự chọn triển khai. Chạy lại luồng chính sau thay đổi; cập nhật APK/tài liệu/evidence nếu P1 thay đổi bản bàn giao. Những P1 không chọn để rõ trạng thái không triển khai, không đánh dấu hoàn thành.

## Quy tắc cập nhật

- Khi bắt đầu task, có thể thêm ghi chú đang làm ngay dưới bảng; khi xong ghi đường dẫn commit/file, lệnh kiểm tra hoặc bằng chứng phù hợp.
- Ghi blocker và task bị ảnh hưởng; không đánh dấu pass chỉ vì đã viết mã hoặc dùng fixture.
- Nếu đổi phạm vi hoặc hợp đồng API, cập nhật plan và task phụ thuộc cùng lượt.
- Checklist trong đề xuất cũ chỉ là lịch sử tham khảo. Bảng này là nơi theo dõi triển khai chính.
