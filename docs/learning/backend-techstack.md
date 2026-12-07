# Backend Tech Stack — học gì, vì sao, đánh đổi gì

> **Viết cho:** em — đang làm `smart-doc-assistant` (Spring Boot + PostgreSQL + FastAPI), muốn học thêm Go, Kafka, Redis, Docker
> **Mục tiêu:** với mỗi công nghệ, trả lời được 4 câu: *nó giải quyết vấn đề gì · hoạt động thế nào · khi nào KHÔNG nên dùng · chọn nó thì trả giá gì*
> **Liên quan:** `docs/plans/2026-11-16-implementation-plan-v5.md` (các quyết định `D01…D35`) · `go-for-spring-developers.md` · `spring-boot-backend-va-fastapi.md` · `roadmap-swe-va-ai-engineer.md`

**Cách dùng file này**

- Không đọc một lèo. Mỗi mục ghi rõ **học khi nào** — đọc ngay trước lúc cần.
- Mỗi mục có **Lab**: bài nhỏ 1–3 giờ, làm trong thư mục riêng ngoài project. Chưa làm lab thì coi như chưa học.
- Câu 🧠 trả lời vào `docs/learning-log.md`, luôn có vế *"nếu không làm thì vỡ chỗ nào"*.
- Snippet là để minh họa khái niệm, không phải lời giải cho task trong plan.

---

## 0. Bản đồ

| Công nghệ | Giải quyết vấn đề gì (1 câu) | Học khi nào | Ước lượng | Dùng thật ở đâu |
|---|---|---|---|---|
| **Docker** | Đóng gói app + môi trường thành 1 thứ chạy giống nhau ở mọi máy | Trước S6 (12/2026) | 8–10 giờ | Project 1 — S6-2 |
| **PostgreSQL sâu** | Đọc/ghi đúng và nhanh khi có nhiều request cùng lúc | Rải từ S3 tới S7 | 10–12 giờ | Project 1 — S3-3, S7 |
| **Redis** | Dữ liệu nhỏ, cần cực nhanh, dùng chung giữa nhiều instance | S7-C (auth), rồi project 2 | 10–12 giờ | Project 1 — tùy chọn; Project 2 |
| **Go** | Viết service mạng nhỏ, nhanh, dễ đọc luồng chạy | Project 2 (sau Tết 2027) | 25–35 giờ | Project 2 |
| **Kafka** | Nhiều service cùng phản ứng với 1 sự kiện, không cần biết nhau | Nửa sau project 2 | 15–20 giờ | Project 2 |
| gRPC · Kubernetes · Cloud | Xem mục 8 | Sau project 2 | Mức khái niệm | — |

**Thứ tự: Docker → PostgreSQL sâu → Redis → Go → Kafka.** Lý do ở mục 10.

---

## 1. Năm câu hỏi trước khi thêm một công nghệ

Thêm công nghệ rất dễ. Mỗi cái thêm vào là thêm một thứ có thể chết lúc 2 giờ sáng. Trước khi thêm, tự hỏi:

1. **Vấn đề cụ thể nào đang đau?** Có đo được không? ("List endpoint p95 = 800ms" là vấn đề. "Sợ sau này chậm" thì chưa phải.)
2. **Thứ đang có đã giải quyết được chưa?** PostgreSQL làm được hàng đợi (`SKIP LOCKED`), full-text search, JSON, vector (`pgvector`). Một index đúng thường thắng một lớp cache.
3. **Phải vận hành thêm gì?** Deploy, backup, giám sát, nâng version, và một loại lỗi mới.
4. **Nó chết thì hệ thống ra sao?** Chậm đi (chấp nhận được) hay sập (không chấp nhận được)?
5. **Sau này bỏ nó có khó không?**

> **Luật ngón tay cái: "PostgreSQL trước".** Chỉ thêm kho dữ liệu thứ 2 khi chỉ ra được con số mà Postgres không đạt. Trong project 1, Qdrant là ngoại lệ có chủ đích — xem D03 trong plan, nơi cái giá của nó được ghi rõ.

Mọi bảng "Đánh đổi" trong file này là câu 3, 4, 5 áp dụng cho từng công nghệ.

---

## 2. Docker

**Học khi nào:** trước S6-2. **Vấn đề nó giải quyết:** "máy em chạy được mà" — khác version Java, thiếu thư viện hệ thống, khác biến môi trường.

### Mô hình trong đầu

```mermaid
flowchart LR
    DF["Dockerfile<br/>(công thức)"] -->|"docker build"| IMG["Image<br/>(bản đóng gói, chỉ đọc,<br/>gồm nhiều layer)"]
    IMG -->|"docker push"| REG[("Registry")]
    IMG -->|"docker run"| C1["Container 1<br/>(process đang chạy)"]
    IMG -->|"docker run"| C2["Container 2"]
    C1 --- V[("Volume<br/>dữ liệu sống lâu hơn container")]
```

- **Image** = file hệ thống + lệnh khởi động, đóng băng. Giống `class`.
- **Container** = một **process bình thường của Linux**, bị cô lập (namespaces: thấy file system, mạng, danh sách process riêng) và bị giới hạn tài nguyên (cgroups). Giống `object`.
- **Không phải máy ảo:** container dùng chung kernel với máy chủ → khởi động trong mili giây, nhưng cô lập yếu hơn VM. (Trên macOS, Docker Desktop chạy một máy ảo Linux nhỏ, container nằm trong đó.)

### Khái niệm lõi

