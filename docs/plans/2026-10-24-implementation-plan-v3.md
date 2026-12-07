# 🧭 Smart Doc Assistant — Implementation Plan v3 (Mentor Roadmap)

> **Ngày tạo**: 2026-10-24 · **Thay thế**: kế thừa `implementation_plan.md` (v2.2, không sửa file cũ) · **Người thực thi**: mentee tự tay code từng task.

> ⚠️ **QUY TẮC VÀNG (theo `CLAUDE.md`)**: Plan này KHÔNG chứa source code hoàn chỉnh. Mỗi task chỉ có: **mục tiêu → tư duy từng bước → từ khóa nghiên cứu → tiêu chí hoàn thành (DoD) → câu hỏi phản biện**. Mentor (AI) chỉ dẫn đường, không viết code hộ. Gõ, debug, hiểu — bằng tay em.

**Goal:** Xây MVP "kho tài liệu cá nhân có AI": upload PDF/TXT → AI tạo embedding lưu Qdrant → chat hỏi đáp streaming có trích dẫn nguồn.

**Architecture:** 2 service — Java Spring Boot (:8080) giữ metadata (PostgreSQL), file gốc (disk) và orchestrate; Python FastAPI (:8000) làm RAG (parse → chunk → embed → Qdrant → chat với Gemini). Java và Python giao tiếp qua HTTP thuần.

**Tech Stack:** Java 25 · Spring Boot 4.1.1 (WebMVC, JPA, Flyway, Validation) · PostgreSQL 18 · Qdrant v1.19.1 · Python FastAPI · `google-genai` SDK · Gemini (`gemini-3.8-flash` + `gemini-embedding-001`).

**Spec:** `docs/product-requirements.md` · `docs/features/**` (UC-01 → UC-22) · kiến trúc tham khảo: `implementation_plan.md` Phase 1–3.

---

## Global Constraints (áp dụng cho mọi task)

- Chặt layered: `controllers/` → `services/` → `repositories/`; Entity **không bao giờ** lọt ra ngoài Controller — phải qua DTO/record.
- REST semantics: 200 / 201 (kèm header `Location`) / 204 / 400 / 404 đúng chỗ; lỗi trả qua `@RestControllerAdvice`, không `catch (Exception e)` lỏng lẻo.
- Không lộ `filePath` hay bất kỳ đường dẫn vật lý nào ra API response.
- Giới hạn upload: **20MB**, chỉ PDF + TXT (UC-01).
- Cổng: Java **8080** · Python **8000** · Postgres **5432** · Qdrant **6333/6334** — đều bind `127.0.0.1`.
- DB schema chỉ do **Flyway** quản lý; `ddl-auto` chỉ được `validate`.
- Mọi config nhạy cảm (API key) qua biến môi trường / `.env` (đã gitignore), không commit.
- 1 task = 1 commit (conventional commits: `feat:`, `fix:`, `chore:`, `test:`, `docs:`).

---

## Review Focus — rủi ro spec ngụ ý nhưng dễ bỏ sót

Năm lớp lỗi này không có task riêng nhưng **phải có test ở task chủ nhà**:

| # | Rủi ro | Ứng xử đúng | Task phải test |
|---|--------|-------------|----------------|
| R1 | Upload file 0 byte hoặc file `.pdf` giả (đổi đuôi) | Từ chối với 400 rõ ràng | S2-T2 |
| R2 | Python ingest crash → document kẹt `PROCESSING` vĩnh viễn | Async catch-all cập nhật `ERROR` + errorMessage | S2-T4, S8 |
| R3 | Filename chứa `../` (path traversal) hoặc ký tự lạ | Lưu file bằng UUID/ID, không dùng tên gốc | S2-T3 |
| R4 | GET list documents kéo theo cả `chunks` (N+1, tràn bộ nhớ) | Response DTO không chứa chunks; chỉ select cột cần | S1-T2 |
| R5 | Client ngắt SSE giữa chừng khi đang chat | Hủy request sang Python, không leak thread/connection | S5-T4 |

---

## 📊 Audit hiện trạng (chốt lúc 2026-10-24)

**Đã xong ✅**
- Specs đầy đủ: PRD + 6 epic + 22 UC.
- `docker/docker-compose.yml`: Postgres 18 + Qdrant (chạy được).
- Skeleton Spring Boot 4.1.1 (Java 25), deps đủ: JPA, Flyway, Validation, WebMVC, springdoc, Lombok.
- 5 entities + 4 enums + `DocumentRepository` + record `DocumentResponse` (chưa commit hết — thấy trong `git status`).

**Vấn đề kỹ thuật cần sửa trước khi đi tiếp 🔴 (→ Sprint 0)**

