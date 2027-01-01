# Smart Doc Assistant

Kho tài liệu cá nhân có AI: upload PDF/TXT → hỏi đáp streaming kèm trích dẫn nguồn.

**Trạng thái (29/12/2026):** đang phát triển. Backend đã có xem danh sách, xem chi tiết và xóa document. Phần RAG đã thử nghiệm bằng script riêng. Upload, chat và giao diện web chưa có.

## Quick start (dev)

Cần có: JDK 25 trở lên và Docker Desktop đang chạy.

```bash
# 1. Hạ tầng: Postgres 18 + Qdrant
cd docker && docker compose up -d && cd ..

# 2. Cấu hình local (tùy chọn, giá trị mặc định đã dùng được)
cp backend-api/.env.example backend-api/.env

# 3. Chạy backend
cd backend-api && ./mvnw spring-boot:run
```

Swagger UI: http://localhost:8080/swagger-ui.html

Chạy test (Postgres phải đang chạy):

```bash
cd backend-api && ./mvnw clean test
```

## Cấu trúc

| Thư mục | Nội dung |
|---|---|
| `backend-api/` | Java 25, Spring Boot 4.1: REST API, PostgreSQL, Flyway |
| `ai-service/spike/` | Script Python thử nghiệm RAG (Gemini + Qdrant). Service FastAPI sẽ nằm ở `ai-service/` |
| `docker/` | Docker Compose cho môi trường dev |
| `docs/` | Yêu cầu sản phẩm, API, plan, ghi chú học |

## Tài liệu

- [REST API](docs/api/API.md)
- [Tổng quan sản phẩm](docs/overview.md)
- [Quyết định thiết kế và diagram](docs/plans/2026-11-26-implementation-plan-v6.md)