| Khái niệm | Ý chính | Vì sao quan trọng |
|---|---|---|
| **Layer + build cache** | Mỗi lệnh trong Dockerfile tạo 1 layer. Layer không đổi thì dùng lại cache; một layer đổi thì **mọi layer sau nó** phải build lại | Thứ tự lệnh quyết định build 5 giây hay 5 phút |
| **Multi-stage build** | Stage 1 có đủ công cụ để build; stage 2 chỉ copy kết quả sang image chạy | Image nhỏ, không chứa source và công cụ build |
| **Volume** | Thư mục nằm ngoài container, sống sót khi container bị xóa | Không có volume = xóa container là mất DB |
| **Network trong Compose** | Mỗi service là 1 hostname. `localhost` bên trong container là **chính container đó** | Java gọi Python bằng `http://ai-service:8000`, không phải `localhost:8000` |
| **Publish port** | `127.0.0.1:8080:8080` = cổng máy chủ → cổng container | Không publish thì chỉ container khác gọi được — đó là điều mong muốn cho DB |
| **Cấu hình qua env** | Cùng 1 image chạy ở dev/prod, chỉ khác biến môi trường | Secret không nằm trong image |
| **Healthcheck** | Lệnh Docker chạy định kỳ để biết container "sẵn sàng" chứ không chỉ "đang chạy" | `depends_on: condition: service_healthy` dựa vào đây |
| **PID 1 và tín hiệu** | `docker stop` gửi `SIGTERM` cho process số 1, chờ ~10 giây rồi `SIGKILL` | Viết `ENTRYPOINT` dạng mảng (`["java","-jar","app.jar"]`) để app nhận được tín hiệu và tắt tử tế |
| **Non-root** | Mặc định container chạy bằng root | Thêm `USER` để giảm thiệt hại nếu app bị chiếm |

Thứ tự lệnh và cache — đây là ý quan trọng nhất của Dockerfile:

```dockerfile
# --- Stage build ---
FROM <image có JDK + Maven> AS build
WORKDIR /app
COPY pom.xml .                 # 1. Chỉ copy file khai báo dependency
RUN mvn dependency:go-offline  # 2. Tải dependency → layer này được cache
COPY src ./src                 # 3. Source đổi thường xuyên → đặt SAU
RUN mvn package -DskipTests    # 4. Chỉ bước này chạy lại khi sửa code

# --- Stage chạy ---
FROM <image chỉ có JRE>
# ... tạo user thường, COPY --from=build file jar, ENTRYPOINT dạng mảng
```

Nếu đảo bước 1–2 xuống sau bước 3, mỗi lần sửa 1 dòng code là tải lại toàn bộ dependency.

### Vì sao dùng, và cái giá

| | Chạy thẳng trên máy | **Docker** | Máy ảo |
|---|---|---|---|
| Giống nhau giữa các máy | ❌ | ✅ | ✅ |
| Khởi động | Tức thì | Mili giây – giây | Phút |
| Cô lập | Không | Vừa (chung kernel) | Mạnh |
| Tốn tài nguyên | Ít nhất | Ít | Nhiều |
| **Cái giá** | Lệch môi trường | Thêm 1 lớp phải hiểu khi debug (mạng, volume, quyền file); image phải được build, lưu, quét lỗ hổng | Nặng, chậm |

**Khi nào không cần:** script chạy 1 lần trên máy mình; lúc đang code hằng ngày (chạy app bằng IDE, chỉ chạy DB trong Docker — đúng như em đang làm).

### Bẫy hay gặp

1. **`localhost` trong container.** Lỗi kinh điển của S6-2: Java trong container gọi `localhost:8000` và không thấy Python.
2. **Mount volume sai chỗ → mất dữ liệu.** Ví dụ thật ngay trong project: image `postgres:18` lưu dữ liệu ở `/var/lib/postgresql/18/docker`, còn `docker-compose.yml` mount vào `/var/lib/postgresql/data`. Tự kiểm chứng xem dữ liệu có sống sót qua `docker compose down` không.
3. **`docker compose down -v`** xóa luôn volume. Khác `down` thường.
4. **Tag `latest`.** Hôm nay và tháng sau là 2 image khác nhau. Luôn ghim version (project đã làm: `qdrant/qdrant:v1.19.1`).
5. **Secret nằm trong image.** `COPY .env` hoặc `ENV API_KEY=...` → ai kéo image về cũng đọc được, kể cả khi layer sau đã xóa file. Dùng `.dockerignore` và truyền env lúc chạy.
6. **`depends_on` không đợi "sẵn sàng".** Thiếu `condition: service_healthy` thì nó chỉ đợi container *khởi động*.

### Lab (3 bài, ~4 giờ)

1. Chạy 1 container Postgres **không** volume → tạo bảng → xóa container → chạy lại → bảng đâu? Thêm volume, lặp lại.
2. Viết Dockerfile 1 stage cho một app Spring "hello". Xem kích thước (`docker images`). Chuyển sang multi-stage, so sánh.
3. Sửa 1 dòng source rồi build lại — đọc output để xem layer nào `CACHED`. Đảo thứ tự `COPY`, build lại, so sánh thời gian.

🧠 **Docker-1.** Container A và B cùng chạy từ 1 image. A ghi file `/tmp/x`. B có thấy không? Vì sao?
🧠 **Docker-2.** Vì sao image chạy production không nên chứa Maven và source code? Nêu 2 lý do khác nhau.
🧠 **Docker-3.** Healthcheck báo Postgres "healthy" lúc khởi động. 10 phút sau Postgres chết. App Java của em phải tự có những gì để không treo?

**Kubernetes** là bước tiếp theo của Docker (chạy container trên nhiều máy, tự khởi động lại, tự scale). Hiện tại chỉ cần biết 4 từ: Pod, Deployment, Service, probe. Chưa học sâu — xem mục 8.

---

## 3. PostgreSQL sâu hơn

**Học khi nào:** phần locking trước S3-3; phần index + `EXPLAIN` ở S7-B (đo p95). **Vì sao ưu tiên cao:** đây là mảng bị hỏi nhiều nhất trong phỏng vấn backend, và là thứ em dùng hằng ngày.

### 3.1 Index

