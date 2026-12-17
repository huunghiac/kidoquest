# Phác luồng và khối bố cục KidoQuest (KQ-007)

Tài liệu thiết kế **KQ-007**; trạng thái triển khai và kiểm chứng xem trong [kiểm thử tích hợp](integration-checks.md) và [bảng task](../TASKS_KidoQuest.md). Bố cục dùng Material 3, Jetpack Compose và `@Preview`. Payload và hành vi lỗi theo [hợp đồng API](api.md).

## 1. Danh sách màn hình và sheet P0

| Mã | Màn hình / Sheet | Vai trò trong luồng | Thao tác thoát / điều hướng chính |
|---|---|---|---|
| `S1` | Xác thực (`Login`, `Register`) | Đăng ký, đăng nhập email/mật khẩu, khôi phục phiên hết hạn | Mở thẳng `Login` khi vào app; vào `S2` khi thành công |
| `S2` | Trang chủ (`Home`) | Chào người dùng, card **Tiếp tục hành trình gần nhất**, mở nhanh phiên mẫu hoặc tạo mới | Vào `S3` (Tạo mới), `S4` (Tiếp tục), `S7` (Thư viện), `S8` (Tài khoản) |
| `S3` | Thiết lập hành trình (`CreateStory`) | Nhập biệt danh nhân vật (tối đa 40 ký tự), chọn chủ đề (`forest`, `fantasy`, `galaxy`) và độ dài (`3` hoặc `5` cảnh); API hiện chỉ nhận mục tiêu `help` | Bấm **Tạo hành trình** -> `S4`; `Đóng` / `Back` về `S2` |
| `S4` | Cảnh truyện & Nghe (`StoryScene`) | Đọc văn bản cảnh, theo dõi tiến độ (`Cảnh X/N`), phát/tạm dừng/tua lùi/tốc độ audio, chọn 1 trong 2 hành động, mở hỏi đáp hoặc hành trình | Mở `S5` (Hỏi "Vì sao?"), `S6` (Hành trình), hoặc `Back` về `S2`/`S7` (lưu tiến độ) |
| `S5` | Sheet Hỏi "Vì sao?" (`WhyQuestionSheet`) | Bottom sheet ngay trên cảnh `S4`, xem lịch sử hỏi đáp đã lưu của cảnh, gửi câu hỏi mới, nhận câu trả lời + đoạn trích hoặc thông báo thiếu căn cứ | Đóng sheet (`Swipe` / nút Đóng / `Back`) về lại đúng cảnh `S4` |
| `S6` | Hành trình & Kết thúc (`JourneyTree`) | Danh sách phân cấp (`LazyColumn`) các cảnh và nhánh đã sinh, đánh dấu nhánh đang xem và kết thúc, chọn nghe lại cảnh cũ hoặc **Thử lựa chọn khác** | Bấm cảnh/lựa chọn chưa mở -> `S4`; `Về trang chủ` -> `S2` |
| `S7` | Thư viện phiên (`Library`) | Danh sách phiên thuộc tài khoản, mở lại để tiếp tục hoặc ẩn/hiện phiên (`archived`) | Bấm phiên -> `S4`; chuyển tab Bottom Nav (`S2`, `S8`) |
| `S8` | Tài khoản tối thiểu (`Profile`) | Hiển thị tên hiển thị, email tài khoản và nút **Đăng xuất** | `Đăng xuất` -> xóa phiên local, về `S1`; `Back` về màn trước |

> [!NOTE]
> Màn Thành tích (`AchievementsActivity`) hiện có trong project mẫu chỉ giữ ở mức minh họa phụ; điều hướng chính P0 ưu tiên 4 điểm rõ chức năng và không gắn thêm màn hình cài đặt trưng bày.

## 2. Sơ đồ luồng toàn bộ hành trình

