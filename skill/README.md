# Skill cho đồ án sách nói Kotlin/Compose

Thư mục này chứa skill chỉ dẫn cho coding agent. Danh mục dùng theo tác vụ được nối từ [`../AGENTS.md`](../AGENTS.md). Không cần nạp tất cả skill cùng lúc.

Stack đã chọn: **Kotlin + Jetpack Compose** cho app mới, tham khảo backend **Node.js/Express/MongoDB**. Nguồn Java/XML của bạn trong `tk/Audiobook` giữ nguyên. Quỹ đồ án 6 tuần, nhóm 2 người; file tiến độ ghi task, không tự chia lịch hoặc phân công.

## Các bộ đã chọn

| Skill | Nguồn | Dùng cho |
|---|---|---|
| [kido-compose-ui](kido-compose-ui/SKILL.md) | Viết riêng cho workspace, tham khảo Android Developers | UI state, ViewModel, theme Material 3, màn hình và kiểm tra hình ảnh |
| [adaptive](adaptive/SKILL.md) | [android/skills](https://github.com/android/skills/tree/5815d27fda564aa9f07ebdcb5e57ed3e8d904e0d/jetpack-compose/adaptive) | Bố cục Compose theo kích thước cửa sổ, giữ state khi resize |
| [edge-to-edge](edge-to-edge/SKILL.md) | [android/skills](https://github.com/android/skills/tree/5815d27fda564aa9f07ebdcb5e57ed3e8d904e0d/system/edge-to-edge) | Insets, bàn phím, thanh trạng thái và điều hướng hệ thống |
| [jetpack-compose-performance](jetpack-compose-performance/SKILL.md) | [android/skills](https://github.com/android/skills/tree/5815d27fda564aa9f07ebdcb5e57ed3e8d904e0d/jetpack-compose/jetpack-compose-performance) | Điều tra recomposition, jank và chi phí danh sách/hiệu ứng |
| [android-permissions-security](android-permissions-security/SKILL.md) | [android/skills](https://github.com/android/skills/tree/5815d27fda564aa9f07ebdcb5e57ed3e8d904e0d/security/android-permissions-security) | Quyền micro, manifest và IPC khi công việc cần |
| [audiobook-playback](audiobook-playback/SKILL.md) | Viết riêng, tham khảo Android Media3 | Player, service/session, tiếp tục nghe và tải audio |
| [nodejs-backend-patterns](nodejs-backend-patterns/SKILL.md) | [wshobson/agents](https://github.com/wshobson/agents/tree/9c61ab243def98f72da12abd41cfcf5bcd91af9d/plugins/javascript-typescript/skills/nodejs-backend-patterns) | Express, middleware, auth, xử lý lỗi và tích hợp dịch vụ |
| [mongodb-schema-design](mongodb-schema-design/SKILL.md) | [mongodb/agent-skills](https://github.com/mongodb/agent-skills/tree/776c47f6f705b19f1c0ef54d912a59066bef29a7/skills/mongodb-schema-design) | Schema truyện/phiên/cảnh/nhánh, embed/reference và index |
| [gemini-api-dev](gemini-api-dev/SKILL.md) | [google-gemini/gemini-skills](https://github.com/google-gemini/gemini-skills/tree/87fb0173d36fea4f87de4c3fbd0678cf929c0588/skills/gemini-api-dev) | Gemini SDK/API, structured output và tích hợp sinh nội dung |
| [interactive-story-state](interactive-story-state/SKILL.md) | Viết riêng theo đề xuất và các dự án tham khảo | State phân nhánh, idempotency và hỏi đáp theo cảnh |
| [llm-evaluation](llm-evaluation/SKILL.md) | [wshobson/agents](https://github.com/wshobson/agents/tree/9c61ab243def98f72da12abd41cfcf5bcd91af9d/plugins/llm-application-dev/skills/llm-evaluation) | Đánh giá tính nhất quán và chất lượng AI, so sánh prompt/model |

8 bộ upstream được tải cùng tài liệu phụ trong thư mục skill gốc; 3 bộ riêng được phân biệt bằng `metadata.origin: project-local`. Đã sửa 7 liên kết tương đối trong 5 reference MongoDB để chúng mở đúng trong bản cục bộ; nội dung hướng dẫn giữ nguyên. Thay đổi được ghi trong manifest. Không giới thiệu các bộ riêng là skill chính thức của Google/MongoDB.

## Cách dùng

Yêu cầu bằng tên skill hoặc mô tả tác vụ; `AGENTS.md` hướng dẫn agent đọc bộ phù hợp. Ví dụ:

- “Dùng `kido-compose-ui` để xây màn nghe truyện.”
- “Dùng `audiobook-playback` để sửa lỗi audio bị tạo lại khi đổi màn.”
- “Dùng `interactive-story-state` và `mongodb-schema-design` để thiết kế phiên phân nhánh.”
- “Dùng `gemini-api-dev` và `llm-evaluation` để làm đầu ra JSON và kiểm tra chất lượng.”

Đây là cài đặt theo workspace ở đường dẫn người dùng yêu cầu `skill/`, không phải cài toàn cục vào thư mục Codex. Đường dẫn tùy chỉnh này không tự khẳng định mọi ứng dụng agent sẽ đưa skill vào menu; agent đọc `AGENTS.md` có danh mục và đường dẫn để sử dụng từ lượt tiếp theo.

## Cách chọn và giới hạn nguồn mạng xã hội

Đã tìm trên web các lượt truy vấn liên quan `SKILL.md`, Android/Compose và các bộ skill công khai, đồng thời tìm theo miền TikTok và Facebook.

- **TikTok:** công cụ duyệt trả về chặn `robots.txt`. Chưa xem hoặc kiểm chứng được nội dung video.
- **Facebook:** các lượt tìm theo miền về `SKILL.md`, Claude/agent skills và UI skills chưa cung cấp bài viết phù hợp có thể kiểm chứng. Không dùng một bài mạng xã hội chưa đọc làm nguồn chọn skill.
- **Nguồn cài thực tế:** repo GitHub của Android, Google Gemini, MongoDB và wshobson; tải theo commit cố định, không dùng bài tổng hợp làm nơi tải.

Không có skill nào trong gói này được tuyên bố là đã xác minh từ video TikTok hoặc bài Facebook. Nếu bổ sung nguồn xã hội sau, cần đối chiếu repo gốc và nội dung skill trước khi cập nhật.

## Áp dụng đúng với đồ án

- Chỉ đọc các reference cần cho tác vụ. Bộ `adaptive` có cả desktop/foldable, skill permissions có cả IPC; chúng không tự biến thành yêu cầu triển khai toàn bộ thiết bị hoặc audit toàn app.
- Các skill upstream có ví dụ API/SDK phiên bản cụ thể. Kiểm tra dependency và tài liệu chính thức trước khi áp dụng; không tự chuyển model hoặc nâng cả bộ công cụ để chạy ví dụ.
- Backend hiện là JavaScript ES modules. Khuyến nghị TypeScript/DI/microservices trong bộ Node.js được cân nhắc theo nhu cầu; không tự mở rộng kiến trúc.
- Bộ MongoDB có nhánh dùng Atlas/MCP và khảo sát production. Có thể dùng model/query trong mã để phân tích đồ án; không cần kết nối tài khoản ngoài để đọc skill.
- Chọn thước đo AI theo tác vụ. Độ nhất quán, phản ánh lựa chọn, căn cứ câu trả lời và số lần gọi hữu ích hơn việc áp BLEU/ROUGE mặc định cho mọi truyện.
- Script hoặc lệnh mẫu trong nguồn tải là tài liệu kèm theo, không tự động chạy khi cài. Đọc trước khi thực thi và chỉ chạy trong phạm vi tác vụ được giao.

## Nguồn, giấy phép và kiểm tra

`sources.lock.json` ghi commit, đường dẫn gốc và SHA-256 của tệp. Giấy phép upstream được lưu cùng gói hoặc trong `licenses/`; giữ thông báo nguồn khi phân phối lại. Ba skill riêng có liên kết tài liệu đã tham khảo ngay trong `SKILL.md`.

`validation.json` ghi kết quả kiểm tra frontmatter, tài nguyên liên kết và tính toàn vẹn tại lúc bàn giao. Đây là kiểm tra cấu trúc gói, không phải chứng nhận an toàn mọi lệnh mẫu hay bằng chứng ứng dụng đã chạy thành công.