Không có index, tìm 1 dòng = đọc cả bảng (`Seq Scan`). Index B-tree là cây đã sắp xếp: tìm trong vài bước.

| Ý | Chi tiết |
|---|---|
| Index giúp | `WHERE`, `JOIN`, `ORDER BY`, và đôi khi trả kết quả mà không cần đọc bảng (index-only scan) |
| Index nhiều cột | `(status, created_at)` dùng tốt cho `WHERE status = ?` và `WHERE status = ? ORDER BY created_at`. Lọc **chỉ** theo `created_at` thì nhìn chung không tận dụng tốt — thứ tự cột là quan trọng |
| Cái giá | Mỗi `INSERT`/`UPDATE`/`DELETE` phải cập nhật **mọi** index → ghi chậm hơn; tốn disk và RAM |
| Khi Postgres bỏ qua index | Bảng nhỏ; điều kiện khớp quá nhiều dòng (vd `status = 'READY'` khi 95% là `READY`); bọc cột trong hàm (`WHERE lower(title) = ?`) |

Công cụ duy nhất đáng tin: `EXPLAIN (ANALYZE, BUFFERS) <câu query>`. Đừng đoán — đọc plan.

### 3.2 Transaction và isolation

ACID nói ngắn: **A** tất cả hoặc không gì cả · **C** ràng buộc luôn đúng · **I** các transaction chạy song song không giẫm lên nhau · **D** đã commit thì không mất.

Chữ **I** có nhiều mức, mức càng cao càng đúng nhưng càng dễ bị hủy và phải thử lại:

| Mức (PostgreSQL) | Chặn được | Vẫn có thể xảy ra | Cái giá |
|---|---|---|---|
| **Read Committed** (mặc định) | Đọc dữ liệu chưa commit | *Lost update* khi làm kiểu đọc → tính → ghi; 2 lần đọc trong 1 transaction ra 2 kết quả | Rẻ nhất |
| **Repeatable Read** | Cả transaction thấy 1 ảnh chụp cố định; ghi đè lên dòng người khác vừa sửa → bị hủy | Một số bất thường liên quan nhiều dòng (write skew) | Phải viết code thử lại khi bị hủy |
| **Serializable** | Kết quả như thể chạy lần lượt từng cái | — | Bị hủy nhiều hơn, thông lượng thấp hơn |

**MVCC:** Postgres giữ nhiều phiên bản của 1 dòng → người đọc không chặn người ghi và ngược lại. Cái giá: phiên bản cũ thành rác, `VACUUM` phải dọn.

### 3.3 Ba cách chống ghi đè lẫn nhau

Đây chính là D23 trong plan.

| Cách | Câu lệnh | Hợp khi | Cái giá |
|---|---|---|---|
| **Atomic conditional update** | `UPDATE … SET status='READY' WHERE id=? AND status='PROCESSING'` → xem số dòng | Luật viết được thành 1 điều kiện | Mỗi luật 1 câu query riêng |
| **Optimistic lock** (`@Version`) | `UPDATE … WHERE id=? AND version=?` | Xung đột hiếm; user sửa form | Phải xử lý trường hợp thua: báo lỗi hay thử lại |
| **Pessimistic lock** | `SELECT … FOR UPDATE` rồi mới sửa | Xung đột thường xuyên; logic nhiều bước | Giữ khóa lâu → người khác phải chờ; khóa 2 dòng theo thứ tự khác nhau → **deadlock** |

`SELECT … FOR UPDATE SKIP LOCKED` = "lấy 1 dòng chưa ai khóa". Nhiều worker cùng chạy câu này sẽ mỗi người nhận 1 job khác nhau → **biến Postgres thành hàng đợi** mà không cần broker.

### 3.4 Connection pool

Mỗi connection Postgres là 1 process riêng trên server — đắt. App dùng pool (HikariCP, mặc định 10 connection) và mượn–trả.

Hệ quả thực tế, gắn thẳng vào S3-3: `@Transactional` giữ 1 connection **suốt thời gian method chạy**. Gọi HTTP sang Python (vài phút) bên trong transaction → 10 job là cạn pool → mọi request khác treo chờ connection. **Không làm I/O chậm bên trong transaction.**

### 3.5 N+1

Lấy 1 list N phần tử, rồi với mỗi phần tử chạy thêm 1 query → N+1 query. Phát hiện bằng `show-sql` hoặc đếm query trong test. Sửa bằng `JOIN FETCH`, `@EntityGraph`, hoặc DTO projection (cách project đang dùng cho list — R4).

### Đánh đổi tổng hợp

| Chọn | Được | Mất |
|---|---|---|
| Thêm index | Đọc nhanh | Ghi chậm, tốn chỗ |
| Isolation cao hơn | Đúng hơn | Nhiều transaction bị hủy, phải thử lại |
| Chuẩn hóa (normalize) | Không trùng lặp, sửa 1 nơi | Phải JOIN |
| Phi chuẩn hóa | Đọc nhanh, không JOIN | Dữ liệu trùng → có thể lệch nhau |
| Pool lớn hơn | Nhiều request cùng lúc | DB quá tải; thường pool **nhỏ** lại nhanh hơn |

### Lab (~5 giờ)

1. Tạo bảng `document` thử, bơm 1 triệu dòng bằng `generate_series`. `EXPLAIN (ANALYZE)` cho `WHERE status = 'ERROR' ORDER BY created_at DESC LIMIT 20` — trước và sau khi tạo index `(status, created_at)`. Ghi lại 2 con số thời gian.
2. Mở 2 cửa sổ `psql`. Tái hiện **lost update**: cả hai `BEGIN`, cùng đọc `chunk_count`, cùng `UPDATE` thành giá trị +1, cùng `COMMIT`. Kết quả +1 hay +2? Sửa bằng 3 cách ở mục 3.3.
3. Bảng `job(id, status)`. 2 cửa sổ cùng chạy `SELECT … WHERE status='NEW' LIMIT 1 FOR UPDATE SKIP LOCKED` trong transaction. Mỗi bên nhận dòng nào?