| Vấn đề | Vì sao nghiêm trọng |
|--------|---------------------|
| `ddl-auto: update` trong `application.yaml` dù pom đã có Flyway | 2 thằng cùng quản schema → schema "trôi" không kiểm soát được; production không ai chạy `update`. Flyway có trong pom mà bỏ không =_dependency chết. |
| Entity `Document` thiếu `contentType` (MIME) và `sourceUrl` | Python parser cần MIME để biết đọc PDF hay TXT (UC-01/02); UC-03 (Add URL) cần `sourceUrl`. Sửa sau = viết migration phiền hơn sửa bây giờ. |
| Field `createAt`/`updateAt` (thiếu `d`) | Sai chuẩn naming; sửa càng muộn càng đau (mapper, DTO, frontend đều phải theo). **Chú ý (sửa đổi 2026-10-25)**: đổi tên field **có đổi** tên cột mong đợi — `createAt` map cột `create_at`, còn `createdAt` map cột `created_at` (khác nhau!). DB cũ do `ddl-auto=update` tạo đang giữ `create_at`/`update_at` nên `validate` chắc chắn fail — đây chính là lý do S0-1 yêu cầu dọn schema cũ. |
| Chưa có migration, controller, service, test thật | — (đó là việc của plan này) |

**Chưa bắt đầu ⬜**: toàn bộ `ai-service/` (Python), `frontend/`, UC flow thật.

---

## Cách dùng plan này (đọc kỹ 1 lần)

Mỗi task, em lặp vòng sau:

1. **Đọc** mục tiêu + spec UC liên quan.
2. **Tự nghiên cứu** từ khóa trong 🔑 (Google / Javadoc / Spring docs — 15–30 phút, không copy code mẫu nguyên khối).
3. **Tự thiết kế** theo khung tư duy Input → Output → Contract → Edge cases.
4. **Code + test**, chạy đủ lệnh trong ✅ DoD.
5. **Trả lời câu hỏi 🧠** (viết đáp án ngắn vào PR/commit message — mentor sẽ chấm).
6. **Commit** đúng quy ước.

---

## Bản đồ lộ trình

```
S0 Dọn nền ──► S1 CRUD ──► S2 Upload+Async ──► S3 RAG Spike ──► S4 AI Service ──► S5 Chat SSE ──► S6 Web UI ──► S7 Gen content ──► S8 Hardening
   1-2d         3-4d         3-4d               2-3d             3-4d              3-5d           3-5d          3-4d            sau MVP
└──────────────────── MVP chạy được end-to-end ══►┘                 └─── Đóng gói ───┘
```

---

# Sprint 0 — Dọn nền móng: Flyway + chuẩn hóa entity (1–2 ngày)

**Mục tiêu sprint:** Schema do một chủ duy nhất quản (Flyway), entity khớp spec, app chạy sạch từ DB trống.

### Task S0-1: Chuyển schema sang Flyway

**Files:**
- Create: `backend-api/src/main/resources/db/migration/V1__init.sql`
- Modify: `backend-api/src/main/resources/application.yaml`

**Tư duy:**
- V1 chứa DDL cho 5 bảng entity + 1 bảng phụ `conversation_documents` — sinh từ entities hiện có (UUID, TEXT, FK; `TIMESTAMP(6)` cho `LocalDateTime` — **không** dùng `TIMESTAMPTZ` vì Hibernate map `LocalDateTime` sang timestamp không timezone, dùng timetz sẽ fail validate).
- Đặt `spring.jpa.hibernate.ddl-auto=validate` — Hibernate giờ chỉ "chấm bài" so schema, không tự sửa.
- Bẫy đã biết: DB dev **đã có bảng** do `ddl-auto=update` tạo → Flyway V1 sẽ lỗi "table already exists". 2 lối ra: (a) DROP schema dev tạo lại từ đầu (dev, chấp nhận mất data ảo), (b) `spring.flyway.baseline-on-migrate`. Em chọn cách nào, vì sao?

**🔑 Keywords:** `Flyway SQL migration naming` · `spring.flyway.*` properties · `ddl-auto validate vs update` · `flyway_schema_history` · `DROP SCHEMA public CASCADE`

**🧠 Mentor hỏi:** Đổi field `createAt` → `createdAt` thì tên cột DB có đổi không? Tìm hiểu `CamelCaseToUnderscoresNamingStrategy` rồi trả lời trước khi sửa.

**✅ DoD:**
- [ ] `docker compose up -d` (ở thư mục `docker/`) rồi start app: khởi động sạch, log Flyway `Successfully applied 1 migration`.
- [ ] `\dt` trong psql thấy 5 bảng + `flyway_schema_history`.
- [ ] Tắt app, sửa tay 1 cột trong DB rồi start lại → `validate` phải **hét lỗi** (chứng minh validate hoạt động). Hoàn tác.

**Commit:** `chore: manage schema with flyway, switch ddl-auto to validate`

### Task S0-2: Chuẩn hóa Entity `Document` + migration V2

