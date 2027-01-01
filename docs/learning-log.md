# 📓 Learning Log — Smart Doc Assistant

> Trả lời các câu 🧠 trong plan bằng **lời của chính em** (3–5 dòng/câu). Mentor chấm từ file này; sau này đây là tài liệu ôn phỏng vấn.
>
> Mỗi câu gồm: **Câu hỏi** → **Trả lời lần 1** (nguyên văn từ buổi review) → **Feedback mentor** → **Trả lời cuối** (em tự viết lại sau khi hiểu).

---

## S1-3 — DELETE document

### Q1. Contract của DELETE là gì?

**Trả lời lần 1:** DELETE "/api/v1/documents/{id}". 204 because empty body, 404 id not found, 400 bad request id type mismatch. Empty body.

**Feedback:** ✅ Đúng. 400 cho UUID sai format đã có sẵn trong `GlobalExceptionHandler`. Sau Q2, contract có thêm **409**.

**Trả lời cuối:**
DELETE "/api/v1/documents/{id}". 204 because empty body, 404 id not found, 400 bad request id type mismatch. Empty body. If try to delete a PROCESSING file, it will return 409 


---

### Q2. Document đang `PROCESSING` — cho xóa hay chặn?

**Trả lời lần 1:** I choose (b) 409 Conflict.

**Feedback:** 🟡 Lựa chọn tốt nhưng chưa có lý do. Nghĩ về: background job `save(READY)` sau khi record đã bị xóa → chuyện gì xảy ra? Vectors Python vừa ghi vào Qdrant → ai xóa?

**Trả lời cuối:**

409 because block DELETE method if the file is processing. Or save to stack and will be executed later
If the delete is allowed while the document is PROCESSING, the background job will call save(READY) after the record is gone, and as a result, file doesnt have document and become orphan."
The vectors Python just wrote to Qdrant will be orphan, because there is no document.
---

### Q3. Hai DELETE cùng id cùng lúc — mỗi bên nhận gì? Có vi phạm idempotency không?

**Trả lời lần 1:**
- Tuần tự: First DELETE return 204 and empty body. Second one return 404 not found.
- Đồng thời (`deleteById` khi id không còn): silently ignored.
- Idempotency: it is not a bug because its idempotency is defined by the state on the server which empty body (meet DELETE).

**Feedback:** 🟡 Kết luận đúng (`deleteById` không ném lỗi; 2 lần 204 không phải bug). Lý do lệch: idempotency **không liên quan body**. Định nghĩa (RFC 9110 §9.2.2): sau 1 hay N request, **trạng thái server như nhau**. Response được phép khác nhau (204 rồi 404). Từ khóa: *check-then-act race condition*.

**Trả lời cuối:**
Still get 204, deleteById will be silently ignored. Idempotency will not be violated, because it is defined by the state of the server 


---

### Q4. `@Transactional` bảo vệ gì? Xóa DB và xóa file — thứ tự nào an toàn hơn?

**Trả lời lần 1:**
- Transactional should put in service and protect the real object, it doesn't protect record.
- The second order is safer because after file is saved if DB record failed

**Feedback:** ❌ → 🟡 Phần đầu ngược: `@Transactional` bảo vệ **thao tác DB** (record) — commit hết hoặc rollback hết; **không** bảo vệ file disk, HTTP call, vectors Qdrant. Kết luận "thứ tự 2 an toàn hơn" đúng, nhưng câu lý do bị đứt. Trả lời 2 tình huống:
- Thứ tự 1 (xóa file → DB fail, rollback): `GET /documents/{id}` trả gì? User thấy document bình thường hay hỏng?
- Thứ tự 2 (DB commit → xóa file fail): user có thấy file rác không? Ai dọn được?

Nghiên cứu thêm: `TransactionSynchronization#afterCommit`, `@TransactionalEventListener(phase = AFTER_COMMIT)`.

**Trả lời cuối:**
Transactional should put in service and protect the DB record, doesnt protect file disk,...
First order, 200 because DB rollback, users still see files but if try to interact will have 500. Cant be restored unless backup
Second order, user cant see the junks and should have a logic to check if the file related to decide deleting. 
---

### Test cases S1-3 (liệt kê trước khi code)

> Format: *given … when DELETE … then status … và DB …* — ghi rõ tầng test (controller / service / DB). Ít nhất 4 case.

