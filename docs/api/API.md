# Smart Doc Assistant — REST API

> Source of truth: the controllers in `backend-api`. Interactive docs (springdoc): `http://localhost:8080/swagger-ui.html`.
> Last verified against code: 2026-11-23 (branch `feature/rag-spike`).

- **Base URL:** `http://localhost:8080/api/v1`
- **Format:** JSON (`application/json`). All timestamps are `LocalDateTime` (ISO-8601, no timezone, e.g. `2026-11-20T09:15:30.123456`).
- **Auth:** none yet (planned: Spring Security + JWT, plan v5 S7-C).
- **IDs:** UUID v4 strings.

## Implemented endpoints

| Method | Path | Success | Purpose |
|---|---|---|---|
| GET | `/documents` | `200` | Paged list, filter by `status` / `docType` |
| GET | `/documents/{id}` | `200` | Document detail |
| DELETE | `/documents/{id}` | `204` | Delete a document |

---

### GET `/documents`

List documents, newest first by default.

**Query parameters** (all optional)

| Name | Type | Default | Notes |
|---|---|---|---|
| `status` | enum `DocumentStatus` | — | `UPLOADING`, `PROCESSING`, `READY`, `ERROR`. Omitted = no filter |
| `docType` | enum `DocumentType` | — | `PDF`, `TXT`, `NOTE`, `URL`. Omitted = no filter |
| `page` | int | `0` | Zero-based |
| `size` | int | `20` | Spring default; no max cap yet |
| `sort` | `property,(asc\|desc)` | `createdAt,desc` | Repeatable. Property must be a field of the `Document` entity |

Filters combine with AND.

**Request**

```bash
curl 'http://localhost:8080/api/v1/documents?docType=PDF&status=READY&page=0&size=10'
```

**Response `200 OK`** — a serialized Spring `Page<DocumentSummary>`:

```json
{
  "content": [
    {
      "id": "3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90",
      "title": "Báo cáo tài chính Q3",
      "fileName": "financial_report_q3.pdf",
      "docType": "PDF",
      "fileSize": 1048576,
      "status": "READY",
      "chunkCount": 12,
      "createdAt": "2026-11-20T09:15:30.123456",
      "updatedAt": "2026-11-20T09:16:02.654321"
    }
  ],
  "pageable": { "pageNumber": 0, "pageSize": 10, "...": "..." },
  "totalElements": 1,
  "totalPages": 1,
  "size": 10,
  "number": 0,
  "numberOfElements": 1,
  "first": true,
  "last": true,
  "empty": false
}
```

Clients should rely only on `content`, `totalElements`, `totalPages`, `number`, `size`. The remaining fields (`pageable`, `sort`, …) come from `PageImpl` serialization and will change when the endpoint moves to `PagedModel` (tracked tech debt).

**Errors**

| Status | When |
|---|---|
| `400` | `status` / `docType` is not a valid enum value, or `page` / `size` is not a number |

---

### GET `/documents/{id}`

**Path parameter:** `id` — UUID.

**Request**

```bash
curl http://localhost:8080/api/v1/documents/3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90
```

**Response `200 OK`** — `DocumentResponse`:

```json
{
  "id": "3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90",
  "title": "Báo cáo tài chính Q3",
  "fileName": "financial_report_q3.pdf",
  "docType": "PDF",
  "fileSize": 1048576,
  "status": "READY",
  "chunkCount": 12,
  "errorMessage": null,
  "createdAt": "2026-11-20T09:15:30.123456",
  "updatedAt": "2026-11-20T09:16:02.654321"
}
```

**Errors**

| Status | When |
|---|---|
| `400` | `id` is not a valid UUID |
| `404` | No document with that id |

---

### DELETE `/documents/{id}`

Deletes the document. Dependent rows (chunks, generated content, conversation links) are removed by the DB foreign keys' `ON DELETE CASCADE`.

**Request**

```bash
curl -X DELETE http://localhost:8080/api/v1/documents/3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90
```

**Response `204 No Content`** — empty body.

**Errors**

| Status | When |
|---|---|
| `400` | `id` is not a valid UUID |
| `404` | No document with that id |
| `409` | Document is in `PROCESSING` status (being ingested) — retry after it reaches `READY` or `ERROR` |

Deleting a document in `UPLOADING`, `READY` or `ERROR` status is allowed.

---

## Schemas

### DocumentSummary (list item)

| Field | Type | Notes |
|---|---|---|
| `id` | UUID | |
| `title` | string | |
| `fileName` | string | Original file name. Not a disk path |
| `docType` | `DocumentType` | `PDF`, `TXT`, `NOTE`, `URL` |
| `fileSize` | long | Bytes |
| `status` | `DocumentStatus` | See lifecycle below |
| `chunkCount` | int | Number of chunks indexed for RAG |
| `createdAt` | LocalDateTime | |
| `updatedAt` | LocalDateTime | |

### DocumentResponse (detail)

All fields of `DocumentSummary`, plus:

| Field | Type | Notes |
|---|---|---|
| `errorMessage` | string \| null | Set when `status = ERROR` |

The entity's `filePath`, `contentType` and `sourceUrl` are intentionally not exposed.

### DocumentStatus lifecycle

```
UPLOADING → PROCESSING → READY
                  └────→ ERROR
```

## Error format

Errors use RFC 9457 `application/problem+json` (Spring `ProblemDetail`):

```json
{
  "type": "about:blank",
  "title": "Resource Not Found",
  "status": 404,
  "detail": "Document not found with id: 3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90",
  "instance": "/api/v1/documents/3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90",
  "timestamp": "2026-11-23T10:00:00.123456Z"
}
```

| Status | `title` | Trigger |
|---|---|---|
| `400` | `Method Argument Type Mismatch` | Path/query value cannot be converted (bad UUID, bad enum, non-numeric page). `detail`: `Invalid value '<v>' for parameter '<name>'` |
| `404` | `Resource Not Found` | Document does not exist |
| `409` | `Resource Conflict` | Delete blocked while `PROCESSING` |

`timestamp` is a UTC `Instant` (ends in `Z`), unlike the `LocalDateTime` fields above.

## Known limitations

- `sort` is not validated. An unknown property is not handled by `GlobalExceptionHandler` and is likely to surface as a `500` rather than a `400` (not yet verified). `size` has no upper bound.
- Bean-validation errors (`MethodArgumentNotValidException`) have no handler yet; relevant once POST endpoints exist.
- No create/upload endpoint yet, so documents can only be created by inserting rows directly.

## Planned endpoints (not implemented)

From the use-case docs in `docs/features/`; paths and shapes may change.

| Method | Path | Use case |
|---|---|---|
| POST | `/documents` | UC-01/02 upload PDF / TXT |
| POST | `/documents/notes` | UC-04 add note |
| POST | `/documents/{id}/generate` | UC-11–14 summarize, quiz, cheat sheet, flashcards |
| GET | `/documents/{id}/contents` | Generated content for a document |
| POST | `/conversations` | UC-08 create conversation |
| GET | `/conversations` | UC-10 chat history |
| POST | `/conversations/{id}/messages` | UC-09 chat Q&A (streaming) |
