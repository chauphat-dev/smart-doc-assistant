# 🧭 Smart Doc Assistant — Implementation Plan v5 (Design Rationale)

> **Ngày tạo**: 2026-11-16 · **Thay thế**: `2026-11-01-implementation-plan-v4.md` (giữ lại làm lịch sử) · **Người thực thi**: mentee tự gõ code của dự án.

> **Khác biệt chính so với v4:** mọi lựa chọn thiết kế đều ghi rõ **vì sao chọn → phương án khác → cái giá phải trả → khi nào đổi ý**. v4 chỉ nói *làm gì*. v5 nói thêm *vì sao là cách này mà không phải cách khác*. Mã task (S1-4, S3-3, S7-2…) **giữ nguyên** như v4 để các file khác vẫn tra được.

**Goal:** MVP "kho tài liệu cá nhân có AI": upload PDF/TXT → embedding vào Qdrant → chat streaming có trích dẫn trang. Đây là **project 1/3** trong portfolio xin intern Backend.

**Tài liệu đi kèm:**
- `docs/learning/spring-boot-backend-va-fastapi.md` — khái niệm Spring / FastAPI / auth
- `docs/learning/backend-techstack.md` — Docker, Redis, Kafka, PostgreSQL sâu, Go
- `docs/learning/roadmap-swe-va-ai-engineer.md` — lộ trình dài hạn SWE + AI/ML
- `docs/learning-log.md` — câu trả lời 🧠 của em

---

## 0. Thay đổi so với v4

| Chuyện đã xảy ra từ 01/11 | Thay đổi trong v5 |
|---|---|
| Em muốn biết **vì sao** dùng thiết kế này và **đánh đổi** là gì | Thêm mục 1 (cách đọc một quyết định) + 35 khối quyết định `D01…D35` gắn vào từng sprint |
| Mentor mode đã nới (11/11): giải thích thẳng, snippet ngắn được phép | Bỏ luật "plan không chứa code" và "không có Hint 4". Chỗ ❓ giờ có **đề xuất của anh kèm lý do**; em vẫn là người chốt |
| Em dời **S1-4** (Testing Bootcamp) và **S1-5** (trả nợ + CI) xuống cuối (04/11) | Hai task này nằm ở **S7-A**, ngay sau MVP. Riêng 1 test chạm DB thật được kéo lên S3-3 (lý do ở D23) |
| Em chốt làm **auth sau `v0.1.0`** (15/11) | Thêm **S7-C Auth** (~1.5 tuần) — D35 |
| S1-3 DELETE đã xong và commit | Cập nhật hiện trạng (mục 5) |
| S2 đang làm dở: script chạy được, **3 quyết định contract chưa ghi** | S2 kéo dài tới 20/11; D15–D17 liệt kê sẵn phương án để em chốt |
| Cộng dồn: S2 trễ ~3 ngày, +1 tuần S7-A, +1.5 tuần auth, nghỉ Tết | MVP dời **31/12 → 03/01/2027**; v1.0 dời **24/01 → 19/02/2027**. Xem mục 6 |

---

## 1. Cách đọc một quyết định thiết kế

Không có thiết kế "đúng". Chỉ có thiết kế **hợp với ràng buộc hiện tại**, và mỗi lựa chọn đều phải trả giá ở đâu đó. Người phỏng vấn không chấm việc em chọn A hay B — họ chấm việc em có biết **cái giá của A** hay không.

Mỗi khối quyết định trong plan có 4 dòng:

| Dòng | Câu hỏi nó trả lời |
|---|---|
| **Vì sao** | Vấn đề gì buộc phải chọn? Ràng buộc nào quyết định? |
| **Phương án khác** | Còn cách nào nữa? (Luôn có ít nhất 1) |
| **Đánh đổi** | Chọn cách này thì mất gì, rủi ro gì mới xuất hiện? |
| **Đổi ý khi** | Điều kiện nào thay đổi thì quyết định này hết đúng? |

Trạng thái: ✅ **đã chốt** (đang nằm trong code hoặc đã thống nhất) · ❓ **em chốt** (anh có đề xuất, em quyết và ghi lý do vào learning log).

### 6 nguyên tắc lặp đi lặp lại trong project này

Hầu hết 35 quyết định bên dưới chỉ là 6 ý này áp dụng vào tình huống khác nhau. Thuộc 6 ý này thì tự suy ra được phần lớn câu trả lời.

| # | Nguyên tắc | Ý nghĩa | Xuất hiện ở |
|---|---|---|---|
| **P1** | **Rác vô hình tốt hơn hỏng hóc nhìn thấy được** | Khi 2 bước không nằm chung 1 transaction, xếp thứ tự sao cho nếu bước sau fail thì thứ còn sót lại là *rác user không thấy* (file mồ côi), không phải *dữ liệu hỏng user đụng vào* (record trỏ tới file không tồn tại) | D12, D21, D26 |
| **P2** | **Một nguồn sự thật** | Mỗi loại dữ liệu chỉ có 1 nơi là "thật". Nơi khác là bản dẫn xuất, dựng lại được | D04, D16 |
| **P3** | **Idempotent thì mới retry được** | Gọi 1 lần hay N lần cho cùng kết quả → an toàn khi timeout, retry, chạy lại | D14, D24, D33 |
| **P4** | **Đơn giản trước, nhưng biết nó vỡ ở đâu** | Chọn cách ít bộ phận nhất *và* ghi rõ điểm vỡ + cách nâng cấp | D02, D20, D22 |
| **P5** | **Một cửa vào** | Mọi request từ ngoài đi qua 1 chỗ: validate, auth, log, giới hạn đặt ở đó | D28, D35 |
| **P6** | **Chuyển trạng thái phải có điều kiện** | Không ghi đè mù. `PROCESSING → READY` chỉ thành công nếu hiện tại *đúng là* `PROCESSING` | D11, D23, D34 |

---

## 2. Kiến trúc và 10 quyết định nền

```mermaid
flowchart LR
    U["Browser / curl"] -->|"REST + SSE :8080"| J["Java Spring Boot<br/>metadata · orchestrate"]
    J -->|"JPA"| PG[("PostgreSQL 18<br/>document · conversation · chat_message")]
    J -->|"save / delete"| D[("Disk<br/>file gốc, tên = UUID")]
    J -->|"HTTP :8000<br/>ingest · chat · xóa vectors"| P["Python FastAPI<br/>parse · chunk · embed · RAG"]
    D -.->|"❓ D17: path chung hay gửi bytes"| P
    P -->|"upsert / search"| Q[("Qdrant<br/>vectors + payload")]
    P -->|"embed / generate"| G["Gemini API"]
```

**Tech Stack:** Java 25 · Spring Boot 4.1.1 · PostgreSQL 18 · Qdrant v1.19.1 · Python FastAPI · `google-genai` · Gemini (chat + `gemini-embedding-001`).

### D01 · Hai service: Java (nghiệp vụ) + Python (AI) ✅
- **Vì sao:** thư viện AI (parser PDF, SDK model, vector client) ra bản Python trước và đầy đủ nhất; còn vị trí em nhắm tới là backend Java. Tách ra thì mỗi bên dùng đúng thế mạnh, và em được học phần khó nhất của backend thật: 2 process nói chuyện qua mạng.
- **Phương án khác:** (a) một app Java dùng Spring AI / LangChain4j; (b) một app Python FastAPI làm tất cả.
- **Đánh đổi:** thêm 1 chặng mạng (chậm hơn, có thể timeout); **không có transaction xuyên 2 service**; contract có thể lệch nhau; phải chạy và deploy 2 thứ. Mọi rủi ro R2, R5, R6 đều sinh ra từ quyết định này.
- **Đổi ý khi:** nếu đây là sản phẩm thật cho ít user và 1 người làm, phương án (a) là lựa chọn thực dụng hơn. Hãy nói thẳng điều này khi phỏng vấn: *"em tách để học giao tiếp giữa service; với quy mô này monolith là đủ"*. Câu đó được điểm cao hơn là bảo vệ microservice.

### D02 · Java gọi Python bằng HTTP đồng bộ ✅
- **Vì sao:** chỉ có 1 bên gọi và 1 bên nhận; debug được bằng `curl`; không phải vận hành thêm broker (P4).
- **Phương án khác:** message queue (Kafka / RabbitMQ / Redis Streams); gRPC; bảng job trong Postgres.
- **Đánh đổi:** Python chết thì Java fail ngay (hai bên dính nhau về availability); job ingest chỉ nằm trong RAM của Java → restart là mất (R2); không có retry bền vững, không có backpressure ngoài kích thước thread pool.
- **Đổi ý khi:** cần nhiều worker ingest, cần job sống sót qua restart, hoặc có nhiều service cùng quan tâm 1 sự kiện → queue. Đây chính là bài toán của project 2 (xem `backend-techstack.md` mục Kafka).