**Files:**
- Modify: `Document.java`, `DocumentChunk.java`, `Conversation.java`, `ChatMessage.java`, `GeneratedContent.java`, `DocumentResponse.java`
- Create: `db/migration/V2__document_content_type_source_url.sql`

**Tư duy:**
- Thêm `contentType` (MIME, vd `application/pdf`) và `sourceUrl` (nullable) vào `Document` + V2 `ALTER TABLE`.
- Sửa typo `createAt`/`updateAt` → `createdAt`/`updatedAt` ở **mọi** entity và record. Lưu ý: tên cột mong đợi cũng đổi theo (`create_at` → `created_at`) nên V1 của em phải đặt tên cột mới này ngay từ đầu — chứng minh bằng cách start app với `validate` và thấy pass.
- Rà lại: `equals/hashCode` cho entity có `Set` relationship chưa? (gợi ý:Hibernate classic pitfall — `@GeneratedValue` UUID + equals theo id).

**🔑 Keywords:** `JPA entity equals hashCode best practice` · `@Column(updatable = false)` · `ALTER TABLE ADD COLUMN IF NOT EXISTS`

**✅ DoD:**
- [ ] App start sạch với `validate`; Swagger UI (`/swagger-ui.html`) mở được.

**Commit:** `refactor: align entities with spec (contentType, sourceUrl, audit naming)`

### Task S0-3: Dọn dẹp repo & config nền

**Files:** `.gitignore`, `application.yaml`, `.env.example`

**Tư duy:**
- Gitignore: `storage/`, `.env`, `.DS_Store`; kiểm tra `.idea/`, `.vscode/` nên ignore hay không (trao đổi với mentor nếu muốn keep).
- Đưa config application ra env- friendly: `spring.datasource.*` đọc từ biến môi trường có giá trị mặc định dev.
- Tạo `.env.example` (chưa có key thật) để người mới clone dự án chạy được.

**✅ DoD:**
- [ ] `git status` sạch sau khi commit phần code Sprint 0 (không còn file rác).
- [ ] `docker compose up -d && ./mvnw spring-boot:run` chạy được từ repo trống (em tự test bằng cách README 4 dòng ghi lại các lệnh).

**Commit:** `chore: repo hygiene, env-based config, storage dir`

---

# Sprint 1 — Document CRUD thuần backend (3–4 ngày) · UC-05, UC-06, UC-07

**Mục tiêu sprint:** Người dùng (qua Swagger) xem list có phân trang/lọc, xem chi tiết, xóa document. **Chưa** có upload thật và AI — tạo dữ liệu bằng SQL insert để test. Lý do sắp xếp này: CRUD là nền không phụ thuộc Python; em đã có entities sẵn — tận dụng đà.

### Task S1-1: GlobalExceptionHandler chuẩn RFC 9457

**Files:**
- Create: `modules/document/controllers/DocumentController.java` (chỉ khung `GET /api/v1/documents/{id}`), `common/exceptions/NotFoundException.java`, `common/web/GlobalExceptionHandler.java`

**Tư duy:**
- Contract: `GET /api/v1/documents/{id}` — tìm không thấy → **404** kèm body JSON lỗi thống nhất (dùng `ProblemDetail` — Spring hỗ trợ sẵn, đúng RFC 9457 "Problem Details for HTTP APIs"; dùng cái này CV intern rất đẹp).
- Handler tập trung 1 chỗ: controller không được try/catch riêng lẻ.
- Chú ý layers: Controller nhận `UUID id` → gọi service → service ném `NotFoundException` khi `Optional` rỗng.

**🔑 Keywords:** `@RestControllerAdvice` · `@ExceptionHandler` · `ProblemDetail` · `ResponseEntity` · `UUID @PathVariable`

**🧠 Mentor hỏi:** Nếu client truyền `/api/v1/documents/abc` (không phải UUID) thì exception nào ném ra trước khi vào code em? Trả về status gì là chuẩn?

**✅ DoD:**
- [ ] Unit test (`@WebMvcTest` + mock service): 404 có body `ProblemDetail` đúng type/title/status; 400 khi id sai format.
- [ ] `./mvnw test` xanh.

**Commit:** `feat: document detail endpoint with global ProblemDetail error handling`

### Task S1-2: GET list — phân trang + filter (UC-05)

**Files:**
- Modify: `DocumentController`, `DocumentRepository`
- Create: `records/DocumentSummary.java` (bản DTO list, **nhẹ hơn** `DocumentResponse` — không chứa `errorMessage`)

**Tư duy:**
- Contract: `GET /api/v1/documents?page=0&size=20&status=READY&docType=PDF` → trả page (content + totalElements + totalPages...).
- Spring Data trả `Page<T>` — nên trả thẳng `Page<Entity`>? KHÔNG (lộ entity). Convert sang DTO ở đâu: service.
- Filter: viết derived query (`findByStatusAndDocType...`) — rồi tự hỏi: tham số null thì sao? Nghiên cứu `Specification` khi cần query động.
- **R4**: response list tuyệt đối không chứa `chunks` — kiểm tra JSON output không có key `chunks`.

