# Smart Doc Assistant

Kho tài liệu cá nhân có AI: upload PDF/TXT → hỏi đáp streaming kèm trích dẫn nguồn.

**Trạng thái (01/01/2027):** đang phát triển. Đã có upload, xử lý tài liệu vào Qdrant, xem danh sách, xem chi tiết và xóa document. Chat và giao diện web chưa có.

## Quick start (dev)

Cần có: JDK 25 trở lên, Python 3.14, Docker Desktop đang chạy và một Gemini API key.

```bash
# 1. Hạ tầng: Postgres 18 + Qdrant
cd docker && docker compose up -d && cd ..

# 2. Cấu hình local (tùy chọn, giá trị mặc định đã dùng được)
cp backend-api/.env.example backend-api/.env

# 3. Chạy ai-service
cd ai-service
python3.14 -m venv .venv && .venv/bin/pip install -r requirements.txt
cp .env.example .env    # rồi điền GEMINI_API_KEY
.venv/bin/uvicorn app.main:app --port 8000

# 4. Chạy backend (ở terminal khác, từ thư mục gốc)
cd backend-api && ./mvnw spring-boot:run
```

Không có Python hoặc API key thì bỏ qua bước 3 và chạy backend với `-Dspring-boot.run.profiles=stub`: mọi document sẽ thành `READY` với 3 chunk giả.

Swagger UI: http://localhost:8080/swagger-ui.html

Chạy test (Docker phải đang chạy, vì test tự tạo Postgres riêng):

```bash
cd backend-api && ./mvnw clean test
```

## Cấu trúc

| Thư mục | Nội dung |
|---|---|
| `backend-api/` | Java 25, Spring Boot 4.1: REST API, PostgreSQL, Flyway |
| `ai-service/` | Python 3.14, FastAPI: đọc, cắt và embed tài liệu vào Qdrant. `NOTES.md` ghi số liệu thử nghiệm RAG và contract với backend |
| `docker/` | Docker Compose cho môi trường dev |
| `docs/` | Yêu cầu sản phẩm, API, plan, ghi chú học |

## Tài liệu

- [REST API](docs/api/API.md)
- [Tổng quan sản phẩm](docs/overview.md)
- [Quyết định thiết kế và diagram](docs/plans/2026-11-26-implementation-plan-v6.md)
