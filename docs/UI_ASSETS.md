# Giao diện và tài nguyên KidoQuest (KQ-008)

Tài liệu thực hiện **KQ-008** và làm căn cứ cho **KQ-009**, **KQ-028** trong [bảng task](../TASKS_KidoQuest.md). Xem thêm luồng điều hướng và khối bố cục từng màn hình tại [ui-flow.md](ui-flow.md).

## 1. Cách tiếp cận

Nhóm tách riêng hai phần để triển khai nhanh mà không cần kỹ năng vẽ tay hay Figma:

- **Bố cục và thao tác:** dựng bằng code Kotlin/Compose, thành phần Material 3 (`KidoQuestTheme`) và bộ component dùng chung (`StoryCoverCard`, `KidoBottomNavBar`).
- **Ảnh minh họa:** dùng ảnh nền chủ đề và minh họa nhân vật đóng gói sẵn; app tự phối hai ảnh cục bộ thành bìa phiên và chèn tên truyện bằng Compose. Không tải ảnh lên và không gọi model tạo ảnh khi chạy app; không sinh tranh riêng cho từng cảnh AI tạo ở bản P0.

Mọi `@Preview` dùng dữ liệu mẫu tiếng Việt thật (ví dụ từ [story-session.json](fixtures/story-session.json)), tuyệt đối không gọi backend, Gemini hay TTS.

## 2. Theme Material 3 đã chốt và kiểm tra tương phản (KQ-008)

Phong cách thống nhất: **sách truyện phiêu lưu ấm áp** — nền kem (`KidoCream`), chữ xanh mực đậm (`KidoInk`), màu chính xanh đêm (`KidoBlue`), nhấn cam ấm (`KidoOrange`) và màu hành động xanh rừng (`KidoGreen`).

### Bảng màu và kết quả kiểm tra tương phản WCAG 2.1

> [!IMPORTANT]
> Trong rà soát KQ-008, cặp màu nút cũ (`#7DA68A` và `#50A873` với chữ trắng) chỉ đạt `2.73:1` và `2.92:1` (không đạt WCAG AA `4.5:1`). Đã chốt chuyển màu hành động chính chữ trắng sang `KidoGreen` (`#2E6F4E`, đạt `6.00:1`).

| Token | Hex | Vai trò sử dụng | Cặp kiểm tra tương phản | Tỷ lệ đo được |
|---|---|---|---|---:|
| `KidoCream` | `#FBF7EC` | Nền chính ứng dụng (`background`, `surface`) | `KidoInk` trên `KidoCream` | `13.73:1` |
| `KidoCreamDark` | `#F1E9D4` | Nền phụ, đường chia, thẻ khóa | `KidoInk` trên `KidoCreamDark` | `11.79:1` |
| `KidoInk` | `#172A3A` | Chữ chính (`onBackground`, `onSurface`) | `KidoInk` trên `#FFFFFF` | `14.57:1` |
| `KidoInkSoft` | `#5D6B76` | Chữ phụ, mô tả ngắn (`onSurfaceVariant`) | `KidoInkSoft` trên `KidoCream` | `5.12:1` |
| `KidoBlue` | `#2F6686` | `primary`, tiêu đề nhấn, nút chính xác thực | `#FFFFFF` trên `KidoBlue` | `6.24:1` |
| `KidoBlueDark` | `#234F69` | Nhãn trên nền xanh nhạt, chữ nhấn | `KidoBlueDark` trên `KidoBlueLight` | `7.13:1` |
| `KidoBlueLight` | `#DCEAF0` | `primaryContainer`, khung trích dẫn/hành trình | `KidoInk` trên `KidoBlueLight` | `11.61:1` |
| `KidoOrange` | `#F3A45B` | `secondary`, CTA tạo truyện mới | `KidoInk` trên `KidoOrange` | `7.19:1` |
| `KidoOrangeLight` | `#FFE1BD` | `secondaryContainer`, nút phụ | `KidoInk` trên `KidoOrangeLight` | `11.73:1` |
| `KidoGreen` | `#2E6F4E` | `tertiary`, nút Tiếp tục/Phát/Tạo hành trình | `#FFFFFF` trên `KidoGreen` | `6.00:1` |
| `KidoGreenLight` | `#E4EEE5` | `tertiaryContainer`, chip chọn, indicator nav | `KidoGreen` trên `KidoGreenLight` | `5.05:1` |
| `KidoError` | `#B33A32` | `error`, thông báo lỗi xác thực/tác vụ | `#FFFFFF` trên `KidoError` | `5.89:1` |

### Typography tiếng Việt, Shape và Spacing
- **Font:** Dùng font hệ thống `FontFamily.SansSerif` / `FontFamily.Default` có sẵn trên Android (hỗ trợ đầy đủ dấu tiếng Việt), cấu hình đầy đủ các role trong `Type.kt` (`headlineMedium`, `headlineSmall`, `titleLarge`, `titleMedium`, `titleSmall`, `bodyLarge`, `bodyMedium`, `bodySmall`, `labelLarge`, `labelMedium`, `labelSmall`) bằng `sp` và `lineHeight` >= `1.35x` cỡ chữ cho đoạn truyện để không cắt dấu khi tăng `fontScale`.
- **Shape:** `KidoShapes` thống nhất theo 4 mức bo góc (`extraSmall = 8.dp`, `small = 12.dp`, `medium = 18.dp`, `large = 24.dp`, `extraLarge = 28.dp`).
- **Spacing & Touch target:** Bội số `4dp` / `8dp` / `12dp` / `16dp` / `20dp`; mọi nút chính, nút lựa chọn và điều khiển audio tối thiểu `48dp` chiều cao/vùng chạm.