**🔑 Keywords:** `Pageable` · `Page` vs `Slice` · `Spring Data JPA derived query methods` · `@ParameterObject` (springdoc) · `JPA Specification`

**🧠 Mentor hỏi:** `Page<Entity>` serialize trực tiếp sẽ lộ gì? Vì sao `errorMessage` không nên có trong list nhưng nên có trong detail?

**✅ DoD:**
- [ ] Test service: filter theo status + docType, size=2 → totalElements đúng.
- [ ] Swagger thử: response không chứa `chunks`, không chứa `filePath`.

**Commit:** `feat: paginated document list with status/type filters`

### Task S1-3: DELETE document (UC-07 — bản chưa có vector)

**Files:** Modify `DocumentController`, Create `DocumentService.java`

**Tư duy:**
- Contract: `DELETE /api/v1/documents/{id}` → 204 No Content (body rỗng); không tồn tại → 404.
- Việc xóa gồm nhiều bước: DB record, file trên disk (nếu có), vectors trong Qdrant (Sprint 4 mới có). Thiết kế service để "bước xóa vector" là một interface có thể cắm sau (dependency ngược: Java gọi qua HTTP client interface — chỉ khai báo contract bây giờ, implementation thật Sprint 4).
- Giao dịch: hàm xóa phải `@Transactional`; tự trả lời — nếu xóa DB xong mà xóa file disk fail thì chuyện gì xảy ra? (câu hỏi về ranh giới giao dịch vs tác dụng phụ ngoài DB).
- **R3-adjacent / R4**: xóa document đang `PROCESSING` — cho hay chặn? Quyết định và ghi rationale.

**🔑 Keywords:** `@Transactional` boundaries · `204 No Content` · `deleteById vs delete` · `@Modifying`

**🧠 Mentor hỏi:** 2 request DELETE cùng id đến cùng lúc — hành vi em muốn là gì, và DB (FK constraints) sẽ ép hành vi gì?

**✅ DoD:**
- [ ] Test: xóa tồn tại → 204, record biến mất (dùng `@DataJpaTest` hoặc `@SpringBootTest` + transaction rollback); xóa không tồn tại → 404.
- [ ] Quyết định "xóa khi PROCESSING" được ghi trong code/test.

**Commit:** `feat: delete document with transactional service`

### Task S1-4: Integration test đầu tiên với Testcontainers

**Files:** Modify `pom.xml` (test deps), Create test config + 1 integration test cho CRUD chain.

**Tư duy:**
- Unit test với H2 không trung thực với Postgres (UUID, TEXT, jsonb...). Testcontainers bật Postgres **thật** trong Docker cho test — chuẩn big tech.
- Chạy được trên máy em (Docker đã có sẵn vì compose đang chạy).

**🔑 Keywords:** `Testcontainers` · `@ServiceConnection` (Spring Boot 3.1+) · `@DataJpaTest` + `Testcontainers`

**✅ DoD:**
- [ ] `./mvnw verify` chạy integration test với Postgres container thật, xanh.
- [ ] Ghi chú trong README cách chạy test.

**Commit:** `test: add testcontainers integration test for document crud`

---

# Sprint 2 — Upload thật + pipeline xử lý bất đồng bộ (3–4 ngày) · UC-01, UC-02, UC-04

**Mục tiêu sprint:** Upload PDF/TXT qua Swagger → file lưu disk → DB `PROCESSING` → gọi sang Python (hiện là **stub**) → `READY`/`ERROR`.

### Task S2-1: Contracts với AI Service (interface, chưa implementation)

**Files:**
- Create: `modules/document/services/AiServiceClient.java` (interface), `records/IngestRequest.java`, `records/IngestResult.java`; implementation stub tạm trong config riêng.

**Tư duy:**
- Contract Java→Python: `POST /ingest` body `{documentId, filePath, contentType}`; trả 200 + số chunk. Java không cần biết Python làm gì bên trong — che giấu qua interface để Sprint 4 cắm implementation thật mà không sửa service logic.
- Stub hiện tại: implementation giả luôn trả thành công (số chunk = 0) — đủ để hoàn thiện flow Java.

**🔑 Keywords:** `interface-based integration` · `@Qualifier` / `@Profile` cho bean stub

**Commit:** `feat: ai service client contract with stub impl`

### Task S2-2: POST /api/v1/documents — multipart upload (UC-01 + UC-02)

**Files:**
- Create: `records/DocumentUploadRequest.java` (hoặc dùng param thô — em quyết và ghi lý do), `DocumentService` bổ sung
- Modify: `application.yaml` (multipart limits), `DocumentController`