🧠 **PG-1.** `OFFSET 100000 LIMIT 20` chậm vì sao, dù có index? Keyset pagination sửa điều đó thế nào? (D09, D30)
🧠 **PG-2.** Bảng `document` có 95% dòng `READY`. Index trên `status` có giúp `WHERE status = 'READY'` không? Còn `WHERE status = 'PROCESSING'`?
🧠 **PG-3.** Watchdog và job ingest cùng `UPDATE` 1 document. Với conditional update, ai thắng, và người thua biết bằng cách nào?

---

## 4. Redis

**Học khi nào:** S7-C (denylist cho JWT, rate limit) — tùy chọn; chính thức ở project 2.

**Vấn đề nó giải quyết:** dữ liệu nhỏ, đọc/ghi cực nhiều, cần dùng chung giữa nhiều instance của app — mà đưa vào Postgres thì quá chậm hoặc quá phí.

### Mô hình trong đầu

Một server giữ `key → cấu trúc dữ liệu` **trong RAM**. Lệnh được thực thi **lần lượt từng cái một** (một luồng xử lý lệnh) → mỗi lệnh đơn là nguyên tử, không cần khóa.

| Cấu trúc | Lệnh tiêu biểu | Dùng cho |
|---|---|---|
| **String** | `GET` `SET k v EX 60` `INCR` `SET k v NX EX 30` | Cache, bộ đếm, idempotency key, khóa |
| **Hash** | `HSET` `HGETALL` | Object có nhiều field (session) |
| **List** | `LPUSH` `BRPOP` | Hàng đợi đơn giản |
| **Set** | `SADD` `SISMEMBER` | Tập hợp, kiểm tra thành viên |
| **Sorted Set** | `ZADD` `ZRANGEBYSCORE` | Bảng xếp hạng, rate limit cửa sổ trượt |
| **Stream** | `XADD` `XREADGROUP` | Log sự kiện có consumer group (Kafka thu nhỏ) |
| **Pub/Sub** | `PUBLISH` `SUBSCRIBE` | Phát tin tức thì — **không lưu**, ai offline là lỡ |

### Các mẫu dùng phải thuộc

**1. Cache-aside** — mẫu cache phổ biến nhất.

```mermaid
sequenceDiagram
    participant A as App
    participant R as Redis
    participant DB as PostgreSQL
    Note over A,DB: ĐỌC
    A->>R: GET doc:42
    alt có (hit)
        R-->>A: dữ liệu
    else không có (miss)
        A->>DB: SELECT
        A->>R: SET doc:42 … EX 300
    end
    Note over A,DB: GHI
    A->>DB: UPDATE
    A->>R: DEL doc:42
```

Khi ghi thì **xóa** key chứ không cập nhật — 2 request ghi gần nhau có thể cập nhật cache sai thứ tự, còn xóa thì lần đọc sau tự lấy bản đúng.

**2. Rate limit.** `INCR user:42:minute:1024` + `EXPIRE 60`; vượt N thì trả 429. Đơn giản nhưng cho phép dồn gấp đôi ở ranh giới 2 cửa sổ → cửa sổ trượt hoặc token bucket nếu cần chính xác.

**3. Idempotency key.** `SET idem:<key> 1 NX EX 86400` — chỉ request đầu tiên `SET` thành công. Dùng cho "bấm thanh toán 2 lần".

**4. Denylist cho JWT.** Token không thu hồi được (D35) → khi logout, lưu id của token vào Redis với TTL = thời gian còn lại của token.

**5. Khóa phân tán.** `SET lock:x <giá-trị-ngẫu-nhiên> NX PX 30000`; khi nhả phải kiểm tra đúng giá trị của mình mới xóa. Bẫy: việc đang làm lâu hơn TTL → khóa hết hạn → người khác vào → 2 bên cùng chạy. Với việc cần **đúng tuyệt đối**, đừng chỉ dựa vào khóa Redis — để DB làm trọng tài (unique constraint, conditional update).

### Bốn vấn đề của cache

| Tên | Chuyện gì xảy ra | Cách giảm |
|---|---|---|
| **Dữ liệu cũ** (stale) | DB đã đổi, cache chưa | Xóa key khi ghi; TTL ngắn làm lưới an toàn |
| **Stampede** | 1 key nóng hết hạn → 1000 request cùng miss → cùng đập vào DB | Khóa cho 1 request dựng lại; làm mới sớm |
| **Penetration** | Hỏi liên tục key không tồn tại → luôn miss → luôn vào DB | Cache cả kết quả "không có" với TTL ngắn |
| **Avalanche** | Rất nhiều key hết hạn cùng lúc | Cộng thêm thời gian ngẫu nhiên vào TTL |

### Vì sao dùng, và cái giá

| | Chỉ PostgreSQL | Cache trong process (Caffeine) | **Redis** |
|---|---|---|---|
| Tốc độ đọc | ms | ns — nhanh nhất | Dưới 1 ms + 1 chặng mạng |
| Dùng chung giữa nhiều instance | ✅ | ❌ mỗi instance 1 bản, có thể lệch | ✅ |
| Sống sót khi restart app | ✅ | ❌ | ✅ |
| Phải vận hành thêm | Không | Không | 1 service nữa |
| **Cái giá chính** | Chậm hơn cho dữ liệu nóng | Lệch giữa các instance | **Cùng 1 dữ liệu ở 2 nơi** → phải lo đồng bộ (đúng nguyên tắc P2 bị vi phạm có chủ đích); tốn RAM; mặc định có thể mất vài giây dữ liệu gần nhất khi sập |