Service:
  S1. given repository findById returns a PROCESSING document, when the service's delete is called, then it throws <your 409 exception> and the repository delete is never called.
  S2. findById is empty → throw NotFoundException -> repository delete is never called
  S3. a READY document → repository delete is called
  S4. an ERROR document → repository delete is called

Controller:
  C1. given the service throws ConflictException, when DELETE /api/v1/documents/{id}, then status 409 and the body is a ProblemDetail with status = 409
  C2. service throws NotFoundException → give 404 status a Problem Detail with status = 404
  C3. service completes normally → 204 status and empty body
  C4. id = "abc" → convert fail to uuid -> give MethodArgumentTypeMismatchException and service is never called then give 400 status with a Problem Detail with status = 400 

---

## S3-3: pipeline async

> Các "Trả lời cuối", câu 🧠 và phần câu 4, 5, 6 bên dưới do Claude viết theo yêu cầu (01/01/2027), dùng để ôn.

### Khởi động (31/12/2026)

**1. Vì sao phải `AFTER_COMMIT`?**

**Trả lời lần 1:** Trước Commit là upload file, phải hoàn thành upload thì mới mở thread ở dưới để xử lý.

**Feedback:** 🟡 Commit không phải là "upload xong": file đã nằm trên disk từ trước. Thứ chưa xong là dòng trong DB. Thread nền dùng connection khác nên chỉ thấy dòng đã commit. Chạy sớm thì `UPDATE` trúng 0 dòng và document kẹt `PROCESSING`.

**Câu kiểm tra lại (commit thất bại sau khi publish event thì sao?):** IngestJob không chạy, DB không có gì, disk còn file thừa. ✅ Đúng cả ba ý.

**Trả lời cuối:**
Thread nền dùng connection khác, nên chỉ thấy dòng đã commit. Nếu chạy trước commit, `markReady` cập nhật 0 dòng, job tưởng document đã bị xóa và dọn vectors; sau đó request mới commit nên document kẹt `PROCESSING`. Chờ commit còn có lợi: transaction rollback thì job không chạy. File đã lưu vẫn nằm lại trên disk, vì `@Transactional` chỉ quản lý DB.


**2. Vì sao `IngestJob` không có `@Transactional`?**

**Trả lời lần 1:** Vì Transactional sẽ gom tất cả lệnh DB từ đầu đến cuối và nếu không thành công thì sẽ rollback. Nhưng lỗi thường đến từ việc file lỗi hoặc xử lý quá lâu nên sẽ không hợp lý nếu dùng transactional.

**Feedback:** 🟡 "Quá lâu" đúng hướng. Lý do chính: transaction giữ một connection DB suốt lúc chờ AI, mà pool mặc định chỉ có 10.

**Trả lời cuối:**
Transaction giữ một connection DB từ đầu đến cuối, kể cả lúc chỉ ngồi chờ AI vài phút. Pool mặc định có 10 connection, bị giữ hết thì request khác phải chờ. Vì vậy chỉ mở transaction ngắn trong `markReady`/`markError`. Bọc cả job cũng không giúp gì thêm: rollback không hoàn tác được vectors mà Python đã ghi.


**3. User xóa document giữa lúc ingest thì sao?**

**Trả lời lần 1:** Sau khi ingest thì sẽ kiểm tra lại lần nữa, nếu không có file ở DB thì sẽ xóa các vector tạo từ file đấy.

**Feedback:** 🟡 Kết quả đúng. Nhưng đó không phải "kiểm tra lại rồi mới ghi" mà là một câu `UPDATE … WHERE status = 'PROCESSING'`, trả về 0 dòng thì dọn vectors. Ngoài ra, xóa khi đang `PROCESSING` sẽ nhận 409.

**Trả lời cuối:**
Document đang `PROCESSING` thì `DELETE` trả 409. Nó chỉ xóa được khi đã chuyển sang `ERROR` trong lúc job còn chạy, ví dụ do watchdog (S7-B). Khi job xong, `markReady` là một câu `UPDATE … WHERE id = ? AND status = 'PROCESSING'`, trả về 0 dòng, nên record không sống lại và job xóa vectors vừa tạo.


### Câu 🧠 của S3-3

**App restart khi document đang `PROCESSING` thì document ra sao?**