### Icon style thống nhất
- Dùng **1 bộ icon vector duy nhất**: Material Icons (`material-icons-core`) kết hợp các Vector Drawable XML chuẩn 24dp trong `res/drawable/` (`ic_nav_library.xml`, `ic_pause.xml`, `ic_replay_10.xml`, `ic_question_bubble.xml`) dùng chung `tint` theo `ColorScheme`.
- Thay thế dần các icon raster mờ (`ic_home.png`, `ic_library.png`, `ic_achievement.png`) và các ký tự emoji chức năng (`"👤"`, `"▶"`, `"Ⅱ"`, `"⋯"`, `"⌕"`) bằng icon vector có `contentDescription` rõ ràng cho TalkBack.

## 3. Bộ ảnh P0 đã chọn và ghi nhận nguồn (Attribution)

Theo phạm vi KQ-008 (*ba bìa/chủ đề và tối đa một ảnh bổ sung*):

| Vai trò | `themeId` / ngữ cảnh | File resource (`drawable-nodpi/`) | Phong cách & Nguồn gốc thực tế |
|---|---|---|---|
| Bìa chủ đề 1 | `forest` (Rừng xanh) | `cover_squirrel_adventure.jpg` | Tranh truyện thiếu nhi: sóc và nhím khám phá đường rừng, tạo một lần bằng ChatGPT ImageGen ngày 09/12/2026; ảnh được đóng gói trong app. |
| Bìa chủ đề 2 | `fantasy` (Kỳ thú) | `cover_candy_kingdom.jpg` | Tranh truyện thiếu nhi: bạn nhỏ và rồng con khám phá vương quốc kỳ ảo, tạo một lần bằng ChatGPT ImageGen ngày 09/12/2026; ảnh được đóng gói trong app. |
| Bìa chủ đề 3 | `galaxy` (Dải ngân hà) | `topic_space.jpg` | Tranh truyện thiếu nhi: phi hành gia nhỏ và robot khám phá vũ trụ, tạo một lần bằng ChatGPT ImageGen ngày 09/12/2026; ảnh được đóng gói trong app. |
| Ảnh bổ sung (tối đa 1) | Phiên mẫu trang chủ / minh họa mặc định | `cover_turtle_journey.png` | Vector phẳng hình học (rùa con bên bờ nước). Tài nguyên nội bộ do nhóm tạo và đưa vào repo tại commit `0f32721`. |

> [!NOTE]
> Trong `drawable-nodpi/`, `cover_squirrel_adventure.jpg`, `cover_candy_kingdom.jpg`, `topic_space.jpg`, `goal_help_friends.png` và `goal_admit_mistake.jpg` là tranh truyện thiếu nhi tạo một lần bằng ChatGPT ImageGen ngày 09/12/2026. Ba ảnh mục tiêu mới `goal_sharing.jpg`, `goal_honesty.jpg` và `goal_ask_help.jpg` được tạo bằng ChatGPT ImageGen ngày 11/12/2026, lần lượt minh họa sẻ chia thức ăn, trung thực nhận lỗi nhỏ trong lớp và nhờ người lớn giúp sửa xe đồ chơi. Các ảnh được đóng gói trong app, không gọi dịch vụ tạo ảnh khi người dùng sử dụng.

### Cách hiển thị bìa truyện thống nhất (`StoryCoverCard`)
- App chọn một ảnh chủ đề và một ảnh minh họa mục tiêu rồi đặt chúng thành hai vùng riêng, không chồng lấp: đặt cạnh nhau ở khung ngang và xếp dọc ở khung dọc. Bìa sách bo góc dùng dải gáy nhẹ bên trái và scrim gradient ở đáy để in **tên truyện**, **nhân vật** và **badge mục tiêu/tiến độ** với độ tương phản cao. Mục tiêu không nhận diện được dùng minh họa giúp đỡ làm mặc định.
- Thư viện, trang chủ và màn đọc dùng chung cách phối ảnh. App bỏ dấu tiếng Việt trong tiêu đề rồi dò các cụm như “rùa”, “kẹo”, “rồng” hoặc “ngân hà”; chỉ khi tiêu đề khớp đúng một nhóm thì mới đổi ảnh theo tiêu đề. Tiêu đề mơ hồ hoặc có nhóm từ khóa mâu thuẫn sẽ dùng ảnh dự phòng theo `themeId`. Cách chọn này chạy cục bộ, không gọi AI; ảnh vẫn là tài nguyên đóng gói sẵn. KQ-039 (P1) chỉ cần nếu sau này nhóm muốn tạo ảnh bìa riêng cho từng phiên bằng AI.

## 4. Quy trình kiểm chứng giao diện trong Android Studio

1. Mở trực tiếp `android/` trong Android Studio, kiểm tra `@Preview` của các màn hình: Trang chủ, Thiết lập, Cảnh truyện (đủ 7 trạng thái), Sheet Hỏi "Vì sao?", Hành trình phân nhánh, Thư viện, Xác thực và Hồ sơ.
2. Quan sát riêng biến thể **fontScale lớn (`1.5f`)** và **màn hình nhỏ (`320x640dp`)** để đảm bảo chữ tiếng Việt dài không bị cắt và nút không bị che.
3. Chạy trên emulator và thiết bị thật để thử cuộn, nhập bàn phím (`imePadding`), TalkBack và phát audio.
4. Chụp ảnh màn hình bản đang chạy và lưu làm bằng chứng cho KQ-009 / KQ-028 / KQ-032.