### D03 · PostgreSQL + Qdrant (không dùng pgvector) ✅
- **Vì sao:** vector DB chuyên dụng có lọc payload khi search, index HNSW cấu hình được, dashboard xem trực tiếp points — dễ học RAG. Thêm nữa: giữ 2 kho nhất quán là kỹ năng backend đáng học.
- **Phương án khác:** extension `pgvector` ngay trong Postgres.
- **Đánh đổi:** 2 kho **không chung transaction** → phải tự lo thứ tự ghi/xóa, vector mồ côi, ingest idempotent (D14, D26). Thêm 1 container phải chạy, backup, giám sát.
- **Đổi ý khi:** dưới vài triệu vector thì `pgvector` đủ nhanh và xóa document + vectors được trong **một** transaction. Với sản phẩm nhỏ ngoài đời, `pgvector` thường là lựa chọn đúng hơn. Đây là ứng viên ADR số 1.

### D04 · Nguồn sự thật: Postgres + file gốc. Qdrant là dữ liệu dẫn xuất ✅
- **Vì sao:** vectors luôn dựng lại được từ file gốc (chạy lại ingest). Vậy khi 2 kho lệch nhau, luật rất rõ: **tin Postgres**, sửa Qdrant (P2).
- **Phương án khác:** coi Qdrant payload là nơi giữ thông tin document.
- **Đánh đổi:** phải giữ file gốc mãi (tốn disk); đổi embedding model = re-embed toàn bộ (em đã ghi điều này trong `NOTES.md`).
- **Đổi ý khi:** gần như không. Đây là nền cho D16 và D26.

### D05 · Schema chỉ do Flyway, `ddl-auto: validate` ✅
- **Vì sao:** schema là code — có lịch sử, review được, máy nào chạy cũng ra đúng 1 kết quả. `ddl-auto: update` đoán thay đổi, không xóa cột, không đổi tên an toàn, và không ai biết DB production đang ở trạng thái nào.
- **Phương án khác:** `ddl-auto: update`; Liquibase.
- **Đánh đổi:** mỗi thay đổi entity phải viết thêm 1 file SQL; **không bao giờ được sửa migration đã chạy** (checksum lệch → app không khởi động) — sai thì viết migration mới để sửa.
- **Đổi ý khi:** không. Prototype 1 buổi thì `update` cũng được; có dữ liệu thật thì không.

### D06 · Entity không ra khỏi service — DTO `record` + MapStruct ✅
- **Vì sao:** (1) API không bị buộc vào schema — đổi cột không làm vỡ client; (2) không lộ `filePath`; (3) transaction đóng khi service return, nên Jackson đụng field lazy của entity sẽ lỗi.
- **Phương án khác:** trả thẳng entity + `@JsonIgnore`; map bằng tay; ModelMapper (reflection lúc chạy).
- **Đánh đổi:** thêm class và thêm bước map. MapStruct sinh code lúc compile nên lỗi mapping hiện ra sớm, nhưng phụ thuộc annotation processor — đúng cái em đã dính khi IDE ghi đè `target/classes`.
- **Đổi ý khi:** không, với API public.

### D07 · Khóa chính UUID ✅
- **Vì sao:** không đoán được id kế tiếp (`/documents/124` sau `/documents/123`); sinh được ở app trước khi INSERT; dùng làm tên file (D19) và id bên Qdrant mà không lo trùng.
- **Phương án khác:** `BIGINT` identity/sequence.
- **Đánh đổi:** 16 byte thay vì 8; UUID v4 ngẫu nhiên → INSERT rải khắp B-tree index, bảng lớn sẽ chậm hơn id tăng dần; khó đọc khi debug.
- **Đổi ý khi:** bảng tới hàng chục triệu dòng → UUID v7 (sắp theo thời gian; PostgreSQL 18 có sẵn `uuidv7()`), hoặc id số nội bộ + UUID public.

### D08 · Lỗi trả về theo `ProblemDetail` (RFC 9457), gom ở một handler ✅
- **Vì sao:** một format lỗi cho mọi endpoint, client viết 1 lần; là chuẩn nên không phải tự nghĩ.
- **Phương án khác:** tự định nghĩa `{code, message}`; để Spring trả trang lỗi mặc định.
- **Đánh đổi:** lỗi ném ra trong Filter (trước `DispatcherServlet`) **không** đi qua handler này — sẽ gặp lại ở auth (D35). Phải cẩn thận để `detail` không lộ thông tin nội bộ.
- **Đổi ý khi:** không.

### D09 · Lọc bằng `Specification`, phân trang kiểu offset ✅
- **Vì sao:** số bộ lọc tùy chọn tăng thì số tổ hợp tăng theo cấp nhân — `Specification` ghép điều kiện động thay vì viết `findByStatusAndType`, `findByStatus`, `findByType`… Offset dễ làm, nhảy thẳng tới trang N được.
- **Phương án khác:** derived query; `@Query` tay; phân trang keyset (cursor).
- **Đánh đổi:** `Specification` khó nhìn ra câu SQL thật. Offset: `OFFSET 100000` vẫn phải đọc rồi bỏ 100000 dòng; thêm 1 câu `COUNT` mỗi lần; có INSERT xen giữa thì trang bị lệch (thấy trùng hoặc sót dòng).
- **Đổi ý khi:** danh sách dài và chỉ cuộn tiếp (chat history) → keyset. Áp dụng ở D30.

### D10 · Dùng Gemini API (hosted), không chạy model local ✅
- **Vì sao:** không cần GPU; có free tier; chất lượng embedding và sinh văn bản tốt hơn model chạy được trên laptop.
- **Phương án khác:** model local qua Ollama; nhà cung cấp khác.
- **Đánh đổi:** **nội dung tài liệu của user rời khỏi máy** (vấn đề privacy thật, phải nói rõ trong README); bị giới hạn rate; phụ thuộc mạng; đổi embedding model = re-embed toàn bộ, và vector của 2 model khác nhau không so sánh được với nhau.
- **Đổi ý khi:** tài liệu nhạy cảm, hoặc chi phí vượt ngân sách. Giữ code gọi model sau 1 interface nhỏ trong Python để đổi được.

---

## 3. Luật làm việc cá nhân

1. **Test-first:** viết test **đỏ** → code cho **xanh** → refactor. Test do em gõ.
2. **Compile ≠ Done:** task xong khi có **test chứng minh hành vi** + chạy đủ lệnh trong ✅ DoD.
3. **Checklist copy-paste:** nhân code ra N file → đọc lại từng file, `grep` tên class gốc ở các file đích.
4. **Khi bí:** hỏi thẳng. Mentor giải thích trực tiếp, đưa snippet ngắn, chỉ dòng sai. Em vẫn **tự gõ code của dự án**; mentor chỉ viết cả class khi em yêu cầu rõ.
5. **Learning log:** câu 🧠 trả lời 3–5 dòng vào `docs/learning-log.md`. Mỗi câu trả lời phải có vế *"nếu không làm thì vỡ chỗ nào"*.
6. **Mỗi quyết định ❓ em chốt → 4 dòng** (vì sao / phương án khác / đánh đổi / đổi ý khi) vào learning log. Cuối project, các khối này thành file ADR (S7-5) gần như không phải viết lại.
7. **Git flow:** 1 sprint = 1 branch `feature/<tên>` = 1 PR. Commit nhỏ, conventional commits. PR ghi *What / Why / How tested*.
8. **🚪 Ownership Gate:** nhắn `ownership check S<n>` → 5–7 câu về code của em, không mở code. ≥ 5/7 thì merge. Từ v5, ít nhất 2 câu sẽ hỏi về **đánh đổi** của một quyết định trong sprint đó.

---

## 4. Global Constraints và rủi ro