**Khi nào KHÔNG dùng Redis làm cache:**
- Query chậm vì thiếu index → thêm index trước.
- Dữ liệu phải chính xác tuyệt đối tại mọi thời điểm (số dư tài khoản).
- Chỉ có 1 instance và dữ liệu nhỏ → Caffeine đủ.
- Chưa đo. Cache che giấu query tệ chứ không sửa nó.

**Độ bền:** Redis ghi xuống disk bằng snapshot (RDB) và/hoặc log lệnh (AOF), nhưng cấu hình mặc định vẫn có thể mất dữ liệu vài giây cuối. Coi dữ liệu trong Redis là **mất được** trừ khi đã cấu hình và hiểu rõ. Khi đầy RAM, hành vi phụ thuộc `maxmemory-policy` (mặc định là từ chối ghi; cache thường đặt `allkeys-lru`).

*Ghi chú:* Redis đổi giấy phép năm 2024; **Valkey** là bản fork mã nguồn mở, API tương thích. Học cái nào cũng dùng được cho cái kia.

### Trong `smart-doc-assistant`

Hiện tại project **chưa cần** Redis, và nói được điều đó là điểm cộng. Hai chỗ có lý do thật để thêm ở S7:
- **Rate limit `POST /conversations/{id}/messages`** — mỗi lần gọi tốn tiền Gemini. Đây là lý do tốt nhất.
- **Denylist / refresh token** cho JWT.

Cache danh sách document thì **không** đáng: query đã nhanh, lại phải lo xóa cache mỗi lần status đổi.

### Lab (~5 giờ)

1. Chạy Redis bằng Docker, dùng `redis-cli` thử từng cấu trúc trong bảng trên. Thử `SET k v NX` 2 lần.
2. Viết rate limiter cửa sổ cố định (10 request/phút/user) trong 1 app nhỏ. Viết test: request thứ 11 → 429; sau 60 giây → được lại.
3. Cache-aside cho `GET /items/{id}` + xóa key khi `DELETE`. Viết test chứng minh: sau `DELETE`, `GET` trả 404 chứ không trả bản cache.

🧠 **Redis-1.** Vì sao khi ghi lại **xóa** key cache thay vì cập nhật? Vẽ 2 request ghi chạy xen nhau.
🧠 **Redis-2.** `INCR` rồi `EXPIRE` là 2 lệnh. App chết giữa 2 lệnh thì key đó ra sao? Sửa thế nào?
🧠 **Redis-3.** Redis sập hoàn toàn. Với mỗi cách dùng (cache, rate limit, denylist JWT), app nên **cho qua** hay **chặn**? Vì sao khác nhau?

---

## 5. Kafka

**Học khi nào:** nửa sau project 2, sau khi đã vững Go + Postgres. **Không** đưa vào project 1.

**Vấn đề nó giải quyết:** một sự kiện xảy ra ("chuyển tiền thành công") và nhiều nơi cần biết (thông báo, chống gian lận, thống kê). Nếu service gốc gọi HTTP tới từng nơi thì: nó phải biết tất cả, phải chờ tất cả, và 1 nơi chết là kéo theo nó.

### Mô hình trong đầu: một cuốn sổ chỉ ghi thêm

```mermaid
flowchart LR
    P["Producer"] -->|"key = userId"| T
    subgraph T["Topic: transfer.completed"]
        P0["Partition 0: 0 1 2 3 4 →"]
        P1["Partition 1: 0 1 2 →"]
        P2["Partition 2: 0 1 2 3 →"]
    end
    P0 --> A1["Consumer A1"]
    P1 --> A1
    P2 --> A2["Consumer A2"]
    subgraph G1["Group: notification"]
        A1
        A2
    end
    P0 --> B1["Consumer B1"]
    P1 --> B1
    P2 --> B1
    subgraph G2["Group: analytics"]
        B1
    end
```

Khác biệt cốt lõi với hàng đợi thường: **message không bị xóa khi đã đọc**. Nó nằm lại theo thời gian lưu (retention). Mỗi nhóm consumer tự nhớ mình đọc tới đâu (**offset**). Vì vậy nhiều nhóm đọc cùng 1 topic độc lập, và có thể **đọc lại từ đầu**.

### Khái niệm lõi

| Khái niệm | Ý chính | Hệ quả |
|---|---|---|
| **Topic / Partition** | Topic chia thành nhiều partition; mỗi partition là 1 log có thứ tự | Partition là đơn vị để scale |
| **Key** | Cùng key → cùng partition | **Thứ tự chỉ được đảm bảo trong 1 partition.** Muốn các sự kiện của 1 user đúng thứ tự → key = userId |
| **Consumer group** | Trong 1 group, mỗi partition chỉ do 1 consumer đọc | Thêm consumer để xử lý song song; nhiều consumer hơn số partition thì thừa |
| **Offset commit** | Consumer báo "tôi xử lý xong tới đây" | Chết trước khi commit → khởi động lại sẽ **đọc lại** message đó |
| **Rebalance** | Consumer vào/ra group → chia lại partition | Trong lúc chia lại, việc xử lý tạm dừng |
| **Replication, `acks`** | Mỗi partition có bản sao trên nhiều broker. `acks=all` = chờ các bản sao đồng bộ xác nhận | Bền hơn ↔ chậm hơn |
| **Retention / compaction** | Xóa theo thời gian/kích thước, hoặc chỉ giữ bản mới nhất của mỗi key | Kafka không phải database để query |
| **Consumer lag** | Khoảng cách giữa message mới nhất và chỗ consumer đang đọc | Chỉ số sức khỏe quan trọng nhất |
| **KRaft** | Từ Kafka 4.0 không còn ZooKeeper | Tài liệu cũ còn nhắc ZooKeeper — bỏ qua |

### Ba mức đảm bảo giao nhận

