# Document Management — Tasks

> **Cập nhật**: 2026-12-29. Bảng này nối từng use case với mã task trong plan.

| UC | Phần | Trạng thái | Task |
|---|---|---|---|
| UC-01, UC-02 | Upload multipart + validate (rỗng, 20MB, loại file, nội dung thật) | ⬜ | S3-2 |
| UC-01, UC-02 | Lưu file gốc trên disk, tên là UUID | ⬜ | S3-1 |
| UC-01, UC-02 | Ingest nền, chuyển `PROCESSING` → `READY` / `ERROR` | ⬜ | S3-3, S4-1, S4-2 |
| UC-03 | Thêm URL | ⬜ sau `v1.0.0` | Stretch B |
| UC-04 | Thêm note | ⬜ tùy chọn | S3-4 |
| UC-05 | `GET /documents`: phân trang, lọc theo loại và status | ✅ | S1-2 |
| UC-05 | Giới hạn các cột được sắp xếp (`createdAt`, `title`) | ⬜ | S3-2 |
| UC-05 | Giao diện tự cập nhật status | ⬜ | S6-1 |
| UC-06 | `GET /documents/{id}` | ✅ | S1-1 |
| UC-06 | Nút "Thử lại" cho document `ERROR` | ❓ chờ chốt | S4-4 |
| UC-06 | Preview 300–500 ký tự | ⬜ backlog | — |
| UC-07 | `DELETE /documents/{id}`: xóa record, 409 khi `PROCESSING` | ✅ | S1-3 |
| UC-07 | Xóa nguyên tử, chống race với job nền | ⬜ | S3-3 |
| UC-07 | Xóa file gốc và vectors trong Qdrant | ⬜ | S4-3 |
