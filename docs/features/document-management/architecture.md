# Document Management — Architecture

> **Cập nhật**: 2026-12-29. Đây là bản tóm tắt. Lý do, phương án khác và đánh đổi nằm ở [plan v6](../../plans/2026-11-26-implementation-plan-v6.md), tìm theo mã `D..`.

## Luồng upload

Client → Java validate → lưu file (tên UUID) → `INSERT` status `PROCESSING` → trả `202`. Sau commit, một thread nền gửi file sang Python; Python parse, chunk, embed, ghi vào Qdrant rồi trả `chunkCount`. Java chuyển document sang `READY` hoặc `ERROR`.

Sequence diagram đầy đủ: plan v6, "Sprint 3" và "Sprint 4".

## Các câu hỏi thiết kế

| Câu hỏi | Trả lời | Quyết định |
|---|---|---|
| File upload lưu ở đâu? | Local disk, sau interface `FileStorage` để đổi sang S3 được | D20 |
| Xử lý nền chạy thế nào? | `@Async` trong process, executor có giới hạn, bắt đầu sau commit | D22 |
| Python lấy file bằng cách nào? | Java gửi bytes (multipart), không dùng chung disk | D17 |
| AI service chết thì sao? | Document → `ERROR` có message. Retry tự động có backoff làm ở S7-B | D15, D33 |
| Lưu file trước hay ghi DB trước? | Lưu file trước, để lỗi giữa chừng chỉ để lại file rác user không thấy | D21 |
| Chống ghi đè trạng thái khi có race? | Conditional update (đề xuất, chờ chốt) | D23 ❓ |
| Xóa theo thứ tự nào? | DB trước, vectors và file sau commit | D26 |
| Phát hiện file trùng? | Chưa làm trong MVP. Hai file trùng tên là hai document riêng | — |