- Layered: `controllers/` → `services/` (`@Transactional` chỉ ở đây) → `repositories/`. Entity không ra khỏi service (D06).
- REST: 200 / 201 + `Location` / 202 / 204 / 400 / 404 / 409; lỗi qua `@RestControllerAdvice` + `ProblemDetail` (D08); không `catch (Exception e)` lỏng.
- Không lộ `filePath`, cờ hệ thống, ID nội bộ không cần thiết.
- Upload ≤ **20MB**, chỉ PDF + TXT. Cổng bind `127.0.0.1`: Java 8080 · Python 8000 · Postgres 5432 · Qdrant 6333/6334.
- Schema chỉ do Flyway (D05). API key chỉ ở env / `.env` (gitignored).

| # | Rủi ro | Ứng xử đúng | Task | Quyết định |
|---|---|---|---|---|
| R1 | File 0 byte / `.pdf` giả | 400 rõ ràng | S3-2 | D19 |
| R2 | Ingest crash → kẹt `PROCESSING` | Async bắt mọi lỗi → `ERROR`; watchdog dọn | S3-3, S7-2 | D22, D34 |
| R3 | Filename chứa `../` | Tên file trên disk = UUID | S3-2 | D19 |
| R4 | List kéo theo `chunks` (N+1) | DTO list không có chunks | S1-2 ✅ | D06 |
| R5 | Client ngắt SSE giữa chừng | Hủy call sang Python, không leak connection | S5-3 | D29 |
| R6 | DELETE / watchdog chạy trong lúc ingest cập nhật status | Không "hồi sinh" record đã xóa; không lost update | S3-3 | D23 |
| **R7** *(mới)* | Xóa document nhưng vectors/file còn sót | User tưởng đã xóa, dữ liệu vẫn nằm đó | S4-3 | D26 |

---

## 5. Hiện trạng (chốt 2026-11-16)

**Xong ✅:** S0 · S1-1 (GET detail) · S1-2 (list + filter + pagination) · `equals/hashCode` proxy-safe · **S1-3 DELETE** (409 khi `PROCESSING`, có `DocumentServiceImplementationTest` + `DocumentControllerTest`).

**Đang làm 🔶:** S2 RAG Spike — `spike_rag.py` chạy được, đã có 3 câu hỏi kiểm thử và ghi chú thí nghiệm (ligature, uuid5, task type). **Còn thiếu:** 3 quyết định contract D15–D17 và Gate S2.

**Dời xuống S7-A (em quyết ngày 04/11):** S1-4 Testing Bootcamp · S1-5 trả nợ + CI. Danh sách nợ: `getClassLazy` + `BaseEntity`; test entity equality; allowlist `?sort=` + `max-page-size`; `PagedModel`; viết lại controller test bằng tay; Testcontainers; CI.

**Hai việc phải kiểm chứng trước khi S3 lưu dữ liệu thật:**
- **Volume Postgres 18.** Image `postgres:18` đặt dữ liệu ở `/var/lib/postgresql/18/docker`, còn compose đang mount volume vào `/var/lib/postgresql/data`. Kiểm tra bằng cách: tạo 1 bảng thử → `docker compose down` → `docker compose up -d` → bảng còn không? Nếu mất, đổi mount thành `/var/lib/postgresql`. Ghi kết luận vào learning log.
- **`deleteById` hiện là check-then-act** (`findById` → kiểm tra status → `delete`). Hôm nay chưa sao vì chưa có ai đổi status song song. Từ S3-3 thì có. Xem D23.

---

## 6. Lộ trình và timeline

> **Giả định:** ~15 giờ/tuần, 1 "ngày" trong plan ≈ 4 giờ tập trung. Trùng lịch thi → **đẩy lịch sang phải, không cắt DoD test**.

```mermaid
gantt
    dateFormat YYYY-MM-DD
    axisFormat %d/%m
    section Phase A — MVP
    S2 RAG Spike (phần còn lại)   :s2, 2026-11-16, 5d
    S3 Upload + Async             :s3, after s2, 10d
    S4 AI Service + nối thật      :s4, after s3, 10d
    S5 Chat SSE                   :s5, after s4, 13d
    S6 MVP Release v0.1           :s6, after s5, 11d
    section Phase B — v1.0
    S7-A Testing + trả nợ + CI    :s7a, 2027-01-04, 7d
    S7-B Production-ready         :s7b, after s7a, 21d
    S7-C Auth (phần 1)            :s7c1, 2027-02-01, 4d
    Nghỉ Tết                      :crit, tet, 2027-02-05, 8d
    S7-C Auth (phần 2)            :s7c2, 2027-02-13, 6d
```

| Mốc | v4 | **v5** | Ý nghĩa |
|---|---|---|---|
| 🏁 MVP `v0.1.0` | 31/12/2026 | **03/01/2027** | Upload → chat streaming có trích dẫn, chạy bằng 1 lệnh `docker compose` |
| 🏆 `v1.0.0` | 24/01/2027 | **19/02/2027** | Bản đưa vào CV: test đầy đủ, CI, resilience, observability, auth, ADR, số liệu đo |
| ➡️ Project 2 | trước Tết | **sau Tết (~22/02/2027)** | Go + Redis + Kafka — xem `roadmap-swe-va-ai-engineer.md` |

**Vì sao v1.0 trễ 4 tuần:** +1 tuần cho S7-A (trước đây nằm trong S1), +1.5 tuần auth (mới), ~3 ngày S2 trễ, 1 tuần Tết.

**Nếu em muốn giữ mốc "xong trước Tết":** dời auth sang project 2 (viết auth bằng Go). *Được:* đúng hạn, vẫn học auth. *Mất:* project 1 không có khái niệm user — khi phỏng vấn sẽ bị hỏi "ai cũng đọc được tài liệu của nhau à?". Anh nghiêng về giữ auth ở project 1.

---

# Phase A — MVP

## Sprint 1 — đã xong, ghi lại quyết định

### D11 · DELETE trả 409 khi document đang `PROCESSING` ✅
- **Vì sao:** chưa có cơ chế hủy job đang chạy. Nếu cho xóa, job nền vẫn chạy tiếp: ghi vectors vào Qdrant cho một document không còn tồn tại, rồi `save(READY)` có thể chèn lại record (R6).
- **Phương án khác:** (a) cho xóa + hủy job; (b) đánh dấu `DELETING`, dọn sau khi job xong — ý em tự nghĩ ra trong learning log, tên gọi là *deferred deletion / tombstone*.
- **Đánh đổi:** user phải chờ. Nghiêm trọng hơn: document **kẹt** `PROCESSING` (R2) thì **không xóa được** cho tới khi có watchdog (S7-2). Tức là D11 phụ thuộc D34.
- **Đổi ý khi:** ingest lâu tới mức user muốn hủy → phương án (b).

### D12 · Việc ngoài DB (xóa file, xóa vectors) chạy **sau khi commit** ✅
- **Vì sao:** `@Transactional` chỉ rollback được câu lệnh SQL. Xóa file trước rồi DB rollback → record còn nhưng file mất = hỏng hóc user nhìn thấy (P1).
- **Phương án khác:** làm việc ngoài DB ngay trong transaction.
- **Đánh đổi:** commit xong mà xóa file fail → file mồ côi. User không thấy, nhưng disk đầy dần nếu không có job dọn.
- **Đổi ý khi:** cần đảm bảo chắc chắn → *outbox pattern* (ghi "việc cần làm" vào 1 bảng trong cùng transaction, worker đọc bảng đó và thực hiện, retry tới khi xong).

**🚪 Gate S1** chạy cùng lúc với Gate S2 (đừng quên câu C1 còn nợ: gỡ handler có và không có `@ResponseStatus` thì khác gì).

---

## Sprint 2 — RAG Spike (phần còn lại) · → 2026-11-20

**Mục tiêu:** hiểu RAG bằng tay và **ra 3 quyết định contract** trước khi viết dòng Java nào cho upload.

**Việc còn lại:**
1. Hoàn tất thí nghiệm trong `NOTES.md`: k=3 vs k=8 · chunk nhỏ vs lớn · có/không overlap · ngưỡng score "không liên quan". Mỗi thí nghiệm ghi 1 dòng kết luận, không cần tối ưu thêm.
2. Chốt D15, D16, D17 — mỗi cái 4 dòng trong `NOTES.md`.
3. Gate S2.

### D13 · Chunk theo trang, kích thước cố định + overlap ✅
- **Vì sao:** yêu cầu sản phẩm là **trích dẫn đúng trang**. Chunk không vượt ranh giới trang thì số trang luôn chính xác và code đơn giản.
- **Phương án khác:** chunk xuyên trang (ghi dải trang); chunk theo ngữ nghĩa (tách theo tiêu đề/đoạn).
- **Đánh đổi:** câu bị cắt đôi ở cuối trang; overlap ở mép trang vô dụng — em đã tự ghi nhận trong `NOTES.md`. Câu hỏi cần ghép 2 trang sẽ trả lời kém hơn.
- **Đổi ý khi:** đo thấy nhiều câu trả lời sai vì ngữ cảnh đứt ở mép trang. Chưa đo thì chưa đổi.

