1. Blockchain là gì? (Page 1)
- Một **sổ kế toán phân tán** (distributed ledger): nhiều máy (node) cùng lưu một bản sao dữ liệu, không ai sở hữu riêng.
- Dữ liệu đóng thành **block**; mỗi block chứa hash của block trước → nối thành chuỗi, sửa dữ liệu cũ là vỡ cả chuỗi → **không thể giả mạo**.
- **Consensus** là cách các node đồng thuận block mới nào hợp lệ (Avalanche dùng giao thức Snowman/consensus family riêng — không cần hiểu sâu, chỉ cần biết kết quả: **giao dịch chốt final sau ~1 giây, không reorg**).
- **Finality** = thời điểm giao dịch chắc chắn không thể đảo ngược. Avalanche nổi tiếng finality nhanh (~1s trên C-Chain, <0,5s trên L1 riêng) — đây là lý do nhiều đề bài nhấn mạnh "refund 200 người tại chỗ được".
2. Bitcoin dùng cơ chế đồng thuận gì? (không có trong tài liệu)
- I don't know
3. Trong luồng x402 trên C-Chain, bước nào tốn gas và trả bằng token gì? (page 1 & 4)
- Page 4: client ký EIP-3009 off-chain, chưa tốn gas. Server/Facilitator mới gửi tx settle on-chain.
- Page 1: mọi transaction phải trả **gas fee** bằng token gas (AVAX trên C-Chain).
- Kết luận: bước settle do Server/Facilitator gửi mới tốn gas, trả bằng AVAX.

1. Every bold words, titles are bounding box, finish a box it add \n
2. It will combine 2 letters stood next to each other to one called ligature
3. Still can be guessed but with more number table, it will be dangerous

1. We will get infinite loop
2. No. By keeping page numbers exact, you will gain correct reference and simpler codebase but will have context break and useless overlap at border


1. Incompatible with semantic coordinates
2. Everthing including vector embeddings are invalid and need to have a full re-embedding and migration. Do not drop whole database but create new collection beside the product one


1. Every collection is unique so after 1 run its gonna overwrite the old collection and we will lose those
2. uuid 4 will generate point_id randomly and when we run twice, it will make the db 2*n. uuid5 will combine attributes to generate point_id and every time the script runs, it always be the same and overwrite the same collection
3. Idempotent

2. Because it will recognize differently which task is doing. Query also shorter than chunks

---

## Thí nghiệm retrieval (2026-11-26)

**Setup:** `BLOCKCHAIN-AVALANCHE.pdf` (9 trang) · `gemini-embedding-001` 3072 chiều, cosine · `gemini-3.5-flash-lite` · cùng prompt với `ask()` · 3 câu hỏi kiểm thử ở trên.
Đáp án chuẩn: Q1 → trang 1 · Q2 → không có trong tài liệu · Q3 → trang 4 (bước settle) **+ trang 1** (gas trả bằng AVAX), tức là câu cần ghép 2 trang.
Script: chạy riêng, gọi lại `read_pdf` / `chunk_page` / `embed_chunks` / `store_chunks`. Mỗi cấu hình chunk một collection riêng.

| Cấu hình | Chunks | Dài TB | Q1 top score | Q2 (ngoài TL) top score | Q3 top score | Q3 có lấy được p1c2 (AVAX)? | Q1 | Q2 | Q3 |
|---|---|---|---|---|---|---|---|---|---|
| 800/150, k=3 (gốc) | 24 | 665 | 0.721 (p1) | 0.656 | 0.768 (p4) | ❌ | ✅ | ✅ không biết | 🟡 đúng bước, không biết token |
| 800/150, **k=8** | 24 | 665 | 0.721 (p1) | 0.656 | 0.768 (p4) | ✅ hạng 5 (0.701) | ✅ | ✅ | ✅ **đủ cả 2 ý** |
| 400/80, k=3 | 45 | 366 | 0.745 (p1) | 0.668 | 0.753 (p4) | ❌ | ✅ | ✅ | ❌ "không biết" cả câu |
| 800/0, k=3 | 22 | 623 | 0.721 (p1) | 0.656 | 0.751 (p4) | ❌ | ✅ | ✅ | 🟡 đúng bước, không biết token |

### Kết luận (mỗi thí nghiệm 1 dòng)

1. **k=3 vs k=8:** k=3 đủ cho câu 1 trang, nhưng **hụt câu cần ghép 2 trang** — chunk AVAX ở hạng 5. k=8 trả lời đủ Q3 mà Q2 vẫn "không biết" (không bị nhiễu làm bịa). Đổi lại context dài gấp ~2.7 lần (tốn token, chậm hơn).
2. **Chunk nhỏ (400) vs lớn (800):** chunk nhỏ cho score Q1 cao hơn (khớp chính xác hơn) nhưng **tệ nhất ở Q3**: cả 3 suất k=3 bị chiếm bởi 3 chunk liền nhau của trang 4 (trùng ý). Chunk nhỏ phải đi cùng k lớn hơn. Số chunk gần gấp đôi = gấp đôi số lần embed.
3. **Có vs không overlap:** trên 3 câu này không thấy khác biệt về đúng/sai. Overlap 150 chỉ thêm 2 chunk (+9% embed). Bộ câu hỏi quá nhỏ để thấy lợi ích ở câu bị cắt giữa chunk → giữ 150, chưa đủ dữ liệu để bỏ.
4. **Ngưỡng score "không liên quan":** câu ngoài tài liệu có top score **0.656–0.668**, câu trong tài liệu **0.721–0.768**. Khoảng cách chỉ ~0.05, và các chunk "đuôi" của câu đúng (0.65–0.66) **bằng điểm** câu ngoài tài liệu. Ngưỡng tạm **~0.69 cho top-1**, chỉ dùng để chặn sớm; vẫn để LLM quyết "không biết". 3 câu là quá ít để tin ngưỡng này — phải đo lại trên tài liệu thật ở S5.