**Tư duy:**
- Contract: `multipart/form-data` nhận `file` (+ `title` optional) → **202 Accepted** + body document có `status=PROCESSING`; kèm header `Location` chỉ tới GET detail (202 ≠ 201 vì tài nguyên chưa "hoàn chỉnh" — em tranh luận ngược lại xem có thuyết phục không?).
- Validate **trước khi** chạm disk: không rỗng, ≤ 20MB, extension + MIME thuộc whitelist, và đọc **magic bytes** (PDF bắt đầu `%PDF`) — **R1**.
- Lưu file: không dùng tên gốc làm tên file trên disk (**R3** — path traversal). Nghiên cứu: `MultipartFile.getOriginalFilename()` tin được không?
- `fileName` (tên gốc) chỉ lưu làm metadata hiển thị.
- Response DTO: **không lộ `filePath`**.

**🔑 Keywords:** `MultipartFile` · `spring.servlet.multipart.max-file-size` · `magic bytes` · `Files.copy` + `StandardCopyOption` · `Path.normalize` & path traversal · `202 Accepted`

**🧠 Mentor hỏi:** Upload file `.txt` 1GB nhưng đặt đuôi `.pdf` — checklist validate của em chặn được ở đâu? Validate extension trước hay size trước, thứ tự ảnh hưởng gì?

**✅ DoD:**
- [ ] Test: file hợp lệ → 202 + record DB `PROCESSING` + file tồn tại trong `storage/`; file rỗng → 400; file to → 400 (đặt multipart limit thấp hơn trong test); file giả `.pdf` (content text) → 400.
- [ ] Response JSON không chứa `filePath`.

**Commit:** `feat: multipart upload with validation (size, type, magic bytes)`

### Task S2-3: Pipeline bất đồng bộ — PROCESSING → READY/ERROR

**Files:** Create: `AsyncConfig.java`, `DocumentIngestPipeline.java` (hoặc method `@Async` trong service — em chọn cấu trúc và ghi lý do)

**Tư duy:**
- Flow async: lưu DB `PROCESSING` → trả 202 ngay → nền: gọi `AiServiceClient.ingest(...)` → thành công: `READY` + `chunkCount`; fail: `ERROR` + `errorMessage` (**R2**: catch ALL trong async — exception trong `@Async` **không** truyền về caller!).
- `@Async` cần `@EnableAsync` + executor riêng (đặt tên, queue size — nghiên cứu vì sao không dùng executor mặc định `SimpleAsyncTaskExecutor`).
- Update trạng thái từ thread khác: repository call mới, lưu ý `@Transactional` trên method async chạy đúng chưa (self-invocation pitfall!).

**🔑 Keywords:** `@EnableAsync` · `ThreadPoolTaskExecutor` · `@Async` self-invocation · `@Transactional` in async thread · exception handling in `@Async` void

**🧠 Mentor hỏi:** Nếu app restart giữa lúc document đang `PROCESSING` — document đó số phận thế nào? (không fix bây giờ — ghi vào backlog S8, nhưng phải hiểu vấn đề: "orphaned state").

**✅ DoD:**
- [ ] Test với stub: upload → trạng thái cuối `READY` (dùng awaitility hoặc poll); đổi stub ném exception → `ERROR` + message.
- [ ] Endpoint upload phản hồi **dưới ~1 giây** dù stub "xử lý" 3 giây (chứng minh async thật).

**Commit:** `feat: async ingest pipeline with status transitions`

### Task S2-4: UC-04 Add Note (quick win, sync)

**Files:** Modify controller/service; Create `records/NoteCreateRequest.java`

**Tư duy:**
- `POST /api/v1/documents/notes` body JSON `{title, content}` → 201; nội dung note Java ghi ra file `.txt` trong storage rồi đi tiếp ingest như thường (tái sử dụng pipeline), hoặc ingest trực tiếp — em chọn và ghi lý do (gợi ý: tái dùng 1 con đường duy nhất → ít nhánh code hơn).
- Validate: content không rỗng, độ dài tối đa (chọn số, ghi lại).

**✅ DoD:**
- [ ] Test: tạo note hợp lệ → 201 + `docType=NOTE`; rỗng → 400.

**Commit:** `feat: quick note creation endpoint`

---

# Sprint 3 — RAG Spike: hiểu RAG bằng tay (2–3 ngày) · "M1" của plan cũ

**Mục tiêu sprint:** 1 script Python chạy trong terminal: đọc PDF thật → Qdrant → hỏi đáp có trích dẫn trang. **Không framework, không API** — đây là bài lab hiểu bản chất trước khi xây FastAPI (Sprint 4). Viết bẩn cũng được, xóa sau cũng được — giá trị là **hiểu**, không phải code sạch.

**Files:** `ai-service/spike/spike_rag.py` + `ai-service/spike/requirements.txt` + `.env` (GEMINI_API_KEY, gitignore)