```mermaid
flowchart TD
    S1["S1: Xác thực (Đăng nhập / Đăng ký)"] -->|Thành công| S2["S2: Trang chủ"]
    S1 -.->|Token hết hạn khi đang dùng| S1

    S2 -->|Bấm Tạo hành trình mới| S3["S3: Thiết lập hành trình"]
    S2 -->|Bấm Tiếp tục gần nhất| S4["S4: Cảnh truyện & Nghe"]
    S2 -->|Tab Thư viện| S7["S7: Thư viện phiên"]
    S2 -->|Avatar / Tab Hồ sơ| S8["S8: Tài khoản & Đăng xuất"]

    S7 -->|Chọn phiên để mở lại| S4
    S7 -->|Tab Trang chủ| S2

    S3 -->|Back / Đóng| S2
    S3 -->|Gửi tạo phiên POST /sessions| L1{"Operation tạo cảnh đầu"}
    L1 -->|Đang viết text| S4
    L1 -->|Mất phản hồi POST| N1["Gửi lại đúng URL, body và key"]
    N1 --> L1
    L1 -->|Tác vụ lỗi trước khi có text| E1["Xem operation.error"]
    E1 -->|retryable, POST retry với attempt và key mới| L1
    E1 -->|Back| S3

    S4 -->|Có text, audio pending| S4A["Hiện chữ + lựa chọn; tắt nút Phát"]
    S4 -->|Audio failed| S4E["Giữ nguyên chữ + lựa chọn; hiện Thử lại giọng đọc"]
    S4E -->|Bấm Thử lại TTS| S4A

    S4 -->|Bấm Hỏi Vì sao?| S5["S5: Bottom Sheet Hỏi Vì sao?"]
    S5 -->|Đóng sheet / Back| S4

    S4 -->|Chọn 1 trong 2 hành động| L2{"Kiểm tra nhánh & cap 15 cảnh"}
    L2 -->|Nhánh đã có| S4
    L2 -->|Chưa có & < 15 cảnh| S4
    L2 -->|Đạt trần 15 cảnh| C15["Thông báo đạt giới hạn; giữ nguyên xem/nghe nhánh cũ"]
    C15 -->|Xem hành trình| S6

    S4 -->|Cảnh isEnding = true hoặc bấm Hành trình| S6["S6: Hành trình phân nhánh"]
    S6 -->|Chọn cảnh cũ để nghe lại| S4
    S6 -->|Chọn Thử lựa chọn khác| L2
    S6 -->|Về trang chủ / Back| S2

    S8 -->|Đăng xuất| S1
```

### Popup cảnh và hỏi đáp bằng giọng nói (KQ-042)

- **Tùy chọn của cảnh** luôn ở cuối màn hình, không cần cuộn. Popup tự mở một lần mỗi cảnh trong lượt xem phiên: khi nghe hết hoặc khi có chữ nhưng không có audio đang chờ. Nếu mở sớm, hai lựa chọn nhánh còn khóa cho đến khi đủ điều kiện. Đóng popup không làm mất cảnh; dùng nút cố định để mở lại.
- Trong popup có **Hỏi và đáp**, **Xem hành trình**, **Nghe lại cảnh** nếu có audio, và **Về cảnh trước** nếu có cảnh cha. Cảnh kết không có lựa chọn nhánh, có **Về trang chủ**. Đóng popup trước khi mở sheet hỏi đáp hoặc hành trình.
- Nút micro xin quyền khi bấm. `SpeechRecognizer` yêu cầu `vi-VN`; bản chép lời điền vào ô nhập, cho sửa trước khi bấm gửi. Không có dịch vụ, từ chối quyền hoặc nhận dạng lỗi vẫn gõ được. KidoQuest chỉ nhận chữ đã gửi; dịch vụ Android có thể xử lý âm thanh qua mạng.
- Câu trả lời hiện chữ trước. Khi audio sẵn sàng, chỉ tự phát câu trả lời mới nhất nếu sheet vẫn mở. Có nút nghe, dừng và thử lại. App dừng giọng đáp và hủy nhận dạng khi đóng sheet hoặc Activity vào nền. Player đáp tách khỏi player truyện, không ghi tiến độ nghe. Câu trả lời thiếu căn cứ chỉ hiện thông báo bằng chữ.

### Quy tắc điều hướng & giữ trạng thái bắt buộc
- **Back an toàn:** Từ `S4` bấm Back không hủy phiên hay gọi lại AI; nếu đang phát audio hoặc vừa nghe dở, app lưu progress kèm `revision` rồi quay về `S2`/`S7`.
- **Không lặp lời gọi trả phí:** Chạm vào lựa chọn đã từng sinh nhánh hoặc bấm nghe lại từ `S6` chỉ đọc dữ liệu đã lưu.
- **Tách lỗi Text và TTS:** Lỗi tạo/tải MP3 không bao giờ xóa văn bản cảnh đã hiện và không ép sinh lại cảnh mới.
- **Xoay màn hình & nền hệ thống:** `rememberSaveable` / `ViewModel` giữ ID phiên, ID cảnh đang xem, input câu hỏi đang gõ và operation đang theo dõi; `Scaffold` dùng `WindowInsets.safeDrawing` và `imePadding` cho sheet nhập liệu.