**Trả lời:**
Kẹt ở `PROCESSING`. Job đang chạy và job đang chờ đều nằm trong RAM nên mất khi app tắt, và lúc khởi động lại không có gì chạy tiếp chúng. User cũng không xóa được vì nhận 409. Cách xử lý: watchdog quét document `PROCESSING` quá lâu và chuyển sang `ERROR` (S7-B).


**Queue đầy thì upload thứ N+1 nhận gì?**

**Trả lời:**
Vẫn nhận 202, vì file và record đã lưu xong trước khi giao việc. Pool từ chối job bằng `TaskRejectedException`, `IngestListener` bắt lỗi này và gọi `markError`. User gọi `GET /documents/{id}` sẽ thấy `ERROR` kèm "Server is busy, please upload again later".


---

## Gate S3 lần 1 (31/12/2026): 1/7, chưa qua (cần 5/7)

| # | Câu hỏi | Trả lời lần 1 | Điểm | Ý đúng cần nhớ |
|---|---|---|---|---|
| 1 | File `../../etc/passwd.pdf` lưu với tên gì? Dùng tên gốc thì gặp hai vấn đề nào? | Với tên Key. Có thể bị truy ngược đường dẫn disk, hoặc tên không đúng định dạng | 0,5 | Tên là UUID. `../` có thể ghi file ra ngoài thư mục lưu trữ; hai user gửi cùng tên thì đụng nhau |
| 2 | a) `.exe` đổi tên thành `.pdf`; b) file có `%PDF-` nhưng phần sau là rác | a) đây là file giả; b) Magic bytes | 0,5 | a) 400. b) 202, rồi Python trả 422 và document thành `ERROR` |
| 3 | Gửi nội dung file thay vì đường dẫn: được gì, mất gì? Vì sao `Resource`, không `byte[]`? | Sẽ hạn chế bị lỗ bảo mật đường dẫn | 0 | Hai service không cần chung ổ đĩa, đổi lại phải truyền file qua mạng. `Resource` đọc dần, `byte[]` nạp cả file vào RAM |
| 4 | `markError` lúc 10:00:00, `markReady` lúc 10:00:01 | Sẽ không tìm thấy file | 0 | Vẫn `ERROR`, `markReady` trả `false`. Kiểu `findById` → `save` thì `READY` ghi đè `ERROR` |
| 5 | 2 thread, queue 50, 60 upload cùng lúc | 2 đang chạy, 48 chờ, 10 bị từ chối | 0 | 2 chạy, 50 chờ, 8 bị từ chối (queue không tính job đang chạy). User vẫn nhận 202, gọi `GET` mới thấy `ERROR` |
| 6 | Gộp `@Async run()` vào chính listener | (bỏ trống) | 0 | `this.run()` không qua proxy, `@Async` mất tác dụng, upload bị treo tới khi AI xong |
| 7 | Vì sao `@Async` mà không phải RabbitMQ? | Chưa học RabbitMQ | 0 | Đơn giản, không thêm server. Nhược điểm: việc nằm trong RAM, app tắt là mất. Đổi khi có nhiều instance hoặc không được phép mất việc |

**Cần ôn trước lần 2:** kết quả và status của từng ca upload · conditional update và ghi đè · pool và queue · proxy của `@Async`.

**Trả lời cuối (câu 4, 5, 6):**

- **Câu 4:** Trạng thái cuối là `ERROR`. `markReady` chỉ cập nhật khi status còn là `PROCESSING`, mà lúc đó đã là `ERROR`, nên trúng 0 dòng và trả `false`. Nếu viết `findById` → `setStatus(READY)` → `save` mà không kiểm tra, kết quả đến muộn sẽ ghi đè `ERROR` thành `READY`.
- **Câu 5:** 2 job chạy, 50 job chờ, còn 60 − 52 = 8 job bị từ chối. Queue chỉ chứa job chưa có thread. User bị từ chối vẫn nhận 202 và chỉ biết khi gọi `GET` thấy `ERROR`.
- **Câu 6:** `@Async` hoạt động nhờ proxy bọc ngoài bean. `run(event)` trong cùng class là `this.run(event)`, không đi qua proxy, nên chạy luôn trên thread của request. Upload bị treo tới khi AI xong mà không có lỗi nào báo. Sửa bằng cách tách `run` sang bean khác (`IngestJob`).