**Tư duy từng bước (em tự viết hàm cho từng bước):**
1. Cài: `pypdf`, `qdrant-client`, `google-genai`, `python-dotenv`.
2. Đọc PDF **từng trang** (`pypdf`) → giữ cặp `(page_number, text)`.
3. Chunker: ~800 tokens/chunk, overlap ~100, mỗi chunk nhớ `{page, doc_name}`. Câu hỏi nghiên cứu: đếm token kiểu gì khi dùng model của Google (tiktoken là của OpenAI — không khớp)?
4. Embed batch bằng `gemini-embedding-001` — **đọc kỹ**: dimension mặc định của model này là bao nhiêu, có tuỳ chọn `output_dimensionality` không, và dimension ấy phải khớp với collection Qdrant thế nào?
5. Tạo collection Qdrant (cosine distance) + upsert points kèm payload `{page, doc_name, text}`.
6. Query flow: embed câu hỏi → search top-k (k=5?) → ghép prompt (system prompt yêu cầu **chỉ** trả lời từ context, thiếu thì nói không biết — nguyên tắc UC-09) → gọi `gemini-3.8-flash` → in câu trả lời + list `(doc_name, page)` trích dẫn.
7. Thử nghiệm và ghi lại vào `ai-service/spike/NOTES.md`: k=3 vs k=8 ch khác gì? Chunk 400 vs 800 tokens khác gì? Overlap có tác dụng không? Score Qdrant bao nhiêu thì coi là "không liên quan"?

**🔑 Keywords:** `pypdf page extraction` · `chunking strategy overlap` · `qdrant-client create collection upsert` · `qdrant payload filter` · `google-genai embed_content` · `gemini-embedding-001 dimensions` · `RAG grounded prompt`

**🧠 Mentor hỏi:** Vì sao distance là **cosine** mà không phải euclid? Vector câu hỏi và vector chunk phải sinh từ **cùng một model embedding** — điều gì xảy ra nếu không?

**✅ DoD:**
- [ ] Chạy script với 1 slide môn học thật của em: hỏi 3 câu (1 câu có trong tài liệu, 1 câu không có, 1 câu cần ghép 2 đoạn) — trả lời đúng + trích dẫn đúng số trang.
- [ ] `NOTES.md` có kết quả 3 thí nghiệm ở bước 7 (đây là "báo cáo lab" — mentor đọc cái này để chấm hiểu biết của em).

**Commit:** `feat(spike): standalone RAG proof-of-concept with experiment notes`

---

# Sprint 4 — AI Service FastAPI chính thức (3–4 ngày)

**Mục tiêu sprint:** Spike biến thành service thật: `GET /health`, `POST /ingest`, `POST /chat` (SSE). Cấu trúc thư mục module hóa để thêm feature sau (quiz, flashcard) không phá cũ.

**Files (khung — em tự tổ chức):**
```
ai-service/
  app/main.py            # FastAPI app, mount routers
  app/routers/health.py, ingest.py, chat.py
  app/services/parser.py, chunker.py, embedder.py, vector_store.py, llm.py
  app/config.py          # đọc env: QDRANT_URL, GEMINI_API_KEY, collection name
  requirements.txt
```

### Task S4-1: Khung service + /health + /ingest

**Tư duy:**
- Pydantic models cho request/response (contract giống cái Java đang giả định ở S2 — so lại cho khớp từng chữ: `{documentId, filePath, contentType}`).
- `/ingest`: đọc file từ đường dẫn Java gửi → tái dùng logic spike → **idempotent**: nếu ingest lại cùng `documentId`, hành vi gì? (xóa points cũ theo filter payload rồi upsert — chống đúp vector khi retry, plan cũ M6 nhắc; làm luôn từ đầu vì rẻ).
- **Nhớ**: collection + dimension phải là quyết định cấu hình tập trung (không hard-code rải rác).
- Trả về: `{documentId, chunkCount}`.

**🔑 Keywords:** `FastAPI APIRouter` · `Pydantic BaseModel` · `qdrant delete by filter` · `uvicorn --reload`

**✅ DoD:**
- [ ] `curl localhost:8000/health` → `{"status":"ok"}`.
- [ ] Gọi `/ingest` với file PDF thật → Qdrant dashboard (localhost:6333/dashboard) thấy points có payload page.
- [ ] Gọi `/ingest` 2 lần cùng documentId → số points **không** nhân đôi.

**Commit:** `feat(ai-service): fastapi skeleton with idempotent ingest`

### Task S4-2: Java ↔ Python nối thật (thay stub)

**Files:** Create `AiServiceHttpClient` (implementation thật của interface S2-1), config timeout.

**Tư duy:**
- Dùng `RestClient` (hiện đại) cho call thường. Cấu hình **timeout**: connect ~3s, read ~60s (ingest PDF lớn chậm — nhưng >60s là có vấn đề). Timeout phải là config, không hard-code.
- `AiServiceClient` stub chuyển sang `@Profile("stub")`, thật là profile mặc định — biết cách chạy local khi Python chưa lên: `spring.profiles.active=stub` (**học được pattern chạy được khi service phụ thuộc chết**).

