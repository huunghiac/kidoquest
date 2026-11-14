---
name: interactive-story-state
description: Thiết kế và kiểm chứng phiên truyện AI phân nhánh, idempotency, audio theo cảnh và hỏi đáp có căn cứ trong nhánh đang xem. Dùng khi triển khai hướng truyện tương tác đã được chọn; không mặc định chốt KidoQuest hoặc mở rộng sang RAG toàn thư viện.
metadata:
  origin: project-local
---

# Phiên truyện tương tác có trạng thái

Đọc phạm vi sản phẩm đã được người dùng chốt. `tk/DeXuatDoAn.md` là đề xuất; các giới hạn như số cảnh và số chủ đề phải theo quyết định hiện tại, không biến ví dụ thành cấu hình cố định cho mọi phiên.

## Dữ liệu và chuyển cảnh

Tách phiên, cảnh, lựa chọn và audio. Giữ ID chủ sở hữu phiên, thiết lập nhân vật/mục tiêu, cảnh cha, lựa chọn dẫn đến cảnh, nội dung đã tạo và trạng thái generation. Dựng nhánh đang xem từ quan hệ đã lưu; không dựa vào một mảng lịch sử do client tự khai.

Server xác thực quyền truy cập và kiểm tra lựa chọn thuộc cảnh đó, giới hạn độ sâu, tính hợp lệ của trạng thái. Khi thử lựa chọn khác, giữ nhánh trước. Chỉ sinh nhánh được chọn trừ khi người dùng đã chọn cơ chế tạo trước.

Thiết kế khóa idempotency và uniqueness phù hợp access pattern. Unique index có thể ngăn lưu trùng, nhưng không tự ngăn hai lời gọi AI bị tính phí; cần kiểm soát trạng thái đang tạo và xử lý request đồng thời. Khi retry request chưa biết kết quả, đọc trạng thái đã lưu trước khi gọi lại dịch vụ.

Lưu text trước TTS; cập nhật trạng thái audio riêng. Mở lại phiên đã lưu phải hiển thị/phát lại nội dung cũ, không tái sinh. Giữ thông tin model/prompt version cần thiết cho việc đối chiếu mà không lưu API key.

## Sinh nội dung và hỏi đáp

Định nghĩa schema đầu ra phù hợp endpoint: cảnh, lựa chọn và kết thúc; kiểm tra giá trị ở server. Nhân vật, mục tiêu và giới hạn phiên do server giữ; output JSON đúng cấu trúc chưa chứng minh câu chuyện nhất quán.

Ngữ cảnh cảnh kế tiếp gồm thiết lập và đường đi thực tế. Khi hỏi “Vì sao?”, chỉ dùng các cảnh trên đường đi của cảnh đang xem. Thông tin tồn tại ở nhánh khác không phải căn cứ cho nhánh này.

Yêu cầu câu trả lời trả ID cảnh và câu trích. Kiểm tra ID thuộc ngữ cảnh cho phép và trích dẫn có trong nội dung. Khi không đủ dữ kiện, phản hồi thiếu thông tin thay vì ghép chuyện mới vào câu trả lời. Đánh giá thêm ý nghĩa của lời giải thích: câu trích thật vẫn có thể được dùng sai.

## Kiểm chứng có giá trị

Kiểm tra request trùng và đồng thời; lỗi sau khi đã tạo text; TTS thất bại; mở lại phiên; thử nhánh khác; truy cập phiên của tài khoản khác; câu hỏi chỉ có đáp án ở nhánh khác; và output hợp schema nhưng không phản ánh lựa chọn. Tách fixture/mock khỏi lời gọi thật, đo số request và độ trễ thực tế.

## Nguồn và phạm vi

Skill này tổng hợp riêng từ đề xuất của workspace và các cách tiếp cận tham khảo, không phải skill nguyên gốc của các tác giả bên dưới.

- [par-storygen](https://github.com/paulrobello/par-storygen): tham khảo lưu cây và replay, không tự thêm prefetch tốn API.
- [AI Personalized Interactive Fiction](https://github.com/jlesner/aipif): tham khảo hành trình có lựa chọn; không khẳng định đây là ý tưởng chưa từng tồn tại.
- [Gemini structured output](https://ai.google.dev/gemini-api/docs/structured-output?lang=rest): đối chiếu schema với API/SDK thực tế khi triển khai.
