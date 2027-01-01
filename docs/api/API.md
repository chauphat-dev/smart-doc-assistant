# Smart Doc Assistant — REST API

> Source of truth: the controllers in `backend-api`. Interactive docs (springdoc): `http://localhost:8080/swagger-ui.html`.
> Last verified: 2026-12-30, by calling the running app (`GET`, `POST` upload, error cases). `DELETE` was checked against code and tests.

- **Base URL:** `http://localhost:8080/api/v1`
- **Format:** JSON (`application/json`). All timestamps are `LocalDateTime` (ISO-8601, no timezone, e.g. `2026-11-20T09:15:30.123456`).
- **Auth:** none yet (planned: Spring Security + JWT, after `v0.1.0`).
- **IDs:** UUID v4 strings.

## Implemented endpoints

| Method | Path | Success | Purpose |
|---|---|---|---|
| GET | `/documents` | `200` | Paged list, filter by `status` / `docType` |
| GET | `/documents/{id}` | `200` | Document detail |
| POST | `/documents` | `202` | Upload a PDF / TXT file |
| POST | `/documents/{id}/retry` | `202` | Ingest a document in `ERROR` again |
| DELETE | `/documents/{id}` | `204` | Delete a document |

---

### GET `/documents`

List documents, newest first by default.

**Query parameters** (all optional)

| Name | Type | Default | Notes |
|---|---|---|---|
| `status` | enum `DocumentStatus` | — | `PROCESSING`, `READY`, `ERROR`. Omitted = no filter |
| `docType` | enum `DocumentType` | — | `PDF`, `TXT`, `NOTE`, `URL`. Omitted = no filter |
| `page` | int | `0` | Zero-based. A non-numeric value is ignored and the default is used |
| `size` | int | `10` | Capped at 2000 (Spring Data default). A non-numeric value is ignored and the default is used |
| `sort` | `property,(asc\|desc)` | `createdAt,desc` | Repeatable. Property must be `createdAt` or `title`; anything else returns `400` |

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
| `400` | `status` / `docType` is not a valid enum value |
| `400` | `sort` uses a property other than `createdAt` or `title` |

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

### POST `/documents`

Uploads a file. The response comes back before the file is ingested, so the status is `PROCESSING`; poll `GET /documents/{id}` until it is `READY` or `ERROR`. If the ingest queue is full, the upload still returns `202`, but the document is already `ERROR` when you poll it.

**Form fields** (`multipart/form-data`)

| Name | Required | Notes |
|---|---|---|
| `file` | yes | `.pdf` or `.txt`, not empty, at most 20MB. File name at most 255 characters |
| `title` | no | At most 255 characters. Missing or blank = the file name is used |

The type is decided by the extension and the content (a PDF must start with `%PDF-`, a TXT must be UTF-8 without NUL characters). The part's `Content-Type` is ignored.

**Request**

```bash
curl -i -F file=@report.pdf -F 'title=Báo cáo tài chính Q3' http://localhost:8080/api/v1/documents
```

**Response `202 Accepted`** — `DocumentResponse`, with a `Location` header pointing to the new document:

```
Location: http://localhost:8080/api/v1/documents/3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90
```

```json
{
  "id": "3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90",
  "title": "Báo cáo tài chính Q3",
  "fileName": "report.pdf",
  "docType": "PDF",
  "fileSize": 1048576,
  "status": "PROCESSING",
  "chunkCount": 0,
  "errorMessage": null,
  "createdAt": "2026-12-30T09:15:30.123456",
  "updatedAt": "2026-12-30T09:15:30.123456"
}
```

**Errors**

| Status | When |
|---|---|
| `400` | `file` is missing or empty, its type is not supported, its content does not match its type, or a name is too long |
| `413` | The file is larger than 20MB |
| `415` | The request is not `multipart/form-data` |

---

### POST `/documents/{id}/retry`

Ingests a document in `ERROR` again, from the file that is already stored. No body. As with an upload, poll `GET /documents/{id}` for the result.

**Request**

```bash
curl -i -X POST http://localhost:8080/api/v1/documents/3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90/retry
```

**Response `202 Accepted`** — `DocumentResponse` with `status` = `PROCESSING` and `errorMessage` = `null`, and a `Location` header pointing to the document.

**Errors**