| Mức | Nghĩa | Thực tế |
|---|---|---|
| At-most-once | Có thể mất, không trùng | Commit trước khi xử lý |
| **At-least-once** | Không mất, **có thể trùng** | Xử lý xong mới commit — mặc định thực dụng |
| Exactly-once | Không mất, không trùng | Kafka chỉ làm được cho chuỗi đọc-xử lý-ghi **bên trong Kafka**. Gửi email, ghi DB ngoài thì không |

Kết luận phải thuộc: **consumer phải idempotent** (P3). Ví dụ: lưu `event_id` đã xử lý vào bảng có unique constraint; gặp lại thì bỏ qua.

### Vấn đề ghi 2 nơi, và Outbox pattern

Service vừa phải `COMMIT` vào DB vừa phải gửi message vào Kafka. Hai việc này **không chung transaction**:

- Commit rồi gửi → app chết ở giữa → DB có, Kafka không → sự kiện mất.
- Gửi rồi commit → commit fail → Kafka có sự kiện về việc chưa từng xảy ra.

Em đã gặp đúng dạng bài này ở D12 và D22 (commit DB rồi mới xóa file / giao việc nền).

```mermaid
flowchart LR
    S["Service"] -->|"1 transaction"| DB[("PostgreSQL<br/>bảng nghiệp vụ + bảng outbox")]
    DB --> R["Relay<br/>(đọc outbox, gửi, đánh dấu đã gửi)"]
    R --> K["Kafka"]
```

**Outbox:** ghi sự kiện vào bảng `outbox` **trong cùng transaction** với dữ liệu nghiệp vụ. Một tiến trình riêng đọc bảng đó và gửi sang Kafka, thử lại tới khi thành công. Cái giá: thêm 1 bảng, 1 tiến trình, độ trễ nhỏ; relay có thể gửi trùng → lại cần consumer idempotent.

### So sánh — chọn cái nào

| | `@Async` trong process | Postgres `SKIP LOCKED` | RabbitMQ | Redis Streams | **Kafka** |
|---|---|---|---|---|---|
| Mô hình | Thread pool | Bảng job | Hàng đợi + định tuyến | Log trong RAM | Log phân tán trên disk |
| Sống sót khi app restart | ❌ | ✅ | ✅ | Tùy cấu hình | ✅ |
| Giữ message sau khi đọc | — | Tùy mình | ❌ (ack là xóa) | ✅ | ✅ đọc lại được |
| Nhiều nhóm đọc độc lập | ❌ | Tự làm | Cần cấu hình thêm | ✅ | ✅ |
| Thông lượng | Thấp | Vừa | Vừa–cao | Cao | Rất cao |
| Vận hành | Không gì | Không gì thêm | 1 broker | Đã có Redis | **Nặng nhất** |
| Hợp khi | MVP, mất job chấp nhận được (D22) | 1 loại job, đã có Postgres | Hàng đợi việc, retry từng message, định tuyến linh hoạt | Đã dùng Redis, lượng vừa | Nhiều consumer, cần replay, lượng lớn |

**Khi nào KHÔNG dùng Kafka:**
- 1 bên gửi – 1 bên nhận, lượng nhỏ → bảng job trong Postgres.
- Cần câu trả lời ngay → HTTP/gRPC.
- Team nhỏ, chưa ai vận hành được.

**Cái giá chung của mọi hệ thống hướng sự kiện:** dữ liệu "sẽ nhất quán sau một lúc" chứ không ngay lập tức; có message trùng; thứ tự chỉ trong partition; debug khó hơn vì không có stack trace xuyên service (→ cần correlation ID, S7-B).

### Trong `smart-doc-assistant`

Nếu dùng Kafka thì: upload → sự kiện `document.uploaded` → nhóm worker ingest → `document.ingested`. Được: job sống sót qua restart, thêm worker dễ, bỏ được watchdog. Mất: thêm broker, outbox, consumer idempotent — cho một hệ thống 1 user. **Không đáng.** Nhưng trình bày được đoạn này chính là câu trả lời cho "user tăng 100 lần thì sao".

### Lab (~8 giờ)

1. Chạy Kafka 1 node bằng Docker (image `apache/kafka`). Dùng CLI có sẵn: tạo topic 3 partition, gửi và đọc message.
2. Chạy 2 consumer cùng group → xem partition được chia. Tắt 1 cái → xem rebalance. Thêm 1 group khác → nó đọc lại từ đầu.
3. Gửi message có key (`user-1`, `user-2`). Xác nhận mọi message của `user-1` vào cùng 1 partition và đúng thứ tự.
4. Viết consumer: xử lý xong rồi mới commit. Giết nó ngay sau khi xử lý, trước khi commit → khởi động lại → message bị xử lý 2 lần. Sửa bằng bảng `processed_event`.

🧠 **Kafka-1.** Topic có 3 partition, group có 5 consumer. Chuyện gì xảy ra với 2 consumer thừa? Muốn xử lý nhanh hơn thì làm gì?
🧠 **Kafka-2.** Vì sao "exactly-once" của Kafka không cứu được việc gửi email 2 lần?
🧠 **Kafka-3.** Dùng key = `userId`. Một user cực kỳ nhiều giao dịch. Chuyện gì xảy ra với partition của user đó, và với các user khác chung partition?

---

## 6. Go

Em đã có file riêng: **`go-for-spring-developers.md`** (bảng đối chiếu Spring ↔ Go, 8 bẫy, bài tập `doclite`). Mục này chỉ bổ sung phần *vì sao* và *đánh đổi*.

### Vì sao học ngôn ngữ backend thứ 2

Không phải để CV dài hơn. Go bắt em tự viết những thứ Spring làm hộ (đọc path variable, map lỗi sang status, mở/đóng transaction). Viết xong thì em phân biệt được **khái niệm backend** với **phép màu của Spring** — đúng vào các lỗ hổng em từng có (MVC pipeline, `Optional`, ranh giới transaction).

### Go so với Java/Spring