### D14 · Point ID tất định (`uuid5` từ `document_id` + `chunk_index`) ✅
- **Vì sao:** chạy ingest 2 lần phải ra cùng kết quả (P3). `uuid4` ngẫu nhiên → mỗi lần chạy nhân đôi số points. Em đã tự tìm ra điều này.
- **Phương án khác:** `uuid4` + luôn xóa hết points cũ trước khi ghi.
- **Đánh đổi:** nếu lần ingest sau ra **ít** chunk hơn (đổi chunk size), các chunk thừa của lần trước vẫn nằm lại. Vì vậy S4-1 vẫn cần "xóa theo `document_id` rồi upsert".
- **Đổi ý khi:** không.

### D15 · ❓ Python trả gì cho Java sau ingest
| Phương án | Được | Mất |
|---|---|---|
| **A. Chỉ `chunkCount`** | Contract nhỏ nhất; Java không cần biết chunk là gì | Java không trả lời được "chunk nào ở trang nào" bằng SQL |
| B. Metadata từng chunk | Java lưu được bảng chunk | Payload lớn; phải giữ 2 nơi đồng bộ (vi phạm P2) |

**Đề xuất của anh: A.** Java chỉ cần biết "xong chưa, được bao nhiêu chunk". Đi kèm với D16-A.

### D16 · ❓ Bảng `document_chunk` trong Postgres
| Phương án | Được | Mất |
|---|---|---|
| **A. Bỏ bảng**, chỉ giữ `document.chunk_count` | Một nguồn sự thật cho chunk (Qdrant payload); bớt 1 entity, 1 bước ghi | Muốn xem chunk phải hỏi Qdrant; cần 1 migration `DROP TABLE` |
| B. Giữ nguyên | Truy vấn chunk bằng SQL; `ON DELETE CASCADE` dọn tự động | Ghi 2 nơi cho cùng dữ liệu → có thể lệch; ingest lại phải đồng bộ cả 2 |
| C. Thu gọn (chỉ `vector_id`, `page_number`) | Biết chính xác id cần xóa bên Qdrant | Vẫn là ghi 2 nơi; xóa theo filter `document_id` đã đủ rồi |

**Đề xuất của anh: A.** Lý do: D04 — vectors và payload dựng lại được từ file gốc, nên không cần bản sao trong Postgres. Nếu chọn A, viết `V2__drop_document_chunk.sql` ở S3-1 và xóa entity `DocumentChunk`.

### D17 · ❓ Chuyển file cho Python: đường dẫn chung hay gửi bytes
| Phương án | Được | Mất |
|---|---|---|
| A. Đường dẫn chung (shared volume) | Không copy file; file lớn vẫn rẻ | 2 service phải thấy chung 1 disk → dính nhau khi deploy; Python nhận path từ request = nguy cơ đọc file tùy ý nếu không ràng buộc |
| **B. Java gửi bytes (multipart)** | Python stateless, không cần volume chung; chạy được trên 2 máy khác nhau; Docker compose đơn giản hơn | Copy tối đa 20MB qua HTTP mỗi lần ingest; tốn RAM 2 bên; ảnh hưởng read timeout |
| C. Object storage (MinIO/S3) + URL ký sẵn | Cách làm production: cả 2 bên stateless, file lớn vẫn ổn | Thêm 1 service phải chạy và học — quá tay cho MVP |

**Đề xuất của anh: B.** Giới hạn 20MB làm cái giá của B rất nhỏ, đổi lại bỏ được hẳn 1 ràng buộc về deploy. Nếu chọn A thì Java gửi **khóa file** (UUID), không gửi đường dẫn tuyệt đối. C là câu trả lời cho "nếu file 2GB thì sao?".

**🧠** Vì sao cosine? Vector câu hỏi và chunk sinh từ 2 model khác nhau thì sao? Vì sao chunk phải giữ số trang?

**✅ DoD:** 3 câu hỏi kiểm thử đúng + đúng trang (đã có) · `NOTES.md` có kết luận thí nghiệm + D15–D17 mỗi cái 4 dòng.

**Commit:** `feat(spike): standalone RAG proof-of-concept with experiment notes` · **🚪 Gate S1 + S2**

---

## Sprint 3 — Upload + pipeline async (Java, AI còn là stub) · 2026-11-21 → 11-30

📚 Đọc trước: `spring-boot-backend-va-fastapi.md` phần 4.2 (transaction, locking) và 10.1 (async).

```mermaid
stateDiagram-v2
    [*] --> PROCESSING: POST upload → 202
    PROCESSING --> READY: ingest OK + chunkCount
    PROCESSING --> ERROR: ingest lỗi / timeout (R2)
    PROCESSING --> ERROR: watchdog — kẹt quá X phút (S7-2)
    READY --> [*]: DELETE → 204
    ERROR --> [*]: DELETE → 204
    PROCESSING --> PROCESSING: DELETE → 409 (D11)
```

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant Ctl as DocumentController
    participant Svc as DocumentService
    participant FS as FileStorage
    participant DB as PostgreSQL
    participant Ex as Async executor
    participant AI as AiServiceClient

    C->>Ctl: POST /api/v1/documents (multipart)
    Ctl->>Svc: upload(file, title)
    Svc->>Svc: validate — rỗng · ≤ 20MB · MIME · magic bytes (D19)
    Svc->>FS: lưu file, tên = UUID (D21: file trước)
    Svc->>DB: INSERT status = PROCESSING
    Note over Svc,DB: COMMIT
    Svc-)Ex: bắt đầu ingest — chỉ SAU commit (D22)
    Svc-->>Ctl: Response DTO
    Ctl-->>C: 202 Accepted + Location (D18)
    Ex->>AI: ingest(documentId, ...)
    alt thành công
        AI-->>Ex: chunkCount
        Ex->>DB: UPDATE … WHERE status = PROCESSING → READY (D23)
    else exception / timeout
        Ex->>DB: UPDATE … WHERE status = PROCESSING → ERROR
    end