| Status | When |
|---|---|
| `400` | `id` is not a valid UUID |
| `404` | No document with that id |
| `409` | Document is in `PROCESSING` or `READY` status. Of two retries at the same time, one gets `202` and the other `409` |

A file that cannot be read (e.g. a password-protected PDF) can be retried too, but it ends in the same `ERROR`.

---

### DELETE `/documents/{id}`

Deletes the document. Dependent rows (generated content, conversation links) are removed by the DB foreign keys' `ON DELETE CASCADE`.

**Request**

```bash
curl -X DELETE http://localhost:8080/api/v1/documents/3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90
```

**Response `204 No Content`** — empty body. The document is gone from the API at this point. Its vectors and its stored file are removed right after, in the background; the client does not have to wait or call anything else.

**Errors**

| Status | When |
|---|---|
| `400` | `id` is not a valid UUID |
| `404` | No document with that id |
| `409` | Document is in `PROCESSING` status (being ingested) — retry after it reaches `READY` or `ERROR` |

Deleting a document in `READY` or `ERROR` status is allowed.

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
| `errorMessage` | string \| null | Set when `status = ERROR`. Either the reason the file cannot be processed, or one of: `AI service is temporarily unavailable`, `Server is busy, please try again later`, `Unexpected error while processing the document` |

The entity's `storageKey`, `contentType` and `sourceUrl` are intentionally not exposed.

### DocumentStatus lifecycle

```
PROCESSING → READY
    └──────→ ERROR
ERROR → PROCESSING   (retry)
```

There is no "uploading" status: the file is stored before the row is inserted as `PROCESSING`.

## Error format

Errors use RFC 9457 `application/problem+json` (Spring `ProblemDetail`):

```json
{
  "title": "Resource Not Found",
  "status": 404,
  "detail": "Document not found with id: 3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90",
  "instance": "/api/v1/documents/3f2b8c1e-5a7d-4e0b-9c43-1d2e6f7a8b90",
  "timestamp": "2026-11-23T10:00:00.123456Z"
}
```

| Status | `title` | Trigger |
|---|---|---|
| `400` | `Method Argument Type Mismatch` | Path/query value cannot be converted (bad UUID, bad enum). `detail`: `Invalid value '<v>' for parameter '<name>'` |
| `400` | `Bad Request` | The request breaks an API rule, e.g. an invalid upload or sorting by a field that is not allowed. `detail` says which |
| `404` | `Resource Not Found` | Document does not exist |
| `409` | `Resource Conflict` | Delete blocked while `PROCESSING`, or retry of a document that is not in `ERROR` |
| other `4xx` | HTTP reason phrase, e.g. `Method Not Allowed` | Raised by Spring itself (missing form part, unsupported method, file too large, unsupported media type, unknown path) |

`type` is left out of the body because it is always `about:blank`. `timestamp` is a UTC `Instant` (ends in `Z`), unlike the `LocalDateTime` fields above.

## Known limitations

- Bean-validation errors (`MethodArgumentNotValidException`) return a generic `ProblemDetail` that does not list the invalid fields; relevant once endpoints with a JSON body exist.
- With the `stub` profile, no AI service is called: every document becomes `READY` with `chunkCount` 3, whatever it contains.
- Queued ingests are kept in memory. If the app stops, unfinished documents stay in `PROCESSING`, and so cannot be deleted, until a watchdog exists (S7-B).
- Cleanup after a delete is tried once. If the AI service is down or the app stops at that moment, the vectors or the file stay behind. No endpoint exposes them, and a failed attempt is logged.

## Planned endpoints (not implemented)

From the use-case docs in `docs/features/`; paths and shapes may change.

| Method | Path | Use case |
|---|---|---|
| POST | `/documents/notes` | UC-04 add note |
| POST | `/documents/{id}/generate` | UC-11–14 summarize, quiz, cheat sheet, flashcards |
| GET | `/documents/{id}/contents` | Generated content for a document |
| POST | `/conversations` | UC-08 create conversation |
| GET | `/conversations` | UC-10 list conversations |
| GET | `/conversations/{id}/messages` | UC-10 message history |
| DELETE | `/conversations/{id}` | UC-10 delete a conversation, documents stay |
| POST | `/conversations/{id}/messages` | UC-09 chat Q&A (streaming) |
