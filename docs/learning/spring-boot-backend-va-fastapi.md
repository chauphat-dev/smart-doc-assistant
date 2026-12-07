# Backend Spring Boot từ gốc — đối chiếu FastAPI, áp dụng vào `smart-doc-assistant`

> **Viết cho:** em — đã làm xong Sprint 1 (GET/LIST/DELETE document), chưa học Spring Security, JWT
> **Stack của project:** Spring Boot 4.1 / Java 25 / PostgreSQL / Flyway / MapStruct — và `ai-service` sẽ là FastAPI (Sprint 4)
> **Mục tiêu:** hiểu *mọi khái niệm backend cần cho phỏng vấn intern*, biết mỗi khái niệm nằm ở đâu trong project, và nói được cùng ý đó bằng "tiếng FastAPI"

**Cách dùng file này**

- Không đọc một lèo. Mỗi phần ghi rõ **dùng ở sprint nào** — đọc ngay trước khi làm sprint đó.
- Snippet trong file là để *minh họa khái niệm*, không phải lời giải. Code của project em vẫn tự gõ.
- Câu 🧠 trả lời 3–5 dòng vào `docs/learning-log.md`. Trả lời theo kiểu "nếu không làm thì vỡ chỗ nào?".
- Ký hiệu: ✅ em đã dùng trong project · 🔜 có trong plan v5 · 🆕 chưa có trong plan.

---

## 0. Bản đồ tổng thể

| Nhóm kiến thức | Trạng thái | Phần | Dùng ở |
|---|---|---|---|
| Vòng đời 1 request (Filter → DispatcherServlet → Controller) | ✅ dùng nhưng còn hổng | 1 | Mọi sprint |
| IoC / DI / Bean / Auto-configuration / Proxy | ✅ dùng nhưng chưa gọi tên được | 2 | Mọi sprint |
| Web layer: DTO, validation, ProblemDetail, status code | ✅ | 3 | S3 (upload) |
| Data layer: JPA, transaction, N+1, locking, Flyway | ✅ một phần | 4 | S3 (optimistic locking) |
| **Authentication / Authorization / hashing / CORS / CSRF** | 🆕 | 5 | Sau v0.1 |
| **JWT** | 🆕 | 6 | Sau v0.1 |
| **Spring Security** | 🆕 | 7 | Sau v0.1 |
| **FastAPI** (toàn bộ, kể cả auth) | 🔜 | 8 | S4, S5 |
| Áp dụng auth vào project | 🆕 | 9 | Sau v0.1 |
| Async, HTTP client, SSE, cache, scheduling, observability, test, Docker | 🔜 | 10 | S3–S7 |

**Một điều cần biết trước:** project hiện **không có khái niệm user**. Bảng `document` chưa có cột chủ sở hữu. Auth vì vậy không phải "thêm 1 file config" mà là một thay đổi chạm vào schema, mọi query và mọi test. Plan v5 xếp nó vào **S7-C** (sau `v0.1.0`, quyết định D35); phần 9 mô tả cách đưa nó vào mà không làm trễ mốc MVP.

---

## 1. Một request đi qua những gì

Đây là thứ quan trọng nhất của cả file. Spring Security, exception handler, validation, transaction — tất cả chỉ là "một trạm" trên đường đi này. Biết trạm nào đứng trước trạm nào thì debug được 80% lỗi.

```mermaid
flowchart LR
    C[Client] --> T["Tomcat<br/>(nhận socket, cấp 1 thread)"]
    T --> F["Filter chain<br/>(Servlet Filter)<br/>🔐 Spring Security nằm ở đây"]
    F --> D["DispatcherServlet<br/>(tìm controller theo URL)"]
    D --> I["HandlerInterceptor"]
    I --> A["Argument resolver<br/>@PathVariable, @RequestBody<br/>+ @Valid"]
    A --> CT["Controller"]
    CT --> S["Service<br/>@Transactional proxy"]
    S --> R["Repository"]
    R --> DB[(PostgreSQL)]
    CT -.->|"trả DTO"| M["HttpMessageConverter<br/>(Jackson: object → JSON)"]
    CT -.->|"ném exception"| E["@RestControllerAdvice"]
```

Ba hệ quả thực tế:

1. **Filter chạy trước `DispatcherServlet`.** Lỗi ném ra trong filter (ví dụ token sai → 401) **không** đi qua `GlobalExceptionHandler` của em. Đây là lý do nhiều người thêm Security xong thấy response 401 không có dạng `ProblemDetail`.
2. **Validation chạy trước khi vào method controller.** `@Valid` sai → `MethodArgumentNotValidException` → controller không hề được gọi. `MethodArgumentTypeMismatchException` em đang bắt (UUID sai định dạng) cũng sinh ra ở trạm này.
3. **Transaction mở ở ranh giới Service, không phải Controller.** Khi method service return, transaction commit. Sau đó Jackson mới serialize — nếu lúc đó còn đụng vào field lazy của entity thì lỗi. Đó là lý do project trả DTO chứ không trả entity.

### Cùng đường đi đó trong FastAPI

```mermaid
flowchart LR
    C[Client] --> U["Uvicorn<br/>(ASGI server, event loop)"]
    U --> MW["Middleware<br/>(CORS, logging)"]
    MW --> RT["Router<br/>(khớp path)"]
    RT --> DP["Dependencies — Depends()<br/>🔐 auth, DB session nằm ở đây"]
    DP --> V["Pydantic validate<br/>path / query / body"]
    V --> PF["Path operation function"]
    PF -.->|"return"| RM["response_model<br/>(lọc + serialize)"]
    PF -.->|"raise"| EH["exception_handler"]
```

| Trạm | Spring | FastAPI |
|---|---|---|
| Server | Tomcat (mặc định 1 thread / request) | Uvicorn (1 event loop, `async`) |
| Chặn trước mọi request | Servlet `Filter` | Middleware |
| Chặn theo từng endpoint | `HandlerInterceptor`, method security | `Depends()` |
| Parse + validate input | Argument resolver + Bean Validation | Pydantic |
| Xử lý | `@RestController` method | Path operation function |
| Object → JSON | Jackson | Pydantic `response_model` |
| Lỗi → response | `@RestControllerAdvice` | `@app.exception_handler` |