```

### S3-1: Contract Java → AI Service + Storage

**Việc:** interface `AiServiceClient` theo D15/D17; stub luôn thành công, bật bằng `@Profile("stub")` (D25). Interface `FileStorage` (save / delete / load) + implementation local disk (D20). Migration `V2` nếu D16 chọn A hoặc C.

**🔑** `@HttpExchange` / HTTP Interface clients · `@Profile` · ports & adapters

**Commit:** `feat: ai service client contract and file storage abstraction`

### D20 · File gốc nằm trên local disk, sau interface `FileStorage` ✅
- **Vì sao:** không thêm hạ tầng (P4). Interface giúp đổi sang S3/MinIO sau này mà không sửa service.
- **Phương án khác:** lưu BLOB trong Postgres; object storage.
- **Đánh đổi:** chạy 2 instance Java thì instance B không thấy file instance A lưu → **không scale ngang được**; backup DB không gồm file; container bị xóa mà không có volume là mất.
- **Đổi ý khi:** cần ≥ 2 instance hoặc deploy lên cloud → object storage. BLOB trong DB cho transaction thật nhưng làm DB phình to và backup chậm.

### S3-2: `POST /api/v1/documents` — multipart upload

**Việc:** `multipart/form-data` (`file`, `title` tùy chọn) → **202** + `Location` + body `status=PROCESSING`. Validate trước khi chạm disk. Map `MaxUploadSizeExceededException` sang 413.

**🔑** `MultipartFile` · `spring.servlet.multipart.*` · `MaxUploadSizeExceededException` · magic bytes · `413 Content Too Large`

### D18 · Upload trả **202 Accepted**, client tự hỏi lại trạng thái ✅
- **Vì sao:** ingest mất vài giây tới vài phút (gọi API embedding nhiều lần). Giữ request HTTP mở suốt thời gian đó sẽ chiếm 1 thread, dễ dính timeout của client/proxy, và mất kết nối là mất luôn kết quả.
- **Phương án khác:** (a) 201 sau khi ingest xong (đồng bộ); (b) 202 + server đẩy trạng thái qua SSE/WebSocket; (c) webhook.
- **Đánh đổi:** client phức tạp hơn (phải polling); phải có mô hình trạng thái + trạng thái lỗi; "upload thành công" không còn nghĩa là "dùng được ngay".
- **Đổi ý khi:** ingest luôn < 1 giây → (a) đơn giản hơn. Cần cập nhật tức thì cho nhiều document → (b).
- *Vì sao 202 mà không phải 201:* resource document **đã** được tạo nên 201 cũng có lý. 202 nói thật hơn về việc "chưa xử lý xong". Biết tranh luận cả 2 phía là đủ.

### D19 · Validate nhiều lớp + tên file trên disk = UUID ✅
- **Vì sao:** `Content-Type` và phần mở rộng do client gửi — **không tin được**. Magic bytes kiểm tra nội dung thật (R1). Tên gốc có thể chứa `../` → không bao giờ dùng nó làm đường dẫn (R3).
- **Phương án khác:** tin `Content-Type`; làm sạch tên file rồi dùng.
- **Đánh đổi:** magic bytes chỉ xem vài byte đầu — header PDF hợp lệ **không** có nghĩa là PDF đọc được hay an toàn; lỗi parse thật sự chỉ lộ ra ở Python → phải về `ERROR` có message rõ. Tên UUID thì cần DB để biết file nào của ai.
- **Đổi ý khi:** không. "Làm sạch tên file" là cách dễ sai nhất trong bảo mật upload.

### D21 · Thứ tự: lưu file **trước**, INSERT **sau** ✅
- **Vì sao:** P1. File lưu xong mà INSERT fail → file mồ côi (vô hình). Ngược lại: INSERT xong mà lưu file fail → record trỏ tới file không tồn tại, ingest sẽ lỗi khó hiểu.
- **Phương án khác:** INSERT trước; hoặc INSERT → lưu file → nếu fail thì ném exception để rollback (cũng ổn, vì lúc này file chưa tồn tại).
- **Đánh đổi:** cần job dọn file mồ côi (so danh sách file trên disk với DB).
- **Đổi ý khi:** chuyển sang object storage có lifecycle rule tự xóa file chưa được xác nhận.

**🧠** File `.txt` 1GB đổi đuôi `.pdf` bị chặn ở lớp nào?

**✅ DoD:** Test: hợp lệ → 202 + record `PROCESSING` + file tồn tại · rỗng → 400 · quá lớn → 413 · `.pdf` giả → 400 · JSON không có `filePath`.

**Commit:** `feat: multipart upload with validation (size, type, magic bytes)`

### S3-3: Pipeline async PROCESSING → READY / ERROR (+ R6)

**Việc:** sau commit → thread nền gọi `AiServiceClient.ingest` → `READY` + `chunkCount` hoặc `ERROR` + `errorMessage`. Executor riêng có tên, giới hạn pool + queue. Tránh bẫy self-invocation của `@Async`.

**Không gọi Python bên trong `@Transactional`.** Transaction mở = giữ 1 connection của pool. Ingest chạy vài phút → vài job là hết pool, cả app đứng chờ connection. Thứ tự đúng: gọi Python (không transaction) → có kết quả → mở transaction ngắn chỉ để `UPDATE` status.

**🔑** `@EnableAsync` · `ThreadPoolTaskExecutor` · `@TransactionalEventListener(phase = AFTER_COMMIT)` · `@Modifying` · `@Version` · Awaitility

### D22 · Async chạy trong process (`@Async` + executor có giới hạn), bắt đầu sau commit ✅
- **Vì sao:** ít bộ phận nhất (P4). Bắt đầu sau commit vì thread nền dùng connection khác — nếu chạy trước commit, nó có thể không thấy record vừa INSERT.
- **Phương án khác:** (a) bảng job trong Postgres + worker dùng `SELECT … FOR UPDATE SKIP LOCKED`; (b) message broker (Kafka, RabbitMQ).
- **Đánh đổi:** (1) job nằm trong RAM — app restart là mất, document kẹt `PROCESSING` (R2); (2) app chết **giữa** commit và lúc giao việc → job không bao giờ chạy, vì commit và giao việc không nguyên tử; (3) queue đầy thì hoặc từ chối, hoặc chạy ngay trên thread của request (`CallerRunsPolicy`) làm upload chậm lại.
- **Đổi ý khi:** không chấp nhận mất job → (a) là bước tiếp theo rẻ nhất, vì "tạo job" nằm chung transaction với INSERT document. Cần nhiều worker trên nhiều máy → (b).

### D23 · ❓ Chống R6: conditional update hay `@Version`
| Phương án | Cách hoạt động | Được | Mất |
|---|---|---|---|
| **A. Conditional update** | `UPDATE document SET status = 'READY' … WHERE id = ? AND status = 'PROCESSING'` rồi xem số dòng bị ảnh hưởng | 1 câu lệnh = nguyên tử; đúng bản chất máy trạng thái (P6); record đã xóa → 0 dòng, không "hồi sinh" | Bỏ qua persistence context (entity đang cầm bị cũ); mỗi chuyển trạng thái 1 query riêng; không bảo vệ field khác |
| B. `@Version` (optimistic locking) | Hibernate thêm `AND version = ?` vào mọi UPDATE; lệch thì ném `ObjectOptimisticLockingFailureException` | Tổng quát: bảo vệ mọi field, mọi luồng sửa; không viết query tay | Phải bắt exception và quyết định retry hay bỏ; thêm cột + migration; không nói lên luật "chỉ từ PROCESSING" |

**Đề xuất của anh: A cho chuyển trạng thái.** Thêm B sau nếu có tính năng user sửa document (đổi title) chạy song song.

**Vì sao R6 vẫn tồn tại dù đã có 409 (D11):** 409 chặn user xóa lúc `PROCESSING`. Nhưng watchdog (S7-2) sẽ chuyển document kẹt sang `ERROR` → user xóa được → job cũ (chậm chứ chưa chết) chạy xong và ghi `READY`. Không có điều kiện `WHERE status = 'PROCESSING'` thì lệnh ghi đó hoặc hồi sinh record, hoặc đè `ERROR` thành `READY`.

**Cùng lỗi đó trong `deleteById` hiện tại:** `findById` → kiểm tra → `delete` là check-then-act. Cân nhắc sửa cùng lúc: `DELETE … WHERE id = ? AND status <> 'PROCESSING'`, rồi phân biệt 404 / 409 khi 0 dòng.

**Cần test chạm DB thật:** mock không chứng minh được một câu `UPDATE … WHERE` là nguyên tử. Anh đề xuất kéo **riêng phần setup Testcontainers** (≈ 0.5 ngày) từ S1-4 lên đây, phần còn lại của S1-4 vẫn ở S7-A.

**🧠** App restart khi doc đang `PROCESSING` → số phận? Executor đầy thì upload thứ N+1 nhận gì?

**✅ DoD:** Test: upload → cuối cùng `READY`; stub ném lỗi → `ERROR` + message; stub chậm 3s mà upload vẫn trả < 1s; xóa trong lúc đang xử lý → document **không** sống lại.

**Commit:** `feat: async ingest pipeline with safe status transitions` · **🚪 Gate S3**

*S3-4 (tùy chọn): UC-04 Add Note — tái dùng pipeline, 201, validate độ dài.*

---

## Sprint 4 — AI Service FastAPI + nối thật · 2026-12-01 → 12-10

📚 Đọc trước: `spring-boot-backend-va-fastapi.md` phần 8 (FastAPI) và 10.2 (gọi service khác).

### S4-1: Khung FastAPI + `/health` + `/ingest` idempotent

**Việc:** `routers/` · `services/` (parser, chunker, embedder, vector_store, llm) · `config.py`. Pydantic model khớp từng chữ với contract Java. Ingest lại cùng `documentId` → xóa points cũ theo filter rồi upsert (D14).

**🔑** `APIRouter` · Pydantic v2 · pydantic-settings · qdrant delete by filter · pytest

**✅ DoD:** `/health` OK · ingest PDF thật → thấy points trên dashboard · ingest 2 lần → không nhân đôi · pytest cho chunker.

**Commit:** `feat(ai-service): fastapi skeleton with idempotent ingest`

### S4-2: Java nối Python thật

**Việc:** implementation thật của `AiServiceClient`; timeout connect/read là config; profile mặc định = thật, `stub` khi Python không chạy.

### D24 · `/ingest` đồng bộ: trả 200 khi **xử lý xong** ✅
- **Vì sao:** Java đã gọi từ thread nền rồi (D22), nên chờ không chặn user. Một request — một kết quả: không cần callback, không cần Python biết địa chỉ Java.
- **Phương án khác:** Python trả 202 ngay, xong thì gọi ngược về Java (callback), hoặc Java polling trạng thái job bên Python.
- **Đánh đổi:** read timeout phải lớn hơn thời gian ingest tệ nhất (PDF 20MB) → trong khoảng đó Java **không phân biệt được "chậm" với "chết"**; 1 kết nối + 1 thread bị giữ suốt thời gian ingest; timeout xảy ra thì Python có thể vẫn đang chạy tiếp → lý do ingest phải idempotent (P3).
- **Đổi ý khi:** ingest dài hàng chục phút, hoặc đã chuyển sang queue (D02).

### D25 · Stub `AiServiceClient` bật theo profile ✅
- **Vì sao:** viết và test Java (S3) trước khi có Python (S4); test chạy nhanh, không cần mạng hay API key.
- **Phương án khác:** WireMock; chạy Python thật trong mọi test.
- **Đánh đổi:** stub có thể **lệch** contract thật mà không test nào báo. Cần ít nhất 1 test end-to-end với Python thật (DoD S4-2), và model Pydantic phải khớp từng tên field.
- **Đổi ý khi:** contract thay đổi thường xuyên → contract test.

**🧠** Vì sao timeout phải là config chứ không hard-code?

**✅ DoD:** Swagger upload PDF → `READY`, `chunkCount > 0` · tắt Python → `ERROR` message rõ (R2).

**Commit:** `feat: wire backend to real ai-service ingest`

### S4-3: DELETE trọn vẹn (DB + disk + vector)

### D26 · Thứ tự xóa: **DB trước**, rồi vectors và file sau commit (best-effort) ✅
- **Vì sao:** P1 + P2. Postgres là nguồn sự thật: record mất là với user document đã mất. Vectors/file sót lại thì vô hình, vì chat chỉ search trong các `documentId` còn tồn tại.
- **Phương án khác:** (a) xóa vectors trước rồi DB — nếu DB fail thì document vẫn hiện nhưng chat không tìm thấy gì: hỏng hóc nhìn thấy được; (b) đánh dấu `DELETING` → worker xóa lần lượt, retry tới khi sạch → mới xóa record.
- **Đánh đổi:** bước sau fail thì dữ liệu "đã xóa" **vẫn nằm vật lý** trong Qdrant/disk (R7). Đây là vấn đề **privacy**, không chỉ là tốn chỗ. Không có job dọn thì rác tích tụ âm thầm.
- **Đổi ý khi:** cần cam kết "xóa là xóa thật" → (b). MVP dùng best-effort + log; nếu S7 còn thời gian thì nâng lên (b).

**✅ DoD:** upload → delete → không còn points, file, record. Tắt Python rồi delete → record mất, có log cảnh báo vectors còn sót.

**Commit:** `feat: full document deletion across db, disk, and vector store` · **🚪 Gate S4**

---

## Sprint 5 — Chat + SSE streaming · 2026-12-11 → 12-23

📚 Đọc trước: `spring-boot-backend-va-fastapi.md` phần 10.3 (SSE).

### S5-1: Python `POST /chat` SSE

**Việc:** request `{query, documentIds[], history[]}`; search **chỉ trong** `documentIds`; event token + event cuối `sources` `{docName, page, snippet, score}`; context rỗng / score thấp → "không tìm thấy trong tài liệu". Sources = kết quả search đã dùng, không search lần 2.

**🔑** `StreamingResponse` · `text/event-stream` · Gemini streaming · qdrant payload filter

**✅ DoD:** `curl -N` thấy token chảy dần + event sources đúng trang. **Commit:** `feat(ai-service): sse chat endpoint with citations`

### D27 · Streaming bằng SSE ✅
- **Vì sao:** dữ liệu chỉ chảy 1 chiều server → client. SSE là HTTP thường: đi qua proxy/load balancer dễ, debug bằng `curl -N`, không cần giao thức riêng.
- **Phương án khác:** WebSocket (2 chiều); long polling; chờ xong rồi trả 1 lần.
- **Đánh đổi:** chỉ 1 chiều; `EventSource` của browser **chỉ hỗ trợ GET** nên với POST phải dùng `fetch` + `ReadableStream`; proxy có thể đệm (buffer) làm mất hiệu ứng stream; HTTP/1.1 giới hạn ~6 kết nối / domain.
- **Đổi ý khi:** cần client gửi liên tục trong lúc server đang trả (cộng tác thời gian thực, voice) → WebSocket.

### S5-2: Conversation endpoints (Java)

**Việc:** `POST /api/v1/conversations` (title + `documentIds[]`) → 201 + Location; doc phải `READY`, không thì 400; `GET` list; `GET /{id}/messages`.

### D30 · Gửi sang Python **N tin gần nhất**; phân trang messages kiểu keyset ✅
- **Vì sao:** model có giới hạn context; mỗi token lịch sử đều tốn tiền và làm chậm. Chat history chỉ có 1 kiểu đọc là "cuộn lên xem cũ hơn" → keyset (`WHERE created_at < ? ORDER BY created_at DESC LIMIT n`) không chậm dần và không lệch khi có tin mới.
- **Phương án khác:** gửi toàn bộ lịch sử; tóm tắt lịch sử cũ; phân trang offset.
- **Đánh đổi:** model "quên" phần đầu cuộc trò chuyện; keyset không nhảy được tới trang N và cần cột sắp xếp không trùng (thêm `id` làm tie-breaker).
- **Đổi ý khi:** user phàn nàn AI quên ngữ cảnh → tóm tắt phần cũ (tốn thêm 1 lần gọi model).

**🧠** Load conversation kèm documents + messages — chỗ nào dễ dính N+1? Kiểm chứng bằng `show-sql`.

**✅ DoD:** test CRUD + rule `READY`. **Commit:** `feat: conversation endpoints with ready-documents validation`

### S5-3: Java proxy SSE + lưu lịch sử

```mermaid
sequenceDiagram
    actor C as Client
    participant J as Java backend
    participant DB as PostgreSQL
    participant P as Python ai-service
    participant Q as Qdrant
    participant G as Gemini

    C->>J: POST /api/v1/conversations/{id}/messages
    J->>DB: lưu USER message
    J->>DB: lấy N tin gần nhất (D30)
    J->>P: POST /chat — query, documentIds, history
    P->>Q: search top-k, filter theo documentIds
    P->>G: prompt grounded (streaming)
    loop từng token
        G-->>P: token
        P-->>J: event token
        J-->>C: event token
    end
    P-->>J: event sources
    J-->>C: event sources
    J->>DB: lưu ASSISTANT — text gộp + sources JSON
    opt Client ngắt giữa chừng (R5)
        Note over C,P: D29 — hủy call Python, quyết định lưu hay bỏ
    end