**🔑 Keywords:** `RestClient` · `RestClient.Builder timeouts` · `@Profile` · `application-{profile}.yaml`

**🧠 Mentor hỏi:** Endpoint `/ingest` của Python nên trả 200 khi nào — khi xong toàn bộ hay khi nhận xong request? Điều này quyết định timeout Java đặt bao nhiêu. (Tranh luận 2 hướng: sync đơn giản vs async phức tạp — MVP chọn gì?)

**✅ DoD:**
- [ ] E2E bằng tay: Swagger upload PDF → DB `READY` với `chunkCount > 0`; tắt Python → upload → `ERROR` với message rõ (**R2**).

**Commit:** `feat: wire backend to real ai-service ingest`

### Task S4-3: DELETE nối vector (hoàn tất UC-07)

**Tư duy:** DELETE document ở Java giờ thêm bước gọi `DELETE /vectors/{documentId}` bên Python (hoặc Python expose `POST /documents/{id}/delete` — em chọn verb + path và bảo vệ lựa chọn). Thứ tự xóa: vector → DB → file? Chọn thứ tự nào an toàn nhất khi 1 bước fail giữa chừng, ghi rationale.

**✅ DoD:**
- [ ] E2E: upload → delete → Qdrant dashboard không còn points của doc; file disk mất; DB record mất.

**Commit:** `feat: full document deletion across db, disk, and vector store`

---

# Sprint 5 — Chat hỏi đáp + streaming SSE end-to-end (3–5 ngày) · UC-08, UC-09, UC-10

### Task S5-1: Python `POST /chat` stream SSE

**Tư duy:**
- Request: `{query, documentIds[], chatHistory[]}`. Vector search **chỉ trong** `documentIds` (Qdrant payload filter — spike đã đi trước một nửa).
- Response: **SSE** — mỗi token 1 event; event cuối `event: sources` gửi danh sách `{docName, page, snippet, score}`. Why: tách token data khỏi nguồn để client render 2 kiểu khác nhau.
- Generator Python yield từng chunk từ Gemini; nếu context rỗng/score thấp → yield câu "không tìm thấy trong tài liệu" (UC-09 anti-hallucination).
- Sources: chính là kết quả search đã dùng — không search lần 2.

**🔑 Keywords:** `FastAPI StreamingResponse` · `text/event-stream` · `gemini generate_content stream` · `qdrant search filter payload`

**✅ DoD:**
- [ ] `curl -N` thấy token nhảy dần + event sources cuối cùng có page đúng.

**Commit:** `feat(ai-service): sse chat endpoint with citations`

### Task S5-2: Java Conversation endpoints (UC-08, UC-10)

**Files:** module `conversation`: controller, service, repository, DTOs (entities có sẵn từ trước).

**Tư duy:**
- `POST /api/v1/conversations` (body: title + `documentIds[]`) → 201 + Location; gán documents qua bảng phụ `conversation_documents` (`@ManyToMany` đã map).
- `GET /api/v1/conversations` list; `GET /{id}/messages` lịch sử tin (phân trang, sort theo thời gian).
- Validate: document gán vào conversation phải `READY` — không thì 400.

**✅ DoD:**
- [ ] Test CRUD + validate rule trên; Swagger chạy trọn luồng tạo hội thoại.

**Commit:** `feat: conversation endpoints with ready-documents validation`

### Task S5-3: Java proxy SSE về client

**Tư duy:**
- `POST /api/v1/conversations/{id}/messages` body `{content}` → response `text/event-stream` — Java nhận SSE từ Python (cần `WebClient` — dependency `spring-webflux`, hoặc em khảo sát `RestClient` + streaming rồi so sánh, ghi 3 dòng kết luận) và forward từng event về client.
- Song song: **lưu lịch sử** — message USER lưu ngay; message ASSISTANT lưu khi stream xong (lấy từ accumulation các token + sources). Câu hỏi design: nếu client disconnect giữa stream — em vẫn lưu không (**R5**)? Trả lời và làm theo câu trả lời.
- Timeout read dài (stream có thể > 30s) — khác timeout ingest, config riêng.

**🔑 Keywords:** `WebClient stream server-sent events` · `SseEmitter` · `DataBuffer` (nếu đi đường WebFlux thuần) · `streaming vs buffering`

**🧠 Mentor hỏi:** Vì sao không cho client gọi thẳng Python :8000? Liệt kê ít nhất 2 lý do kiến trúc (gợi ý: single entry point, validation, persistence ai giữ?).

**✅ DoD:**
- [ ] E2E bằng curl qua Java :8080: token stream dần, xong có sources; `chat_message` có đủ 2 rows (USER + ASSISTANT với sources JSON).
- [ ] Hỏi câu không có trong tài liệu → AI nói thẳng không biết (AC-09-3).

**Commit:** `feat: sse chat proxy with message persistence`

---

# Sprint 6 — Web UI tối giản (3–5 ngày)