🧠 **1.1** Trong `DocumentController.getDocumentById`, client gửi `/api/v1/documents/abc`. Method có được gọi không? Exception sinh ra ở trạm nào, ai biến nó thành 400?
🧠 **1.2** Vì sao một filter ném exception thì `@RestControllerAdvice` không bắt được?

---

## 2. Nền tảng Spring: container, bean, proxy

### 2.1 IoC và Dependency Injection

- **IoC container** (`ApplicationContext`): lúc khởi động, Spring quét class có `@Component`/`@Service`/`@Repository`/`@RestController`/`@Configuration`, tạo object (gọi là **bean**), rồi nối chúng với nhau.
- **DI**: class khai báo nó *cần gì* qua constructor, Spring đưa vào. Em không bao giờ viết `new DocumentServiceImplementation(...)`.
- **Constructor injection** là chuẩn: field `final`, test được bằng cách tự `new` với mock. Em đang dùng cả hai kiểu viết — tự viết constructor (ở service) và `@RequiredArgsConstructor` (ở controller); chúng là một.
- **Scope**: mặc định `singleton` — cả app chỉ có **một** `DocumentServiceImplementation`, mọi thread dùng chung. Hệ quả: **bean không được giữ state theo request** trong field.

### 2.2 Auto-configuration và starter

`spring-boot-starter-data-jpa` trong `pom.xml` không chỉ kéo thư viện về. Nó kéo theo các class auto-config: *"nếu trên classpath có Hibernate và có `spring.datasource.url` thì tự tạo `DataSource`, `EntityManagerFactory`, `TransactionManager`"*. Nguyên tắc: **thêm starter = thay đổi hành vi app**.

Ví dụ quan trọng nhất sắp gặp: chỉ cần thêm `spring-boot-starter-security`, **mọi endpoint lập tức trả 401** và test `DocumentControllerTest` hiện tại sẽ đỏ. Không phải bug — đó là auto-config "secure by default".

### 2.3 Cấu hình

| Việc | Spring | FastAPI |
|---|---|---|
| File cấu hình | `application.yaml` | `.env` + `pydantic-settings` |
| Đọc thành object có kiểu | `@ConfigurationProperties(prefix="app.jwt")` trên 1 `record` | `class Settings(BaseSettings)` |
| Môi trường khác nhau | Profile: `application-dev.yaml`, `SPRING_PROFILES_ACTIVE` | Biến môi trường khác nhau |
| Secret | Biến môi trường, **không commit** | Biến môi trường, **không commit** |

### 2.4 Proxy và AOP — vì sao `@Transactional` "có phép"

Khi một bean có `@Transactional`, thứ được inject vào controller **không phải object của em** mà là một **proxy** bọc quanh nó:

```
controller → [proxy: mở transaction → gọi method thật → commit / rollback] → service thật
```

Hệ quả hay bị hỏi phỏng vấn:

- **Self-invocation:** trong cùng class, `this.methodB()` đi thẳng vào object thật, **bỏ qua proxy** → `@Transactional` trên `methodB` không có tác dụng.
- Method `private` không proxy được.
- Rollback mặc định chỉ cho `RuntimeException`. Checked exception → vẫn commit.
- `@PreAuthorize`, `@Async`, `@Cacheable`, `@Retryable` đều hoạt động bằng đúng cơ chế proxy này — nên đều dính đúng bẫy self-invocation.

**FastAPI không có container và không có proxy.** Tương đương gần nhất:

| Spring | FastAPI |
|---|---|
| Bean singleton | Object tạo ở module level, hoặc trong `lifespan` |
| DI qua constructor | `Depends(get_service)` — hàm trả về thứ cần inject |
| Bean theo request | Dependency dùng `yield` (ví dụ DB session: mở → `yield` → đóng) |
| AOP / proxy | Decorator Python, hoặc dependency |
| `@Transactional` | Tự viết `with session.begin():` — tường minh |

🧠 **2.1** `DocumentServiceImplementation` là singleton. Nếu em thêm field `private Document lastDeleted;` và gán trong `deleteById`, 2 request cùng lúc sẽ gây ra chuyện gì?
🧠 **2.2** `deleteById` gọi `this.findById(id)` (method có `@Transactional(readOnly = true)`). Có transaction read-only nào được mở thêm không? Vì sao?

---

## 3. Web layer

Em đã làm phần lớn. Bảng dưới là để gọi tên và đối chiếu.

| Khái niệm | Spring (project của em) | FastAPI |
|---|---|---|
| Khai báo endpoint | `@GetMapping("/{id}")` | `@router.get("/{doc_id}")` |
| Gom nhóm route | `@RequestMapping("/api/v1/documents")` | `APIRouter(prefix="/api/v1/documents")` |
| Path param | `@PathVariable UUID id` | tham số hàm `doc_id: UUID` |
| Query param | `@RequestParam(required=false) DocumentStatus status` | `status: DocumentStatus \| None = None` |
| Body | `@RequestBody @Valid CreateXRequest req` | tham số kiểu Pydantic model |
| Response DTO | `record DocumentResponse` + MapStruct | Pydantic model + `response_model=` |
| Rule validation | `@NotBlank`, `@Size(max=...)` | `Field(min_length=1, max_length=...)` |
| Status code | `ResponseEntity.noContent().build()` | `status_code=204` trên decorator |
| 201 + `Location` | `ResponseEntity.created(uri).body(dto)` | `response.headers["Location"] = ...` |
| Lỗi nghiệp vụ | `throw new NotFoundException(...)` | `raise HTTPException(404, ...)` hoặc exception riêng |
| Lỗi → JSON thống nhất | `@RestControllerAdvice` + `ProblemDetail` (RFC 9457) | `@app.exception_handler(MyError)` |
| Phân trang | `Pageable` → `Page<T>` | tự viết `limit`/`offset` + model response |
| Upload file | `@RequestParam MultipartFile file` | `file: UploadFile` |
| API docs | springdoc (`/swagger-ui.html`) | có sẵn (`/docs`) |