```

### D28 · Client không gọi thẳng Python — Java đứng giữa ✅
- **Vì sao:** P5. Validate, auth (S7-C), giới hạn tần suất, lưu lịch sử đều ở 1 chỗ. Python không phải lộ ra ngoài và không cần biết về user. Java kiểm soát được `documentIds` nào được phép search.
- **Phương án khác:** browser gọi thẳng `:8000` cho chat; đặt API gateway phía trước cả 2.
- **Đánh đổi:** thêm 1 chặng → thêm độ trễ cho token đầu tiên; Java giữ 1 kết nối tới client **và** 1 kết nối tới Python cho mỗi stream; phải tự chuyển tiếp việc hủy (R5); Java trở thành điểm chết duy nhất.
- **Đổi ý khi:** độ trễ token là chỉ số sống còn và Python tự làm được auth.

### D29 · ❓ Cách proxy stream, và làm gì khi client ngắt
| Phương án | Được | Mất |
|---|---|---|
| **A. `SseEmitter`** + đọc stream từ Python trên 1 thread (rẻ nếu bật virtual threads) | Cùng mô hình blocking với phần còn lại của app; đọc từ trên xuống là hiểu | Tự phát hiện client ngắt (`onError` / lần `send` kế tiếp fail) và tự đóng kết nối sang Python |
| B. `WebClient` trả `Flux<ServerSentEvent>` | Hủy tự lan truyền: client ngắt → subscription hủy → kết nối sang Python đóng | Thêm mô hình reactive vào app blocking; stack trace khó đọc; dễ vô tình gọi code blocking trong luồng reactive |

**Đề xuất của anh: A** — em thấy rõ cơ chế hủy thay vì để framework làm hộ. Viết 3 dòng kết luận của em vào learning log.

**Khi client ngắt, tin ASSISTANT đang dở:**
- *Lưu phần đã sinh* — lịch sử khớp với thứ user đã thấy; nhưng câu cụt sẽ được gửi làm ngữ cảnh lần sau → nên có cờ đánh dấu chưa hoàn tất.
- *Bỏ* — đơn giản; nhưng tin USER đã lưu sẽ đứng một mình không có câu trả lời.

Em chọn, ghi lý do.

**🔑** `SseEmitter` · `WebClient` · async request timeout · cancellation

**🧠** Vì sao timeout của stream phải cấu hình riêng, khác ingest?

**✅ DoD:** curl qua :8080 thấy token chảy + sources · `chat_message` có USER + ASSISTANT (sources JSON) · câu ngoài tài liệu → AI nói không biết · ngắt `curl` giữa chừng → log bên Python cho thấy request bị hủy.

**Commit:** `feat: sse chat proxy with message persistence` · **🚪 Gate S5**

---

## Sprint 6 — MVP Release v0.1 · 2026-12-24 → 2027-01-03

📚 Đọc trước: `backend-techstack.md` mục Docker.

### S6-1: Web UI tối giản — **timebox 4 ngày**

- **Documents:** upload, bảng status, polling khi có `PROCESSING`, Delete có confirm.
- **Chat:** chọn documents, stream bằng `fetch` + `ReadableStream`, render Markdown, khối "Nguồn".

### D31 · UI bằng Vite + vanilla JS/TS; trạng thái lấy bằng polling 3 giây ✅
- **Vì sao:** em là backend — UI chỉ cần đủ demo, càng ít khái niệm mới càng tốt. Polling là cách đơn giản nhất đi kèm D18.
- **Phương án khác:** React; đẩy trạng thái qua SSE.
- **Đánh đổi:** trạng thái chậm tối đa 3 giây; nhiều request thừa khi không có gì thay đổi; vanilla JS khó bảo trì nếu UI lớn lên.
- **Đổi ý khi:** em chủ động muốn học React (ngoài timebox), hoặc có hàng trăm client cùng polling.

### S6-2: Docker full-stack

```mermaid
flowchart LR
    BE["backend :8080"] -->|"depends_on: service_healthy"| PG[("postgres :5432")]
    BE -->|"depends_on: service_healthy"| AI["ai-service :8000"]
    AI -->|"depends_on: service_healthy"| QD[("qdrant :6333")]
    BE --- V[("volume file gốc")]
    V -.-|"chỉ khi D17 chọn A"| AI