**Mục tiêu:** Thao tác bằng trình duyệt, hết Postman. **Quyết định của plan**: dùng React + Vite + TypeScript trong `frontend/` (nếu em muốn đơn giản hơn: static HTML+JS trong `resources/static` — nhưng với mục tiêu intern SWE, React + fetch/SSE là khoản đầu tư đáng giá; em có quyền đề xuất ngược).

**Tư duy màn hình (2 màn):**
1. **Documents**: drop-zone upload (validate 20MB/loại file **phía client** trước khi upload — AC-01-2/3), bảng list có badge status, auto-refresh mỗi ~3s khi có doc đang `PROCESSING` (UC-05), nút Delete có confirm.
2. **Chat**: sidebar conversations + chọn documents, khung chat streaming (`fetch` + `ReadableStream` hoặc `EventSource` — nghiên cứu 2 cái cho POST body được không), render Markdown (AC-09-5), section "Nguồn tham khảo" collapse (AC-09-2), disable Send khi rỗng/đang stream (AC-09-6).

**🔑 Keywords:** `Vite create react` · `fetch ReadableStream SSE` · `react-markdown` · `AbortController disconnect`

**✅ DoD (tự demo — đây là "Demo Day" MVP):**
- [ ] Upload PDF bằng kéo thả → badge PROCESSING → READY tự đổi.
- [ ] Chat stream từng chữ + sources hiển thị đúng file + trích đoạn.
- [ ] Hỏi câu ngoài tài liệu → AI từ chối lịch sự.

**Commit:** theo màn hình: `feat(web): upload + document list`, `feat(web): streaming chat view`

---

# Sprint 7 — Content Generation (3–4 ngày) · UC-11 → UC-14

**Tư duy:**
- Python thêm endpoint generate (bắt đầu `POST /generate` với `type=SUMMARY|QUIZ`): lấy top-k chunks của document → prompt yêu cầu **JSON structured output** (Gemini hỗ trợ response schema / JSON mode — dùng, đỡ parse). Flashcard/cheatsheet (UC-13/14) làm sau theo same pattern.
- Java: `POST /api/v1/documents/{id}/generate` (body type) → gọi Python → lưu `generated_content` (entity có sẵn) → `GET /api/v1/documents/{id}/contents` trả list; `GET /contents/{contentId}` trả chi tiết.
- Mỗi loại content có JSON schema riêng — define Pydantic chặt, Java chỉ lưu TEXT không cần hiểu cấu trúc (separation of concerns).

**🔑 Keywords:** `gemini structured output response_schema` · `Pydantic model_validate` · JSON column vs TEXT

**✅ DoD:**
- [ ] Sinh quiz 10 câu từ PDF thật, JSON hợp lệ, lưu DB, GET trả lại nguyên vẹn.
- [ ] Quiz có đáp án đúng đánh dấu (UC-12 acceptance).

**Commit:** `feat: summary + quiz generation with structured output`

---

# Sprint 8 — Hardening (sau khi MVP ổn, làm dần)

Từng mục nhỏ, mỗi mục 1 PR riêng:
1. **Retry + Circuit Breaker** (Resilience4j) cho call sang Python.
2. **Watchdog**: `@Scheduled` quét doc `PROCESSING` quá 5 phút → `ERROR` (chữa **R2** triệt để + orphaned state đã hỏi ở S2).
3. **SSRF guard** cho tương lai UC-03 (add URL): whitelist scheme http/https, chặn IP private.
4. **Rate limit Gemini** + queue đơn giản khi nhiều request.
5. **UC-03 Add URL** (crawl + readability strip) — feature bị defer, giờ đủ nền để làm.
6. CI GitHub Actions: `./mvnw verify` + ruff/pytest cho ai-service.

---

## Backlog (ngoài phạm vi plan này — không hỏi, không làm)

UC-15→16 (Web Research Agent), UC-17→18 (Search & Tags), UC-19→22 (Telegram Bot), multi-user, OCR, mobile app — theo `docs/product-requirements.md`.

---

## 📈 Kỹ năng CV intern em sẽ có sau mỗi sprint

| Sprint | Kỹ năng chứng minh được |
|--------|--------------------------|
| S0–S1 | JPA, Flyway migration, REST semantics, error chuẩn RFC, pagination, Testcontainers |
| S2 | Multipart upload, security cơ bản (path traversal, magic bytes), async processing |
| S3–S4 | RAG hiểu bản chất: embedding, vector DB, chunking strategy |
| S5 | SSE streaming, service-to-service orchestration, persistence song song stream |
| S6 | FE cơ bản + tích hợp streaming client |
| S7–S8 | LLM structured output, resilience patterns, scheduled jobs |

> Interview story vàng: "Em tự build NotebookLM mini: 2 services, 2 DB, streaming RAG — và đây là kết quả thí nghiệm chunking em tự chạy (NOTES.md)."