**Status code cần thuộc** (ngoài 200/201/204/400/404 đã có trong CLAUDE.md):

| Code | Nghĩa | Ví dụ trong project |
|---|---|---|
| `202 Accepted` | Đã nhận, xử lý sau | Upload → pipeline async (S3) |
| `401 Unauthorized` | **Chưa biết anh là ai** (không có / sai token) | Phần 7 |
| `403 Forbidden` | Biết anh là ai, nhưng **không được phép** | Phần 7 |
| `409 Conflict` | Trạng thái tài nguyên không cho phép | ✅ xóa document đang `PROCESSING` |
| `413` / `415` | File quá lớn / sai định dạng | Upload (S3) |
| `422` | Body đúng JSON nhưng sai rule | FastAPI trả mặc định khi validate fail (Spring dùng 400) |
| `429` | Quá nhiều request | Rate limit |
| `502` / `503` / `504` | Service phía sau lỗi / chết / timeout | Java gọi `ai-service` (S4) |

Lưu ý khi nối 2 service ở S4: **FastAPI trả 422 cho lỗi validation, Spring trả 400**. Contract Java ↔ Python phải ghi rõ điều này.

---

## 4. Data layer

### 4.1 JPA trong 6 ý

1. **Entity** là object được Hibernate theo dõi. **Persistence context** = bộ nhớ đệm cấp 1, sống trong 1 transaction.
2. **Dirty checking:** trong transaction, sửa field của entity rồi không gọi `save()` — Hibernate vẫn tự `UPDATE` lúc commit.
3. **Lazy loading:** quan hệ `@OneToMany` mặc định lazy; đụng vào ngoài transaction → `LazyInitializationException`.
4. **N+1:** load 20 `Conversation` rồi lặp qua `getMessages()` → 1 + 20 query. Sửa bằng `JOIN FETCH`, `@EntityGraph` hoặc query thẳng ra DTO.
5. **`equals`/`hashCode`** của entity phải an toàn với proxy — em đã sửa ở commit `e4d1391`.
6. **Flyway** là nguồn sự thật của schema (`V1__init.sql`); Hibernate chỉ `validate`. Mỗi thay đổi schema = 1 file `V<n>__*.sql` mới, **không sửa file cũ**.

### 4.2 Transaction

| Khái niệm | Ý chính |
|---|---|
| ACID | Atomic (tất cả hoặc không), Consistent, Isolated, Durable |
| Ranh giới | `@Transactional` ở **service**; `readOnly = true` cho đọc |
| Propagation | `REQUIRED` (mặc định: dùng chung transaction đang có), `REQUIRES_NEW` (mở cái riêng) |
| Isolation | PostgreSQL mặc định `READ COMMITTED` |
| Lost update | 2 request đọc cùng bản ghi rồi cùng ghi → cái sau đè cái trước |
| Optimistic locking | Cột `@Version`; ghi mà version đã đổi → exception → trả 409. **Dùng ở S3-3** |
| Pessimistic locking | `SELECT ... FOR UPDATE` — khóa thật ở DB |
| Side-effect ngoài DB | Gọi HTTP / ghi file **trong** transaction → rollback không hoàn tác được. Dùng `@TransactionalEventListener(AFTER_COMMIT)` |
| Connection pool | HikariCP, mặc định 10 connection. Giữ transaction lâu (ví dụ chờ AI trả lời) = cạn pool |

### 4.3 Đối chiếu FastAPI

| Spring | Python |
|---|---|
| JPA / Hibernate | SQLAlchemy 2.x (ORM) — hoặc SQLModel |
| `JpaRepository` | Tự viết hàm query với `select(...)` |
| Persistence context | `Session` |
| `@Transactional` | `with session.begin():` |
| Flyway | Alembic |
| HikariCP | Pool của SQLAlchemy engine |

Trong project này `ai-service` **không dùng PostgreSQL** — nó dùng Qdrant (vector store). PostgreSQL thuộc về Java. Em chỉ cần biết bảng trên để đọc hiểu project FastAPI khác.

🧠 **4.1** Vì sao không nên gọi `ai-service` (mất 30 giây) bên trong một method `@Transactional`? Nêu 2 thứ bị ảnh hưởng.

---

## 5. Bảo mật — khái niệm trước, framework sau

Đọc phần này trước khi đụng tới Spring Security. Framework chỉ là cách *cài đặt* những ý dưới đây.

### 5.1 Authentication và Authorization

| | Câu hỏi | Thất bại trả | Ví dụ |
|---|---|---|---|
| **Authentication** (AuthN) | Anh là ai? | `401` | Đăng nhập, kiểm tra token |
| **Authorization** (AuthZ) | Anh được làm gì? | `403` | Chỉ `ADMIN` được xóa; chỉ chủ document được đọc |

Authorization có 2 tầng, tầng thứ hai hay bị quên:

- **Theo vai trò (role):** `ADMIN` / `USER`.
- **Theo quyền sở hữu (ownership):** user A không được đọc document của user B dù cả hai đều là `USER`. Quên tầng này = lỗ hổng **IDOR / Broken Object Level Authorization** — đứng đầu OWASP API Security Top 10.

### 5.2 Lưu mật khẩu

- **Không bao giờ** lưu plaintext, không mã hóa hai chiều, không dùng MD5/SHA-256 trần.
- Dùng hàm băm **chậm có chủ đích + có salt**: **BCrypt** (mặc định của Spring) hoặc **Argon2id** (OWASP khuyến nghị cho hệ thống mới).
- "Chậm" là tính năng: brute-force 1 tỷ lần thử trở nên không khả thi. Salt nằm ngay trong chuỗi hash, không cần cột riêng.
- BCrypt chỉ dùng 72 byte đầu của mật khẩu → validate độ dài tối đa.
- Login sai: trả cùng một thông báo cho "sai email" và "sai mật khẩu" (chống dò tài khoản).

### 5.3 Session và Token

