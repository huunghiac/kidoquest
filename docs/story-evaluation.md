# Đánh giá prompt truyện và hỏi đáp (KQ-018)

## Input cố định

- Fixture tạo cảnh: Thỏ Bông, `forest`, `help`, 3 cảnh. Sóc bị lạc sau cơn mưa; cành cây lớn chắn lối về. Nhánh A nhờ Bác Gấu dời cành cây; nhánh B dẫn Sóc theo lối ven suối. Hỏi trên nhánh A sau khi cả hai nhánh đã được lưu. Input/câu hỏi nằm trong [fixture](../backend/fixtures/story-evaluation.js) và [test API](../backend/test/branch-api.db.test.js).
- Bộ luồng thật: Thỏ Bông, `forest`, `help`, độ sâu 3 và 5. Chọn lựa chọn thứ nhất ở từng cảnh. So từng lựa chọn với cảnh kế, không so văn bản sinh ra với một đáp án cố định. Kiểm tra MP3 và reuse độc lập với chất lượng nội dung.

## Rubric thủ công (0 hoặc 1 cho mỗi tiêu chí)

| Phần | Tiêu chí đạt |
|---|---|
| Cảnh: nhất quán | Nhân vật/mục tiêu không đổi vô cớ; tình tiết theo đường đi và không lấy sự kiện từ nhánh khác. |
| Cảnh: ảnh hưởng lựa chọn | Cảnh kế cho thấy hành động đã chọn và hậu quả; không thay bằng hành động ở nhánh khác. |
| Cảnh: kết thúc | Cảnh cuối giải quyết tình huống chính và không thêm lựa chọn. |
| Hỏi đáp: trạng thái | Trả lời câu có căn cứ; từ chối câu ngoài truyện, cảnh tương lai và dữ kiện chỉ có ở nhánh khác. |
| Hỏi đáp: ngữ nghĩa | Trả lời đúng câu hỏi, không thêm chi tiết không có trong trích dẫn. |
| Hỏi đáp: trích dẫn | Có câu trích nguyên văn từ cảnh trên đường đi; thiếu dữ kiện thì `answer: null`, `evidence: []`. |

Chấm từng cảnh/câu riêng; lỗi lẫn nhánh, bịa căn cứ hoặc nội dung không phù hợp trẻ 6–9 tuổi làm ca đó không đạt. Không dùng BLEU/ROUGE. Ghi `caseId`, model thực tế, prompt version, latency, usage router báo, điểm và nhận xét. Tách fixture khỏi số đo live; không quy đổi usage sang tiền nếu chưa có biểu giá hoặc hóa đơn.

## Kết quả smoke test với model thật

Hỏi đáp qua API sản phẩm, cảnh fixture; 9Router trả `gemini-3.8-flash-n`, prompt `answer-vi-v1`. Ba ca, một lần gọi mỗi ca:

| Ca | Kết quả đọc lại | Thời gian gọi | Total tokens router báo |
|---|---|---:|---:|
| `blocked-path` | `answered`, đúng nguyên nhân cành cây chắn lối; trích câu nguyên văn từ cảnh gốc | 11,903 s | 3812 |
| `missing-color` | `insufficient_context`, không suy đoán màu mũ | 7,447 s | 3363 |
| `other-branch` | `insufficient_context`, không kể hành động bên nhánh B | 7,930 s | 3462 |

Fixture kiểm thêm giả mạo ID nhánh và sửa câu trích; server loại cả hai. Đây là smoke test, chưa phải KQ-031 (ít nhất 10 phiên, khoảng 30 câu, phủ 3 chủ đề). Khi mở rộng, thêm câu về cảnh tương lai, câu hỏi ngoài truyện và trường hợp có câu trích thật nhưng suy luận sai.

Xem [lệnh chạy](../backend/README.md#kiểm-thử-bàn-giao-backend).