```

### D32 · Dockerfile multi-stage, chạy non-root, compose có healthcheck ✅
- **Vì sao:** multi-stage → image chạy không chứa JDK đầy đủ, Maven, source (nhỏ hơn, ít lỗ hổng hơn). Non-root → container bị chiếm thì kẻ tấn công không có quyền root. `depends_on: condition: service_healthy` → Java không khởi động trước khi Postgres sẵn sàng.
- **Phương án khác:** 1 stage; `depends_on` không điều kiện; script `wait-for-it`.
- **Đánh đổi:** Dockerfile dài hơn; build lần đầu chậm; healthcheck chỉ lo **thứ tự khởi động** — DB chết giữa chừng thì app vẫn phải tự chịu được (timeout, retry, pool).
- **Đổi ý khi:** không.

**🔑** multi-stage build · non-root user · `depends_on.condition: service_healthy` · Spring Boot layered jar

### S6-3: README portfolio

Sơ đồ kiến trúc, chạy trong 3 lệnh, GIF demo 30s, mục **"Design decisions"** — chép bảng tra quyết định ở mục 9 làm nền.

**✅ DoD Sprint 6:** clone repo sạch (hoặc xóa hết volume) → `docker compose up` → upload PDF → `READY` → chat stream có trích dẫn. Tag **`v0.1.0`**. **🚪 Gate S6**

---

# Phase B — v1.0

## Sprint 7 · 2027-01-04 → 02-19

### S7-A: Testing Bootcamp + trả nợ + CI · 01-04 → 01-10

Đây là S1-4 và S1-5 của v4, nội dung giữ nguyên:

- **S1-4** — unit test service (không Spring) · viết lại `DocumentControllerTest` bằng tay, thay `any()` bằng matcher chính xác / `ArgumentCaptor` · integration test với Testcontainers · test entity equality.
- **S1-5** — `BaseEntity` + `getClassLazy` (sau khi có test bảo vệ) · allowlist `?sort=` + `max-page-size` · `PagedModel` · CI GitHub Actions chạy `./mvnw verify`.

**Cái giá của việc dời xuống đây** (em đã chọn, không bàn lại — chỉ để em biết mình đang trả gì): S3–S6 được viết trên nền chưa có CI và ít test tích hợp, nên bug về SQL/transaction sẽ lộ ra muộn hơn, và refactor `BaseEntity` phải làm khi code đã nhiều hơn.

**🔑** JUnit 5 · AssertJ · Mockito · `@WebMvcTest` · `@DataJpaTest` · Testcontainers + `@ServiceConnection` · `@MappedSuperclass` · GitHub Actions

**🧠** Vì sao không dùng H2 cho integration test? Unit test với mock repository **không** bắt được loại bug nào?

**✅ DoD:** `./mvnw verify` xanh trên CI · cố ý làm hỏng 1 filter → có test đỏ · `?sort=hacker` → 400.

### S7-B: Production-ready · 01-11 → 01-31

Mỗi mục = 1 PR nhỏ (số thứ tự giữ như v4):

1. **Resilience** — D33.
2. **Watchdog** — D34.
3. **Observability:** Actuator health có kiểm tra ai-service; **correlation ID** sinh ở Java, truyền header sang Python, có trong log 2 bên (🔑 MDC, `OncePerRequestFilter`).
4. **Đo đạc:** p95 của list endpoint và *time-to-first-token* của chat bằng k6 hoặc `hey`; ghi vào README.
5. **ADR:** 5 file `docs/adr/`, lấy từ các khối D đã ghi trong learning log. Gợi ý: D03, D17, D18, D23, D26.
6. **Mock interview** 45 phút: "kể về project + system design deep-dive".

### D33 · Retry + backoff **chỉ** cho ingest; circuit breaker khi Python chết liên tục ✅
- **Vì sao:** lỗi mạng thoáng qua là bình thường; ingest idempotent (D14) nên gọi lại an toàn (P3). Chat stream thì **không**: token đã gửi cho client rồi, retry sẽ sinh câu trả lời lặp và tốn tiền gấp đôi — để user tự bấm gửi lại. Circuit breaker: Python đã chết thì ngừng gọi một lúc, trả lỗi nhanh thay vì bắt mọi request chờ hết timeout.
- **Phương án khác:** không retry; retry mọi thứ; Resilience4j thay cho `@Retryable` có sẵn của Spring Framework 7.
- **Đánh đổi:** retry kéo dài thời gian tới khi báo lỗi; nhiều client cùng retry đúng 1 nhịp có thể đánh sập service vừa hồi (→ backoff + jitter); circuit breaker thêm 1 trạng thái ẩn phải giám sát.
- **Đổi ý khi:** đã có queue — retry trở thành việc của consumer.

### D34 · Watchdog `@Scheduled`: `PROCESSING` quá X phút → `ERROR` ✅
- **Vì sao:** D22 chấp nhận mất job khi restart. Watchdog là lưới an toàn: không document nào kẹt mãi, và user xóa được (gỡ điểm nghẽn của D11).
- **Phương án khác:** khi app khởi động, quét và chạy lại mọi document `PROCESSING`; hàng đợi bền vững (thì không cần watchdog).
- **Đánh đổi:** X nhỏ quá → giết nhầm job chậm; X lớn quá → user chờ lâu. Watchdog có thể chạy đua với job thật → **bắt buộc** có D23. Chạy 2 instance thì 2 watchdog cùng quét → cần khóa (🔑 ShedLock), hoặc để chính conditional update làm cho việc chạy trùng vô hại.
- **Đổi ý khi:** chuyển sang job queue bền vững.

### S7-C: Auth · 02-01 → 02-04, 02-13 → 02-18

📚 `spring-boot-backend-va-fastapi.md` phần 5, 6, 7, 9 (có sẵn 10 test case ở mục 9.4).

**Việc:** bảng `app_user`, cột `owner_id` ở `document` và `conversation` (migration + backfill), đăng ký/đăng nhập, mọi query lọc theo owner, Java → Python kèm `X-Internal-Token`.

### D35 · JWT stateless qua OAuth2 Resource Server của Spring; tài liệu của người khác → 404 ✅
- **Vì sao:** *Stateless JWT* — không cần kho session, instance nào cũng xác thực được. *Resource Server* — dùng phần kiểm tra chữ ký/hạn đã được kiểm chứng, thay vì tự viết filter. *404 thay cho 403* — không tiết lộ rằng document đó có tồn tại.
- **Phương án khác:** session + cookie; filter tự viết với `jjwt`; RS256 thay HS256; trả 403.
- **Đánh đổi:** JWT **không thu hồi được trước khi hết hạn** → access token ngắn hạn + refresh token, hoặc denylist (đây là chỗ Redis xuất hiện). HS256 dùng chung 1 secret: ai kiểm tra được token thì cũng **tạo** được token → chỉ Java giữ secret này; Python dùng token nội bộ riêng. Lỗi 401 sinh ra trong Filter nên không qua `GlobalExceptionHandler` (D08) → phải cấu hình riêng để vẫn ra `ProblemDetail`. 404 làm client hợp lệ khó debug hơn.
- **Đổi ý khi:** nhiều service cùng xác thực token → RS256 (khóa công khai để kiểm tra, khóa bí mật để ký). Cần "đăng xuất ngay lập tức" → session hoặc denylist.

**✅ DoD Sprint 7:** CI xanh · 10 test auth xanh · tag **`v1.0.0`** · CV có 3 bullet, mỗi bullet có 1 con số hoặc 1 quyết định kỹ thuật.

---

# Phase C — Stretch (không bắt buộc)

Sau `v1.0.0`, anh khuyên **chuyển sang project 2** thay vì làm thêm. Nếu vẫn muốn, chọn tối đa 1, timebox 1 tuần:

- **A. Content generation** (UC-11/12): summary + quiz với structured output.
- **B. Add URL** (UC-03) + **SSRF guard** — chuyện security hay để kể.

Còn lại (Research Agent, Search & Tags, Telegram, OCR) → Backlog.

---

## 8. Exit Criteria

- [ ] `v1.0.0` tag, CI xanh, chạy được bằng 1 lệnh từ repo sạch.
- [ ] Test do em viết: unit + web slice + Testcontainers ở Java; pytest ở Python.
- [ ] README có kiến trúc, demo GIF, số liệu đo, link ADR.
- [ ] Learning log đủ các sprint, **mỗi quyết định ❓ có 4 dòng**; qua toàn bộ Ownership Gate.
- [ ] Trả lời trôi chảy (không nhìn code) 10 câu dưới đây.

### Câu hỏi phỏng vấn ↔ quyết định cần nắm

| # | Câu hỏi | Trả lời dựa trên |
|---|---|---|
| 1 | Đi từ lúc user bấm upload tới `READY` — từng bước, từng thread, từng transaction | D18, D19, D21, D22, D23 |
| 2 | Vì sao 202? Client biết khi nào xong bằng cách nào? | D18, D31 |
| 3 | Python chết giữa chừng thì sao? App Java restart thì sao? | D02, D22, D33, D34 |
| 4 | 2 request cùng sửa/xóa 1 document — chống race thế nào? | D11, D23 |
| 5 | Vì sao Postgres **và** Qdrant? Source of truth là ai? | D03, D04, D16 |
| 6 | RAG là gì, chunking ảnh hưởng chất lượng ra sao — em đã đo gì? | D13, D14 + `NOTES.md` |
| 7 | SSE vs WebSocket vs polling — vì sao SSE? | D27, D29 |
| 8 | Em test hệ thống thế nào? Vì sao Testcontainers thay vì H2? | S7-A, D25 |
| 9 | User tăng 100 lần, chỗ nào vỡ trước? | D22 + D10 (hàng đợi ingest, rate limit Gemini) · D20 (thêm instance thứ 2) · D09 (offset sâu) · D02 |
| 10 | Làm lại từ đầu, em đổi gì? | D01, D03 — phần "Đổi ý khi" |

**Mẫu trả lời cho mọi câu "vì sao":** *"Em chọn X vì [ràng buộc]. Em có cân nhắc Y, nhưng Y [cái giá]. Cái giá của X là [đánh đổi], em xử lý bằng [biện pháp]. Nếu [điều kiện] thay đổi thì em chuyển sang Y."*

---

## 9. Bảng tra quyết định

| ID | Quyết định | Trạng thái | Sprint | Nguyên tắc |
|---|---|---|---|---|
| D01 | Hai service Java + Python | ✅ | nền | — |
| D02 | Java → Python bằng HTTP đồng bộ | ✅ | nền | P4 |
| D03 | PostgreSQL + Qdrant | ✅ | nền | — |
| D04 | Postgres + file gốc là nguồn sự thật | ✅ | nền | P2 |
| D05 | Flyway + `validate` | ✅ | nền | — |
| D06 | DTO record + MapStruct | ✅ | nền | — |
| D07 | Khóa chính UUID | ✅ | nền | — |
| D08 | `ProblemDetail` một handler | ✅ | nền | P5 |
| D09 | `Specification` + offset pagination | ✅ | S1 | — |
| D10 | Gemini API hosted | ✅ | nền | — |
| D11 | DELETE 409 khi `PROCESSING` | ✅ | S1 | P6 |
| D12 | Side-effect ngoài DB sau commit | ✅ | S1 | P1 |
| D13 | Chunk theo trang + overlap | ✅ | S2 | — |
| D14 | Point ID tất định | ✅ | S2 | P3 |
| D15 | Python trả gì sau ingest | ❓ | S2 | P2 |
| D16 | Bảng `document_chunk` | ❓ | S2 | P2 |
| D17 | Path chung hay gửi bytes | ❓ | S2 | P4 |
| D18 | Upload 202 + polling | ✅ | S3 | — |
| D19 | Validate nhiều lớp + tên UUID | ✅ | S3 | — |
| D20 | Local disk sau `FileStorage` | ✅ | S3 | P4 |
| D21 | Lưu file trước, INSERT sau | ✅ | S3 | P1 |
| D22 | Async trong process, sau commit | ✅ | S3 | P4 |
| D23 | Conditional update hay `@Version` | ❓ | S3 | P6 |
| D24 | `/ingest` đồng bộ | ✅ | S4 | P3 |
| D25 | Stub theo profile | ✅ | S3–S4 | — |
| D26 | Xóa DB trước, vectors/file sau | ✅ | S4 | P1, P2 |
| D27 | SSE | ✅ | S5 | — |
| D28 | Java proxy, client không gọi Python | ✅ | S5 | P5 |
| D29 | `SseEmitter` hay `Flux`; client ngắt | ❓ | S5 | — |
| D30 | N tin gần nhất + keyset | ✅ | S5 | — |
| D31 | Vite vanilla + polling 3s | ✅ | S6 | P4 |
| D32 | Docker multi-stage + healthcheck | ✅ | S6 | — |
| D33 | Retry chỉ cho ingest + circuit breaker | ✅ | S7 | P3 |
| D34 | Watchdog `@Scheduled` | ✅ | S7 | P6 |
| D35 | JWT + Resource Server + 404 | ✅ | S7 | P5 |

## 10. Kỹ năng CV theo sprint

| Sprint | Chứng minh được |
|---|---|
| S1 | REST semantics, RFC 9457, JPA Specification, pagination |
| S2 | RAG từ gốc: embedding, vector search, chunking — có thí nghiệm |
| S3 | Multipart security, async processing, chống race bằng conditional update, side-effect sau commit |
| S4 | Service-to-service contract, idempotency, timeout, nhất quán giữa 2 kho dữ liệu |
| S5 | SSE streaming, cancellation, keyset pagination |
| S6 | Docker multi-stage, full-stack compose, documentation |
| S7 | Test pyramid, Testcontainers, CI, resilience, observability, đo hiệu năng, JWT auth, ADR |

> **Interview story:** "Em build một NotebookLM mini: 2 service, 2 kho dữ liệu, RAG streaming có trích dẫn. Mỗi quyết định thiết kế em đều ghi lại phương án đã cân nhắc và cái giá phải trả — đây là 5 ADR. Đây là cách em chống race khi watchdog và job ingest cùng ghi 1 document, và đây là p95 em đo được."