| | Session (stateful) | Token / JWT (stateless) |
|---|---|---|
| Server lưu gì | Bảng session (RAM / Redis) | Không lưu gì |
| Client giữ gì | Cookie chứa session ID | Token, gửi qua header `Authorization: Bearer <token>` |
| Đăng xuất / thu hồi | Dễ — xóa session | **Khó** — token vẫn hợp lệ tới khi hết hạn |
| Scale nhiều instance | Cần session store dùng chung | Tự nhiên — instance nào cũng verify được |
| Hợp với | Web truyền thống render ở server | API cho SPA, mobile, service-to-service |

Project của em là REST API + frontend tách rời + có thêm 1 service Python → **token** là lựa chọn tự nhiên. Nhưng phải nói được nhược điểm (thu hồi khó) khi phỏng vấn.

### 5.4 CORS và CSRF — hai thứ hay bị nhầm

- **CORS** *không phải* cơ chế bảo vệ server. Nó là luật của **trình duyệt**: JS ở `localhost:5173` gọi API ở `localhost:8080` (khác origin) thì trình duyệt hỏi server "có cho phép origin này không?". curl/Postman không bị ảnh hưởng. Em sẽ gặp nó ở **S6-1** khi nối frontend.
- **CSRF**: trang độc lợi dụng việc trình duyệt **tự động gửi cookie** để thực hiện request thay nạn nhân. Chỉ là vấn đề khi auth dựa vào cookie. API dùng header `Authorization: Bearer` → trình duyệt không tự gửi → được phép tắt CSRF protection. Phải nói được *lý do* này, không chỉ "tutorial bảo tắt".
- **XSS**: script độc chạy trong trang của em → đọc được `localStorage` → lấy token. Đây là lý do có tranh luận "lưu token ở đâu" (phần 6.4).

---

## 6. JWT

### 6.1 Cấu trúc

JWT là chuỗi 3 phần ngăn bởi dấu chấm: `header.payload.signature`, mỗi phần là Base64URL.

```
eyJhbGciOiJIUzI1NiJ9 . eyJzdWIiOiI0MiIsInJvbGUiOiJVU0VSIiwiZXhwIjoxNzYzMDAwMDAwfQ . 3f9a…
       header                                   payload                              signature
  {"alg":"HS256"}        {"sub":"42","role":"USER","exp":1763000000}        HMAC(header.payload, secret)
```

**Hai điều phải khắc cốt:**

1. Payload **chỉ được encode, không được mã hóa**. Ai cầm token cũng đọc được → không bỏ mật khẩu, email nhạy cảm, hay `storagePath` vào đây.
2. Thứ bảo vệ token là **chữ ký**. Sửa 1 ký tự trong payload → chữ ký không khớp → server từ chối. JWT đảm bảo **toàn vẹn**, không đảm bảo **bí mật**.

### 6.2 Claims chuẩn

| Claim | Nghĩa | Ghi chú |
|---|---|---|
| `sub` | Subject — ID của user | Dùng ID, đừng dùng email (email đổi được) |
| `exp` | Thời điểm hết hạn | **Bắt buộc có** |
| `iat` | Thời điểm phát hành | |
| `iss` / `aud` | Ai phát hành / dành cho ai | Quan trọng khi có nhiều service |
| `jti` | ID của token | Dùng cho danh sách thu hồi |
| (tự thêm) | `role`, `scope` | Càng ít càng tốt |

### 6.3 Thuật toán ký

| | HS256 (đối xứng) | RS256 / ES256 (bất đối xứng) |
|---|---|---|
| Khóa | 1 secret dùng cho cả ký và verify | Private key để ký, public key để verify |
| Ai verify được | Ai có secret — và người đó **cũng ký được** | Ai cũng verify được, chỉ nơi giữ private key ký được |
| Hợp với | 1 service tự phát tự kiểm | Nhiều service cùng verify token từ 1 auth server |

Với project này: Java vừa phát vừa verify → **HS256 là đủ**. Secret ≥ 256 bit, lấy từ biến môi trường.

### 6.4 Access token và refresh token

Vấn đề: token không thu hồi được → muốn an toàn thì phải sống ngắn → nhưng user không muốn đăng nhập lại mỗi 15 phút.

```mermaid
sequenceDiagram
    participant C as Client
    participant J as Java API
    participant DB as PostgreSQL
    C->>J: POST /auth/login (email, password)
    J->>DB: tìm user, so BCrypt hash
    J-->>C: access token (15 phút) + refresh token (7 ngày)
    C->>J: GET /documents — Authorization: Bearer <access>
    Note over J: verify chữ ký + exp<br/>KHÔNG query DB
    J-->>C: 200
    C->>J: GET /documents (access đã hết hạn)
    J-->>C: 401
    C->>J: POST /auth/refresh (refresh token)
    J->>DB: refresh token còn hợp lệ? chưa bị thu hồi?
    J-->>C: access token mới (+ refresh mới: rotation)
```

- **Access token:** ngắn (5–15 phút), stateless, gửi kèm mọi request.
- **Refresh token:** dài, **lưu ở DB (dạng hash)** → thu hồi được → đây là chỗ "đăng xuất" thật sự xảy ra.
- **Rotation:** mỗi lần refresh cấp refresh token mới và vô hiệu cái cũ; thấy cái cũ bị dùng lại = dấu hiệu bị đánh cắp.
- **Lưu ở client:** `localStorage` (dễ, nhưng XSS đọc được) hoặc cookie `HttpOnly; Secure; SameSite` (JS không đọc được, nhưng phải nghĩ tới CSRF). Cách phổ biến: access token giữ trong bộ nhớ JS, refresh token trong cookie HttpOnly.

### 6.5 Lỗi kinh điển

| Lỗi | Hậu quả |
|---|---|
| Không kiểm tra `exp` | Token sống mãi |
| Chấp nhận `alg: none` hoặc tin `alg` từ header | Kẻ tấn công tự ký token. Luôn **cố định thuật toán** ở phía verify |
| Secret ngắn / commit lên git | Ai cũng phát được token admin |
| Bỏ dữ liệu nhạy cảm vào payload | Lộ dữ liệu |
| Access token sống 30 ngày | Mất token = mất tài khoản 30 ngày |
| Tin `role` trong token mãi mãi | User bị hạ quyền vẫn còn quyền cũ tới khi token hết hạn — đây là đánh đổi phải chấp nhận có ý thức |