### Quan sát phụ (mang sang S4/S5)

- Gemini embedding nén score vào dải hẹp (0.61–0.77 cho mọi kết quả) → **không** so score tuyệt đối giữa các model/tài liệu khác nhau.
- Khi trả lời "Tôi không biết", model **vẫn trích trang** (`Tôi không biết [Trang 1, 3, 4, 5, 8, 9]`). Ở S5: nếu câu trả lời là "không biết" thì không gửi event `sources`, hoặc sửa prompt.
- Mỗi cấu hình chỉ chạy 1 lần; LLM không tất định nên cùng context có thể ra câu trả lời khác → đánh giá nghiêm túc phải chạy nhiều lần hoặc cố định `temperature`. Phần retrieval (pages, score) thì tất định.
- Chunk dài TB 665 < 800 vì cắt ở khoảng trắng và ở cuối trang (D13).

### Đề xuất cấu hình cho S4
`chunk_size=800`, `overlap=150`, **k=6** (chưa đo k=6 — nằm giữa 3 và 8, đủ lấy chunk hạng 5), ngưỡng top-1 ~0.69 làm config, không hard-code.


---

## Contract decisions (2026-11-27)

> D15 and D16 go together: Python returns only a count **because** Java keeps no copy of the chunks.

### D15 · What Python returns to Java after ingest — chose A: `chunkCount` only
- **Why:** after ingest, Java needs to know whether Python ingested it successfully or not, how many chunks, and if it failed, what the reason is. That is everything `UPDATE document SET status, chunk_count, error_message` needs. Java already knows `documentId` (it sent it), and page numbers belong to chunks, not to the document. A small contract also means Python can change how it chunks without any Java change.
- **Alternatives:** (B) return metadata for every chunk (index, page, vectorId, tokenCount) so Java can store it.
- **Tradeoff:** Java cannot answer chunk-level questions with SQL ("which chunks are on page 5?", "how many tokens did this document use?"). To inspect chunks I have to look in Qdrant (dashboard or Python API).
- **Revisit when:** a Java feature has to read individual chunks — e.g. a UI that lists chunks per page, or token/cost reporting done in SQL.
- **Error contract:**

  | Python returns | Meaning | Java does |
  |---|---|---|
  | `200 {documentId, chunkCount}` | done | `READY` + `chunk_count` |
  | `422 {detail}` | file unreadable (broken/encrypted PDF, no text) | `ERROR` + message, **no retry** — the file will not fix itself |
  | `5xx` / timeout / connection refused | Python down, Gemini error, rate limit | **retry** with backoff (safe because ingest is idempotent, D14), then `ERROR` |

### D16 · Table `document_chunk` — chose A: drop it, keep only `document.chunk_count`
- **Why:** one source of truth (P2). Chunk text and page numbers already live in the Qdrant payload, and they can be rebuilt from the original file (D04). Nothing in S3–S5 reads this table: citations come back from the Python search itself, deleting vectors uses a `document_id` filter, and the count is in `chunk_count`. Keeping a copy means every ingest writes to 2 stores with no shared transaction — re-ingesting 24 → 45 chunks could leave Postgres with 24 rows and Qdrant with 45 points, and nothing repairs that.
- **Alternatives:** (B) keep the table as is — SQL queries on chunks, `ON DELETE CASCADE`; (C) slim table with only `vector_id` + `page_number`.
- **Tradeoff:** no SQL over chunks; extra work in S3-1: migration `V2__drop_document_chunk.sql` (never edit V1, D05), delete `DocumentChunk` and the `chunks` field in `Document`. Note: `ON DELETE CASCADE` was never a real benefit — it only cleans Postgres, not the vectors in Qdrant.
- **Revisit when:** Java needs to query chunks itself — hybrid search with Postgres full-text, chunk-level analytics, or a chunk browser UI. Then switch to B **and** D15-B together.

### D17 · How Java hands the file to Python — chose B: send the bytes (multipart)
- **Why:** Python needs the *content* of the file, not its location. A path on Java's disk only works if Python sees the same disk; bytes work wherever Python runs. Python stays stateless — no shared volume in docker compose. With the 20MB upload limit, copying the file is cheap (well under a second locally, while embedding takes seconds to minutes).
- **Alternatives:** (A) shared volume + Java sends a path/key — no copy, but both services must share a disk, and a path coming from a request is a path-traversal risk (`../../etc/passwd`) unless strictly checked; (C) object storage (MinIO/S3) + presigned URL — the production answer, both sides stateless, works for any file size.
- **Tradeoff:** up to 20MB copied over HTTP on every ingest **and every retry**; Java must stream the file from disk (`FileSystemResource`), not load a `byte[]`, or N parallel ingests cost N × 20MB of heap; the read timeout must cover upload + processing.
- **Revisit when:** files grow to hundreds of MB/GB, or ≥ 2 Java instances / cloud deploy (local disk stops being shared anyway, D20) → C. Planned as an optional S7-B item: add `S3FileStorage` behind the existing `FileStorage` interface.