| | **Go** | **Java + Spring** |
|---|---|---|
| Triển khai | 1 file binary, image vài chục MB, khởi động tức thì | JVM, image lớn hơn, khởi động vài giây |
| RAM lúc rảnh | Thấp | Cao hơn |
| Xử lý song song | Goroutine + channel là phần lõi của ngôn ngữ | Virtual threads (Java 21+) thu hẹp khoảng cách |
| Xử lý lỗi | Giá trị trả về, thấy rõ từng bước | Exception, gọn hơn nhưng ẩn luồng đi |
| Hệ sinh thái | Thư viện nhỏ, tự lắp ghép | Spring Data / Security / Batch có sẵn, trưởng thành |
| Lượng code | Nhiều dòng hơn cho cùng việc | Ít hơn nhờ annotation |
| **Cái giá** | Không có khung lớn → tự quyết cấu trúc, tự viết nhiều; kiểu dữ liệu kém biểu cảm hơn (không có enum đóng) | "Phép màu" khó debug khi không chạy; nặng |

Go hay gặp ở: service mạng nhỏ, công cụ hạ tầng (Docker, Kubernetes viết bằng Go), hệ thống cần nhiều kết nối đồng thời. Java hay gặp ở: nghiệp vụ lớn và phức tạp, ngân hàng, doanh nghiệp. **Đọc JD của công ty em nhắm tới** để biết họ dùng gì — đừng đoán.

### Bộ thư viện đề xuất cho project 2

| Việc | Lựa chọn | Vì sao |
|---|---|---|
| HTTP | `net/http` (thư viện chuẩn) | Từ Go 1.22 router chuẩn đã đủ dùng; ít phụ thuộc |
| PostgreSQL | `pgx` + `sqlc` | Viết SQL thật, `sqlc` sinh code có kiểu → hiểu DB hơn là dùng ORM |
| Migration | `goose` | Tương đương Flyway |
| Log | `log/slog` | Có sẵn, log có cấu trúc |
| Redis | `go-redis` | Phổ biến nhất |
| Kafka | `franz-go` hoặc `segmentio/kafka-go` | Thuần Go, không cần cgo |
| Test | `testing` + `httptest` + `testcontainers-go` | Cùng triết lý với Testcontainers bên Java |

---

## 7. Service nói chuyện với nhau

| | **REST / JSON** | **gRPC** | **Message (Kafka, RabbitMQ)** |
|---|---|---|---|
| Kiểu | Hỏi – đáp, đồng bộ | Hỏi – đáp, đồng bộ; có streaming 2 chiều | Bất đồng bộ, không chờ trả lời |
| Contract | OpenAPI (không bắt buộc) | File `.proto` bắt buộc, sinh code 2 phía | Schema của message |
| Dễ debug | ✅ `curl` | Cần công cụ riêng | Khó nhất |
| Hiệu năng | Đủ dùng | Nhanh hơn (nhị phân, HTTP/2) | Tùy |
| Hai bên dính nhau | Chặt: bên kia chết là fail | Chặt | Lỏng: bên kia chết vẫn gửi được |
| Dùng khi | API public, giữa ít service (project 1 — D02) | Nhiều service nội bộ, cần contract chặt | Phát sự kiện, việc chạy nền, giảm phụ thuộc |

---

## 8. Phần còn lại — cần biết tới mức nào

| Chủ đề | Mức cần cho intern | Học khi nào |
|---|---|---|
| **Git** | Thành thạo: branch, rebase, giải quyết conflict, PR | Đang làm |
| **CI/CD** (GitHub Actions) | Tự viết được pipeline chạy test | S7-A |
| **Linux + mạng** (TCP, DNS, HTTP/1.1 vs 2, TLS) | Giải thích được "gõ URL rồi Enter thì chuyện gì xảy ra" | Rải đều, đọc dần |
| **Observability** (log, metric, trace) | Làm được correlation ID; biết Prometheus/Grafana/OpenTelemetry là gì | S7-B |
| **Reverse proxy / load balancer** (Nginx) | Khái niệm; biết TLS kết thúc ở đâu | Khi deploy lần đầu |
| **Cloud** (AWS/GCP) | Deploy 1 app lên 1 lần cho biết | Sau project 2 |
| **Kubernetes** | Khái niệm: Pod, Deployment, Service, probe | Sau project 2, không học sâu |
| **System design nền** | CAP, replication, sharding, idempotency, backpressure | Đọc *Designing Data-Intensive Applications* song song project 2 |

---

## 9. Project 2 đề xuất: một bài toán cần cả Go + Redis + Kafka

Công nghệ chỉ "vào đầu" khi nó có **lý do tồn tại** trong bài toán. Đề xuất: **ví mini (payment ledger)**.

```mermaid
sequenceDiagram
    actor C as Client
    participant API as Go API
    participant R as Redis
    participant DB as PostgreSQL
    participant RL as Outbox relay
    participant K as Kafka
    participant N as Notification consumer

    C->>API: POST /transfers (Idempotency-Key)
    API->>R: rate limit theo user
    API->>DB: BEGIN
    API->>DB: khóa 2 tài khoản theo thứ tự id
    API->>DB: ghi 2 bút toán (nợ / có) + dòng outbox
    API->>DB: COMMIT
    API-->>C: 201
    RL->>DB: đọc outbox chưa gửi
    RL->>K: transfer.completed (key = accountId)
    K->>N: consume
    N->>N: bỏ qua nếu event_id đã xử lý
```

| Công nghệ | Lý do thật để có mặt | Khái niệm học được |
|---|---|---|
| Go | Service nhỏ, nhiều request đồng thời | Toàn bộ `go-for-spring-developers.md` |
| PostgreSQL | Tiền không được sai 1 đồng | Transaction, khóa dòng, tránh deadlock bằng thứ tự khóa, constraint số dư ≥ 0 |
| Redis | Chặn spam; chặn nhanh request trùng | Rate limit, idempotency key — và vì sao **unique constraint trong DB** mới là đảm bảo thật |
| Kafka | Thông báo không được làm chậm hay làm hỏng giao dịch | Outbox, at-least-once, consumer idempotent, key để giữ thứ tự |
| Docker | Chạy cả 5 thứ bằng 1 lệnh | Compose nhiều service |