Thử ngay: dán một token vào <https://jwt.io> để thấy payload đọc được không cần secret.

🧠 **6.1** Server không lưu access token. Vậy làm sao nó biết token là thật?
🧠 **6.2** User bấm "Đăng xuất". Với JWT thuần, điều gì *thật sự* xảy ra ở server? Access token cũ còn dùng được không? Em chấp nhận hay xử lý, bằng cách nào?

---

## 7. Spring Security

### 7.1 Kiến trúc: nó chỉ là một chuỗi filter

Nhìn lại sơ đồ phần 1: Spring Security nằm ở trạm **Filter**, trước `DispatcherServlet`.

```mermaid
flowchart TB
    R[Request] --> SFC
    subgraph SFC["SecurityFilterChain"]
        direction TB
        F1["CorsFilter"] --> F2["CsrfFilter (tắt cho API stateless)"]
        F2 --> F3["BearerTokenAuthenticationFilter<br/>đọc header → verify JWT → tạo Authentication"]
        F3 --> F4["ExceptionTranslationFilter<br/>chưa xác thực → 401 · thiếu quyền → 403"]
        F4 --> F5["AuthorizationFilter<br/>kiểm tra rule theo URL"]
    end
    SFC --> DS["DispatcherServlet → Controller"]
    F3 -.->|"ghi vào"| SCH["SecurityContextHolder<br/>(ThreadLocal)"]
    DS -.->|"đọc từ"| SCH
```

### 7.2 Từ vựng

| Thành phần | Vai trò |
|---|---|
| `SecurityFilterChain` | Bean em khai báo: URL nào mở, URL nào cần đăng nhập, dùng cơ chế auth nào |
| `Authentication` | Object "ai đang gọi": principal + authorities + đã xác thực chưa |
| `SecurityContextHolder` | Nơi giữ `Authentication` của request hiện tại (theo thread) |
| `AuthenticationManager` / `AuthenticationProvider` | Nơi thực sự kiểm tra email + mật khẩu |
| `UserDetailsService` | "Cho username, trả về user + hash + quyền" — em viết, đọc từ bảng `app_user` |
| `PasswordEncoder` | `BCryptPasswordEncoder` — `encode()` lúc đăng ký, `matches()` lúc login |
| `GrantedAuthority` | Một quyền. Role là authority có tiền tố `ROLE_` |
| `AuthenticationEntryPoint` | Quyết định response khi **401** |
| `AccessDeniedHandler` | Quyết định response khi **403** |
| `JwtEncoder` / `JwtDecoder` | Ký / verify JWT (có sẵn, dựa trên Nimbus) |
| `@PreAuthorize("hasRole('ADMIN')")` | Phân quyền ở tầng method (cần `@EnableMethodSecurity`) |

### 7.3 Hai cách làm JWT trong Spring

| | A. Tự viết filter + thư viện `jjwt` | B. Dùng OAuth2 Resource Server có sẵn |
|---|---|---|
| Cách làm | Viết class `extends OncePerRequestFilter`, tự parse token, tự set `SecurityContextHolder` | Thêm starter, khai báo `JwtDecoder`, gọi `.oauth2ResourceServer(o -> o.jwt(...))` |
| Lượng code tự viết | Nhiều | Ít |
| Rủi ro tự làm sai | Cao hơn (quên kiểm tra `exp`, nuốt exception…) | Thấp — framework lo |
| Xuất hiện ở | Đa số tutorial, nhiều codebase cũ | Tài liệu chính thức của Spring |

**Đề xuất:** làm theo **B** cho project (ít code hơn, đúng hướng Spring khuyến nghị), nhưng **đọc hiểu được A** vì phỏng vấn hay hỏi "filter JWT của em làm gì". Về bản chất B chính là A đã được viết sẵn: `BearerTokenAuthenticationFilter` làm đúng việc của filter tự viết.

Hình dáng config theo cách B (minh họa, không phải lời giải):

```java
@Bean
SecurityFilterChain api(HttpSecurity http) throws Exception {
    return http
        .csrf(csrf -> csrf.disable())                         // lý do: phần 5.4
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/v1/auth/**").permitAll()
            .anyRequest().authenticated())
        .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
        .build();
}
```

Lấy user hiện tại trong controller, rồi truyền **ID** xuống service (service không nên biết tới `Jwt`):

```java
@GetMapping("/{id}")
ResponseEntity<DocumentResponse> get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
    UUID userId = UUID.fromString(jwt.getSubject());
    return ResponseEntity.ok(documentService.findById(id, userId));
}
```

### 7.4 Bẫy em chắc chắn sẽ gặp

1. **Thêm starter → mọi test `@WebMvcTest` đỏ (401/403).** Cần `spring-security-test`: `.with(jwt())` trên request hoặc `@WithMockUser`.
2. **401/403 không có dạng `ProblemDetail`** vì chúng sinh ra ở filter, không qua `GlobalExceptionHandler`. Muốn thống nhất format thì tự viết `AuthenticationEntryPoint` và `AccessDeniedHandler`.
3. **Swagger UI bị chặn** → phải `permitAll()` cho `/swagger-ui/**` và `/v3/api-docs/**`.
4. **Thứ tự `requestMatchers` có ý nghĩa** — rule khớp đầu tiên thắng; `anyRequest()` phải ở cuối.
5. **`hasRole("ADMIN")` tìm authority `ROLE_ADMIN`**; `hasAuthority("ADMIN")` tìm đúng `ADMIN`. Nhầm → 403 khó hiểu.
6. **CORS phải cấu hình trong Security** (`http.cors(...)`), nếu không request preflight `OPTIONS` bị chặn 401 trước khi tới cấu hình CORS của MVC.
7. **Tên starter đã đổi ở Spring Boot 4** (nhóm security/OAuth2 có thêm tiền tố `security-`). Đừng copy `pom.xml` từ tutorial Boot 3 — lấy tên đúng từ <https://start.spring.io>.
8. **Tutorial cũ dùng `WebSecurityConfigurerAdapter` hoặc `.and()`** — đã bị xóa. Chỉ dùng kiểu lambda như snippet trên.