## 3. Khối bố cục (Wireframe Block Layout) theo màn hình và trạng thái

### S1. Xác thực (`Login`, `Register`)
- **Khối 1 — Brand Header:** Tên `KidoQuest` + tagline ngắn trên nền gradient trời sáng.
- **Khối 2 — Card Form (trên nền `KidoCream`):** Tiêu đề màn hình, các `OutlinedTextField` (Email, Mật khẩu, Tên hiển thị khi đăng ký), thông báo lỗi nhập liệu/lỗi xác thực rõ ràng ngay dưới form hoặc trên banner lỗi.
- **Khối 3 — Hành động:** Nút chính `Đăng nhập` / `Tạo tài khoản mới` (cao tối thiểu 48dp), nút chuyển qua lại giữa Login/Register, nút `Quay lại`.

### S2. Trang chủ (`Home`)
- **Khối 1 — Hero Header:** Avatar + lời chào cá nhân hóa + **Card Tiếp tục hành trình gần nhất** (bìa chủ đề, tên truyện, tiến độ cảnh hiện tại, nút `Tiếp tục`). Khi chưa có phiên nào, hiển thị thẻ rỗng hướng dẫn bấm tạo hành trình đầu tiên.
- **Khối 2 — Phiên mẫu / Khám phá:** `LazyRow` các thẻ `StoryCoverCard` cho phép nghe thử hoặc bắt đầu nhanh từ mẫu chuẩn bị sẵn.
- **Khối 3 — CTA chính + Thanh điều hướng đáy:** Nút nổi bật `Tạo hành trình mới` dẫn tới `S3`; `NavigationBar` đáy gồm các tab đang hoạt động.

### S3. Thiết lập hành trình (`CreateStory`)
- **Khối 1 — Header:** Tiêu đề `Tạo hành trình mới` + nút `Đóng` / `Quay lại`.
- **Khối 2 — Form theo bước:**
  1. `1. Bé là ai?`: ô nhập biệt danh (hiển thị bộ đếm/gợi ý tối đa 40 ký tự, báo lỗi inline nếu trống hoặc vượt quá).
  2. `2. Chọn chủ đề`: hàng chọn 3 chủ đề (`Rừng xanh` / `Kỳ thú` / `Dải ngân hà`) với ảnh bìa đồng bộ.
  3. `3. Chọn mục tiêu`: dùng `Giúp đỡ bạn bè` (`help`). Mục tiêu khác chưa có trong API.
  4. `4. Độ dài chuyến đi`: chip chọn `3 cảnh (nhanh)` hoặc `5 cảnh (đầy đủ)`.
- **Khối 3 — Tóm tắt & Tạo:** Dòng tóm tắt nhanh lựa chọn hiện tại + nút cố định đáy `Tạo hành trình` (disable khi thiếu tên hoặc đang gửi, tránh bấm đúp).

### S4. Cảnh truyện & Nghe (`StoryScene`)
- **Khối 1 — Top Bar:** Nút `Quay lại`, nhãn vị trí `Cảnh X/N` + chủ đề, nút `Hành trình` (`S6`).
- **Khối 2 — Khu vực nội dung cuộn (`verticalScroll`):**
  - Banner bìa chủ đề (`StoryCoverCard` dạng ngang) có badge số cảnh đang xem (không dùng nhãn "Minh họa mẫu").
  - **Card nội dung truyện:** Tiêu đề truyện + văn bản cảnh cỡ chữ lớn (`16sp–18sp`, `lineHeight` thoáng cho dấu tiếng Việt, không cắt ngắn).
  - **Khu vực hành động sau đoạn truyện** theo 5 trạng thái:
    1. *Đang viết cảnh (`queued`/`running` text):* Card loading ghi rõ `"Đang viết cảnh tiếp theo…"` (nút lựa chọn bị khóa).
    2. *Cảnh thường chưa kết thúc:* 2 nút lựa chọn lớn (chứa được câu 2–3 dòng), hiển thị spinner trên đúng lựa chọn đang gửi nếu đang chờ sinh cảnh con.
    3. *Cảnh kết thúc (`isEnding = true`):* Thẻ huy hiệu `"Kết thúc nhánh này"` + 2 nút `Xem hành trình` (`S6`) và `Thử lựa chọn khác` (`S6`).
    4. *Chạm trần 15 cảnh:* Banner giải thích đã đạt giới hạn 15 cảnh của phiên; nút sinh nhánh mới bị khóa nhưng vẫn nghe lại và mở `S6` bình thường.
    5. *Lỗi tạo text:* Card lỗi tiếng Việt rõ ràng + nút `Thử lại` (nếu `retryable = true`) hoặc `Về hành trình`.