**Tiêu chí hoàn thành đo được:** chạy k6 với 100 kết nối chuyển tiền qua lại giữa 10 tài khoản trong 60 giây → tổng tiền toàn hệ thống **không đổi**, không tài khoản nào âm, số thông báo = số giao dịch thành công.

**Đánh đổi của đề xuất này:**
- *Được:* đúng chủ đề phỏng vấn fintech (idempotency, nhất quán, đồng thời); mỗi công nghệ đều có lý do; có con số để kể.
- *Mất:* bài toán "phải đúng tuyệt đối" khó test hơn; ~8–10 tuần.
- *Phương án nhẹ hơn:* **rút gọn link + thống kê lượt bấm** (Redis cache cho redirect, Kafka cho sự kiện click). Dễ hơn, kinh điển hơn, nhưng ít gây ấn tượng và ít bài toán đồng thời.

Em chọn. Ghi lựa chọn và lý do vào learning log trước khi bắt đầu.

---

## 10. Thứ tự học, và vì sao

| # | Học | Vì sao ở vị trí này |
|---|---|---|
| 1 | **Docker** | Project 1 cần ngay (S6). Mọi lab phía sau đều chạy bằng Docker |
| 2 | **PostgreSQL sâu** | Em đang dùng hằng ngày; bị hỏi nhiều nhất; là nền để hiểu vì sao cần Redis và Kafka |
| 3 | **Redis** | Nhỏ, học nhanh, thấy kết quả ngay; có chỗ dùng trong S7 |
| 4 | **Go** | Cần một khoảng thời gian liền mạch → đầu project 2 |
| 5 | **Kafka** | Khó nhất và trừu tượng nhất; cần vững transaction + idempotency trước mới thấy nó giải quyết gì |

**Hai luật:**
- **Mỗi lúc chỉ 1 thứ mới.** Vừa học Go vừa học Kafka thì khi lỗi không biết lỗi do cái nào.
- **Không học công nghệ trước khi gặp vấn đề nó giải quyết.** Học Kafka trước khi tự mình đụng bài toán "commit rồi mới giao việc" (D22) thì chỉ nhớ được từ vựng.

---

## 11. Câu hỏi phỏng vấn phải trả lời được

**Docker**
1. Image khác container thế nào? Container khác máy ảo thế nào?
2. Vì sao thứ tự lệnh trong Dockerfile ảnh hưởng tốc độ build?
3. Dữ liệu DB trong container nằm ở đâu? Xóa container thì sao?

**PostgreSQL**
4. Index hoạt động thế nào? Vì sao không index mọi cột?
5. Các mức isolation; mặc định của Postgres là gì; lost update là gì và chống thế nào?
6. Optimistic vs pessimistic locking — khi nào dùng cái nào?
7. N+1 là gì, phát hiện và sửa ra sao?

**Redis**
8. Cache-aside hoạt động thế nào? Khi ghi thì xóa hay cập nhật cache?
9. Cache stampede là gì?
10. Redis sập thì hệ thống của em ra sao?

**Kafka**
11. Vì sao Kafka chỉ đảm bảo thứ tự trong partition?
12. At-least-once nghĩa là gì với code consumer của em?
13. Outbox pattern giải quyết vấn đề gì?
14. Khi nào em **không** dùng Kafka?

**Chung**
15. REST vs gRPC vs message queue — chọn theo tiêu chí nào?
16. Idempotency là gì? Cho 3 ví dụ trong project của em.

---

## 12. Tài liệu

Đọc theo thứ tự, và chỉ khi mục tương ứng tới lượt.

**Docker**
1. [Docker — Get started](https://docs.docker.com/get-started/)
2. [Dockerfile best practices](https://docs.docker.com/build/building/best-practices/)
3. [Compose file reference](https://docs.docker.com/reference/compose-file/)
4. [The Twelve-Factor App](https://12factor.net/) — vì sao cấu hình nằm ở biến môi trường

**PostgreSQL**
5. [Use The Index, Luke](https://use-the-index-luke.com/) — index giải thích cho developer
6. [PostgreSQL docs — Transaction Isolation](https://www.postgresql.org/docs/current/transaction-iso.html)
7. [PostgreSQL docs — Using EXPLAIN](https://www.postgresql.org/docs/current/using-explain.html)

**Redis**
8. [Redis docs — Data types](https://redis.io/docs/latest/develop/data-types/)
9. [How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) — vì sao khóa Redis không đủ cho việc cần đúng tuyệt đối

**Kafka**
10. [Apache Kafka — Introduction](https://kafka.apache.org/intro) và [Quickstart](https://kafka.apache.org/quickstart)
11. [Transactional outbox pattern](https://microservices.io/patterns/data/transactional-outbox.html)
12. Sách *Kafka: The Definitive Guide* (bản 2) — chương 1–4 và chương về reliable delivery

**Go** — xem mục 13 của `go-for-spring-developers.md`

**Nền tảng**
13. Sách *Designing Data-Intensive Applications* (Martin Kleppmann) — chương 5, 7, 11 liên quan trực tiếp tới file này
14. [roadmap.sh/backend](https://roadmap.sh/backend) — để đối chiếu, không phải để làm theo hết

**Từ khóa khi bí:** `docker compose logs`, `docker exec -it`, `EXPLAIN ANALYZE`, `pg_stat_activity`, `FOR UPDATE SKIP LOCKED`, `redis-cli MONITOR`, `consumer lag`, `idempotent consumer`, `dead letter queue`.