🧠 **7.1** Request tới `/api/v1/documents` không có header `Authorization`. Filter nào phát hiện, ai quyết định trả 401, và controller có được gọi không?
🧠 **7.2** `SecurityContextHolder` dùng `ThreadLocal`. Điều gì xảy ra với thông tin user khi em chuyển việc sang thread khác bằng `@Async` (pipeline ở S3-3)?

---

## 8. FastAPI

### 8.1 Bộ khung tối thiểu

```python
from fastapi import FastAPI, APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field

class IngestRequest(BaseModel):                 # = Request DTO + Bean Validation
    document_id: str
    file_path: str = Field(min_length=1)

class IngestResponse(BaseModel):                # = Response DTO
    document_id: str
    chunk_count: int

router = APIRouter(prefix="/ingest", tags=["ingest"])   # = @RequestMapping

@router.post("", response_model=IngestResponse, status_code=202)
def ingest(req: IngestRequest, svc: IngestService = Depends(get_ingest_service)):
    return svc.ingest(req)                      # controller mỏng, logic ở service

app = FastAPI()
app.include_router(router)
```

Chạy: `uvicorn app.main:app --reload`. Docs tự sinh ở `/docs`.

### 8.2 Bốn khác biệt tư duy so với Spring

1. **Tường minh thay vì phép thuật.** Không container, không proxy, không annotation scan. Dependency là *hàm*; "wiring" là `Depends(...)` ngay trên chữ ký hàm.
2. **Kiểu dữ liệu là contract.** Type hint + Pydantic vừa validate, vừa serialize, vừa sinh docs. Sai kiểu → 422 tự động.
3. **`async def` và `def` khác nhau thật sự.** `async def` chạy trên event loop — gọi code blocking (`requests.get`, `time.sleep`, SDK đồng bộ) trong đó sẽ **đứng cả server**. `def` thường thì FastAPI đẩy sang thread pool. Quy tắc an toàn: chưa chắc thư viện có async → dùng `def`.
4. **Không có cấu trúc thư mục bắt buộc.** Em phải tự giữ kỷ luật layered: `routers/` · `schemas/` · `services/` · `core/` (config, security).

### 8.3 Auth trong FastAPI — cùng bài toán phần 7

```python
import jwt                                     # PyJWT
from typing import Annotated
from fastapi.security import HTTPBearer, HTTPAuthorizationCredentials

bearer = HTTPBearer()                          # đọc header Authorization: Bearer ...

def current_user(cred: Annotated[HTTPAuthorizationCredentials, Depends(bearer)]) -> CurrentUser:
    try:
        claims = jwt.decode(cred.credentials, settings.jwt_secret, algorithms=["HS256"])
    except jwt.InvalidTokenError:              # sai chữ ký, hết hạn, sai định dạng
        raise HTTPException(401, "Invalid token", headers={"WWW-Authenticate": "Bearer"})
    return CurrentUser(id=claims["sub"], role=claims["role"])

def require_admin(user: Annotated[CurrentUser, Depends(current_user)]) -> CurrentUser:
    if user.role != "ADMIN":
        raise HTTPException(403, "Forbidden")
    return user

@router.get("/me")
def me(user: Annotated[CurrentUser, Depends(current_user)]):
    return user
```

| Spring Security | FastAPI |
|---|---|
| `SecurityFilterChain` (khai báo tập trung, mặc định khóa hết) | `Depends(current_user)` trên từng route / router (mặc định mở hết) |
| `BearerTokenAuthenticationFilter` | `HTTPBearer` / `OAuth2PasswordBearer` |
| `JwtDecoder` | `jwt.decode(..., algorithms=[...])` |
| `@AuthenticationPrincipal` | Giá trị trả về của dependency |
| `@PreAuthorize("hasRole('ADMIN')")` | Dependency lồng nhau (`require_admin`) |
| `BCryptPasswordEncoder` | `pwdlib` (Argon2 / BCrypt) |
| `AuthenticationEntryPoint` | `HTTPException(401)` |
| `spring-security-test` | `app.dependency_overrides[current_user] = lambda: fake_user` |

**Khác biệt đáng nhớ nhất:** Spring Security *khóa mặc định*, quên cấu hình thì bị 401. FastAPI *mở mặc định*, quên `Depends` thì endpoint **công khai**. Cách chống quên: gắn dependency ở cấp router — `APIRouter(dependencies=[Depends(current_user)])`.

### 8.4 Phần còn lại của FastAPI, theo sprint

| Cần cho | Khái niệm FastAPI | Tương đương Spring |
|---|---|---|
| S4-1 | `lifespan` (khởi tạo Qdrant client, model 1 lần) | Bean singleton / `@PostConstruct` |
| S4-1 | `pydantic-settings` | `@ConfigurationProperties` |
| S4-1 | `/health` | Actuator health |
| S4-1 | `BackgroundTasks` (việc nhẹ sau khi trả response) | `@Async` |
| S4-2 | Middleware đọc header correlation ID | `OncePerRequestFilter` + MDC |
| S5-1 | `StreamingResponse` / `sse-starlette` | `SseEmitter` |
| Mọi lúc | `pytest` + `TestClient` + `dependency_overrides` | `@WebMvcTest` + `MockMvc` + `@MockitoBean` |

---

## 9. Áp dụng vào `smart-doc-assistant`

### 9.1 Hai bài toán auth khác nhau trong project

```mermaid
flowchart LR
    U["Người dùng<br/>(browser)"] -->|"① JWT của user<br/>Authorization: Bearer"| J["backend-api<br/>(Java :8080)"]
    J -->|"② Service-to-service<br/>secret nội bộ"| P["ai-service<br/>(FastAPI :8000)"]
    J --> PG[(PostgreSQL)]
    P --> Q[(Qdrant)]
```

**① User → Java:** toàn bộ phần 5–7. Java là nơi duy nhất phát và kiểm tra JWT của user.

**② Java → Python:** `ai-service` **không nên biết khái niệm user** và **không nên mở ra internet**. Hai lớp bảo vệ, từ đơn giản tới chặt:

1. **Cô lập mạng:** trong `docker-compose` (S6-2) không publish port 8000 ra host; chỉ `backend-api` gọi được qua network nội bộ.
2. **Secret dùng chung:** Java gửi header `X-Internal-Token`, FastAPI kiểm tra bằng 1 dependency gắn ở cấp app. So sánh bằng `secrets.compare_digest` (chống timing attack).

Quyền truy cập dữ liệu (ai được hỏi trên document nào) **quyết định ở Java** rồi Java mới gọi Python với danh sách `document_id` đã được lọc. Python tin Java. Đây là một quyết định kiến trúc đáng viết thành ADR ở Sprint 7.

### 9.2 Thay đổi cụ thể theo tầng

| Tầng | Việc cần làm |
|---|---|
| **Schema** (`V<n>__add_users.sql`) | Bảng `app_user` (`id`, `email` unique, `password_hash`, `role`, `created_at`) — tránh tên `user` vì là từ khóa của PostgreSQL. Bảng `refresh_token` (`token_hash`, `user_id`, `expires_at`, `revoked_at`). Thêm `owner_id` (FK, NOT NULL) vào `document` và `conversation` + index |
| **Dữ liệu cũ** | Document hiện có chưa có chủ → migration phải gán cho 1 user mặc định *trước* khi đặt `NOT NULL` |
| **Module mới** `modules/auth` | `AuthController` (`/register`, `/login`, `/refresh`, `/logout`), `AuthService`, DTO request/response, `UserRepository` |
| **Config** | `SecurityConfig` (filter chain, `PasswordEncoder`, `JwtEncoder`/`JwtDecoder`), `@ConfigurationProperties` cho secret + thời hạn token |
| **`DocumentService`** | Mọi method nhận thêm `userId`. Query đổi thành lọc theo chủ: `findByIdAndOwnerId(id, userId)`; `DocumentSpec` thêm điều kiện `owner_id` |
| **Lỗi** | `AuthenticationEntryPoint` + `AccessDeniedHandler` trả `ProblemDetail` cho thống nhất với `GlobalExceptionHandler` |
| **DTO** | `password_hash` không bao giờ có trong response; cân nhắc có nên trả `ownerId` hay không (Data Protection trong CLAUDE.md) |
| **Test** | Sửa `DocumentControllerTest` cho có user; thêm test bảng dưới |

### 9.3 Quyết định thiết kế đáng suy nghĩ: 404 hay 403?

User A gọi `GET /documents/{id}` với ID document của user B.

- Trả **403** → vô tình xác nhận "document này có tồn tại".
- Trả **404** → không lộ gì. Và nó rơi ra tự nhiên từ `findByIdAndOwnerId(...)` trả `Optional.empty()` → `NotFoundException` em đã có.

Đa số API chọn 404 cho tài nguyên thuộc người khác, giữ 403 cho "sai vai trò". Dùng chính query để kiểm tra quyền (thay vì load rồi `if`) còn tránh được việc quên kiểm tra.

### 9.4 Danh sách test tối thiểu (test-first theo luật v4)

| Tình huống | Kỳ vọng |
|---|---|
| Không có token | 401 |
| Token sai chữ ký / hết hạn | 401 |
| Token hợp lệ, document của mình | 200 |
| Token hợp lệ, document của người khác | 404 |
| LIST chỉ trả document của mình | 200, không lẫn |
| DELETE document của người khác | 404, bản ghi vẫn còn |
| Đăng ký email trùng | 409 |
| Login sai mật khẩu / sai email | 401, cùng thông báo |
| Response đăng ký / login | Không chứa `password` hay hash |
| Refresh token đã bị thu hồi | 401 |

### 9.5 Auth đụng tới các sprint khác thế nào

- **S3 (pipeline async):** thread nền không có `SecurityContext`. Truyền `userId` **như tham số**, đừng đọc từ `SecurityContextHolder` trong worker.
- **S5 (SSE):** `EventSource` của trình duyệt **không set được header `Authorization`**. Frontend phải dùng `fetch` + đọc stream. Đừng đưa token lên query string (lộ trong log).
- **S6 (frontend + Docker):** cấu hình CORS; JWT secret đưa vào qua biến môi trường của compose.
- **S7 (observability):** thêm `userId` vào MDC cạnh correlation ID để log truy được theo người dùng.

### 9.6 Làm lúc nào

Auth chạm vào schema và mọi query, nên chèn giữa chừng sẽ đẩy lùi mốc MVP 31/12. Ba lựa chọn:

| Lựa chọn | Ưu | Nhược |
|---|---|---|
| **Sau `v0.1.0`, như 1 mục của Sprint 7** *(đề xuất)* | Không ảnh hưởng MVP; lúc đó đã có đủ endpoint để thấy auth tác động thật; có ngay câu chuyện "thêm multi-tenancy vào hệ thống đang chạy" | Phải sửa lại query và test đã viết |
| Thay cho Stretch A/B ở Phase C | Giữ đúng luật "tối đa 1 stretch" | Mất content generation |
| Ngay bây giờ, trước S3 | Không phải sửa lại về sau | Trễ MVP ~1 tuần; học Security khi nền MVC/JPA còn chưa vững |

Trong lúc chờ: **đọc phần 5 và 6 ngay được** (thuần khái niệm, ~2 giờ) vì chúng là câu hỏi phỏng vấn độc lập với code. Phần 7 để dành tới lúc thật sự code.

---

## 10. Các chủ đề backend còn lại

Mỗi mục: ý chính + chỗ dùng trong project. Đào sâu khi tới sprint đó.

### 10.1 Concurrency và async

| | Spring | FastAPI |
|---|---|---|
| Mô hình mặc định | 1 thread / request (blocking) | 1 event loop (non-blocking) |
| Việc chạy nền | `@Async` + `TaskExecutor` | `BackgroundTasks`, hoặc hàng đợi (Celery / arq) |
| I/O nhiều | Virtual threads (`spring.threads.virtual.enabled=true`) | `async def` + `await` |
| Việc nặng CPU | Thread pool riêng | Process riêng (GIL) |

Dùng ở **S3-3** (PROCESSING → READY/ERROR). Phải trả lời được: executor đầy thì sao, app restart giữa chừng thì document kẹt ở trạng thái nào.