- **Khối 3 — Dock điều khiển đáy cố định:**
  - Nút phụ nổi bật `Hỏi "Vì sao?"` mở `S5`.
  - **Trình phát Audio (`AudioDock`):**
    - `pending`: *"Đang tạo giọng đọc…"* + tắt nút Phát (vẫn đọc chữ bình thường).
    - `ready`: Thanh trượt tiến độ, thời gian `mm:ss`, nút `↶ 10 giây`, nút `Phát / Tạm dừng` (>= 48dp), nút tốc độ (`0.8x` / `1.0x` / `1.2x`).
    - `failed`: Thông báo *"Chưa tạo được giọng đọc"* + nút `Thử lại giọng đọc` (giữ nguyên chữ và 2 lựa chọn).

### S5. Sheet Hỏi "Vì sao?" (`WhyQuestionSheet`)
- **Khối 1 — Header Sheet:** Tiêu đề `Hỏi “Vì sao?”`, phụ đề `Dựa trên các cảnh bạn đã đi qua ở nhánh này`, nút đóng.
- **Khối 2 — Danh sách hỏi đáp của cảnh (cuộn được):**
  - *Có căn cứ (`answered`):* Bong bóng câu hỏi -> thẻ câu trả lời -> hộp trích dẫn `Trích từ Cảnh X: "…"` nổi bật bằng màu phụ.
  - *Thiếu căn cứ (`insufficient_context`):* Thẻ thông báo nhẹ nêu rõ chi tiết không có trong nhánh đang xem (không bịa câu trích).
  - *Đang xử lý (`loading`):* Skeleton / indicator *"Đang tìm lời giải thích trong truyện…"*.
  - *Lỗi (`error`):* Thông báo lỗi ngắn + nút `Gửi lại`.
- **Khối 3 — Thanh nhập câu hỏi (`imePadding`):** `OutlinedTextField` + nút gửi (>= 48dp), tự khóa khi đang gửi để không tạo lặp.

### S6. Hành trình phân nhánh (`JourneyTree`)
- **Khối 1 — Header:** Nút `Quay lại` (`S4`), tên truyện, tóm tắt số cảnh đã khám phá (`ví dụ 5 / 15 cảnh`).
- **Khối 2 — `LazyColumn` cây hành trình phân cấp:**
  - Mỗi dòng là một cảnh theo mức thụt lề (`depth 1..5`), nối bằng vạch dẫn dọc theo màu chủ đề.
  - Hiển thị nhãn lựa chọn dẫn vào cảnh đó, tóm tắt 1–2 dòng, badge **`Đang xem`** cho nhánh hiện tại hoặc badge **`Kết thúc`** cho lá.
  - **Cơ chế Thử nhánh khác:** Ở các cảnh chưa kết thúc có lựa chọn chưa khám phá (hoặc nhánh khác), hiển thị nút `Nghe lại cảnh này` và `Thử lựa chọn: <tên lựa chọn>` (bị vô hiệu kèm giải thích khi đạt trần 15 cảnh).
- **Khối 3 — Chân trang:** Nút `Về trang chủ` (`S2`).

### S7. Thư viện phiên (`Library`)
- **Khối 1 — Header & bộ lọc:** Tiêu đề `Thư viện của bé`. API hỗ trợ phiên đang hiện và đã ẩn (`archived`). Tìm kiếm cục bộ nếu cần chỉ lọc các trang đã tải; chưa có tìm kiếm toàn thư viện hoặc bộ lọc hoàn thành theo server.
- **Khối 2 — Danh sách phiên (`LazyColumn`):**
  - Thẻ phiên dùng thumbnail `StoryCoverCard`, tên truyện, nhân vật, thanh tiến độ phần trăm, menu `⋯` để `Ẩn phiên`, và nút `Tiếp tục` / `Mở lại`.
  - **Trạng thái rỗng (`Empty` / `SearchEmpty`):** Minh họa thân thiện + lời nhắc tạo hành trình mới hoặc xóa từ khóa tìm kiếm.

### S8. Tài khoản tối thiểu (`Profile`)
- **Khối 1 — Header:** Nút `Quay lại`.
- **Khối 2 — Thẻ thông tin:** Avatar, tên hiển thị, email đang đăng nhập.
- **Khối 3 — Hành động:** Nút `Đăng xuất` (rõ ràng, cách ly khỏi vùng chạm nhầm, xóa token local và đưa về `S1`).