### 10.2 Gọi service khác

- Spring: `RestClient` (đồng bộ, hiện đại) · `WebClient` (reactive, cần cho streaming). Python: `httpx`.
- **Luôn đặt timeout** (connect + read). Không timeout = 1 service treo kéo treo cả hệ thống.
- **Retry chỉ cho thao tác idempotent** → vì vậy `/ingest` phải idempotent (S4-1), và chat stream thì không retry (S7).
- Circuit breaker: service phía sau chết liên tục → ngừng gọi một lúc, trả lỗi nhanh.

### 10.3 Streaming (SSE) — S5

`text/event-stream`, server đẩy từng token. Spring MVC: `SseEmitter`; FastAPI: `StreamingResponse`. Điểm khó: client ngắt giữa chừng, timeout riêng cho stream, lưu message khi nào.

### 10.4 Caching và Redis

`@Cacheable` / `@CacheEvict` (lại là proxy). Câu hỏi thật sự không phải "cache thế nào" mà "**khi nào xóa cache**". Project hiện chưa cần; biết để trả lời "user tăng 100 lần thì làm gì". Redis còn dùng cho rate limit, session, danh sách thu hồi token.

### 10.5 Scheduling — S7

`@Scheduled` quét document kẹt `PROCESSING`. Chạy 2 instance → job chạy 2 lần → cần khóa phân tán (ShedLock).

### 10.6 Observability — S7

- **Logging:** SLF4J + Logback, có cấp độ; không log mật khẩu, token, nội dung tài liệu.
- **MDC + correlation ID:** 1 ID theo request xuyên Java → Python.
- **Actuator:** `/actuator/health`, metrics. Không mở toàn bộ actuator ra ngoài.

### 10.7 Testing

| Loại | Spring | FastAPI |
|---|---|---|
| Unit (service, mock repo) | JUnit 5 + Mockito ✅ | `pytest` + mock |
| Web slice (chỉ tầng controller) | `@WebMvcTest` + `MockMvc` ✅ | `TestClient` + `dependency_overrides` |
| Data slice | `@DataJpaTest` | — |
| Integration với DB thật | `@SpringBootTest` + Testcontainers (đang trong nợ kỹ thuật) | `pytest` + container |
| Có auth | `spring-security-test` | override dependency `current_user` |

### 10.8 Đóng gói và vận hành — S6

Dockerfile multi-stage, chạy non-root, healthcheck, cấu hình qua biến môi trường (12-factor), graceful shutdown, CI chạy test trên mỗi PR.

### 10.9 Thiết kế API

Versioning (`/api/v1`), idempotency (PUT/DELETE idempotent, POST thì không → `Idempotency-Key`), pagination (offset vs cursor), giới hạn `size` tối đa, allowlist cho cột sort (đang trong nợ kỹ thuật), rate limiting.

---

## 11. Thứ tự học đề xuất

| # | Nội dung | Khi nào | Ước lượng | Kết quả kiểm chứng |
|---|---|---|---|---|
| 1 | Phần 1 + 2 (pipeline, bean, proxy) | Ngay — vá lỗ hổng Sprint 1 | 2–3 giờ | Trả lời 🧠 1.x, 2.x không mở code |
| 2 | Phần 5 + 6 (khái niệm bảo mật, JWT) | Tuần này, xen kẽ S2 | 2 giờ | Vẽ lại sơ đồ 6.4 từ trí nhớ; giải mã 1 token trên jwt.io |
| 3 | Phần 4.2 (transaction, locking) | Trước S3-3 | 1–2 giờ | Giải thích lost update bằng ví dụ document |
| 4 | Phần 8.1, 8.2, 8.4 (FastAPI) | Trước S4 | 3 giờ + làm tutorial chính thức | `/health` + 1 endpoint có Pydantic model, có test |
| 5 | Phần 10.1–10.3 | Theo S3 → S5 | theo sprint | DoD của sprint |
| 6 | Phần 7 + 9 (Spring Security, áp dụng) | Sau `v0.1.0` | 1–1.5 tuần | 10 test ở mục 9.4 xanh |
| 7 | Phần 8.3 (auth FastAPI) | Cùng lúc với #6 | 0.5 ngày | `ai-service` từ chối request thiếu `X-Internal-Token` |

## 12. Câu hỏi phỏng vấn phải trả lời được

1. Request đi từ trình duyệt tới DB qua những tầng nào? Filter khác Interceptor chỗ nào?
2. Bean là gì? Singleton bean có thread-safe không?
3. `@Transactional` hoạt động thế nào? Kể 3 trường hợp nó không có tác dụng.
4. N+1 là gì, phát hiện và sửa thế nào?
5. Authentication khác Authorization? 401 khác 403?
6. JWT gồm gì? Vì sao server không cần lưu mà vẫn tin được? Payload có bí mật không?
7. Session và JWT — khi nào chọn cái nào? Làm sao đăng xuất với JWT?
8. Vì sao BCrypt mà không phải SHA-256?
9. CORS là gì, ai thực thi? Vì sao API dùng Bearer token được tắt CSRF?
10. Làm sao đảm bảo user A không đọc được document của user B? (IDOR)
11. Service Java gọi service Python — xác thực giữa chúng thế nào?
12. Thread-per-request của Spring MVC khác event loop của FastAPI ra sao? Gọi code blocking trong `async def` thì chuyện gì xảy ra?

## 13. Tài liệu

- Spring Security — kiến trúc servlet: <https://docs.spring.io/spring-security/reference/servlet/architecture.html>
- Spring Security — JWT resource server: <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html>
- Spring Boot reference: <https://docs.spring.io/spring-boot/reference/>
- FastAPI tutorial (làm tuần tự, đặc biệt mục *Dependencies* và *Security*): <https://fastapi.tiangolo.com/tutorial/>
- JWT — RFC 7519: <https://datatracker.ietf.org/doc/html/rfc7519> · công cụ giải mã: <https://jwt.io>
- OWASP Cheat Sheets (Password Storage, JWT, Authentication): <https://cheatsheetseries.owasp.org/>
- OWASP API Security Top 10: <https://owasp.org/API-Security/>
