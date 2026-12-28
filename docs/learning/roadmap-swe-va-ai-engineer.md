# Roadmap: Backend SWE trước, và đường sang AI / ML Engineer

> **Viết cho:** em — sinh viên năm 2, mục tiêu intern Backend SWE (Axon, MoMo, Big Tech), muốn là "SWE + AI" và muốn biết đường đi nếu sau này chuyển hẳn sang AI/ML Engineer
> **Ngày viết:** 2026-11-16 · **Giả định:** ~15 giờ/tuần cho project. Lịch của em khác thì dịch cả bảng, giữ nguyên thứ tự
> **Cập nhật 2026-12-29:** ngày của project 1 (GĐ0) bên dưới đã cũ, lịch mới nằm trong plan đang dùng. Các giai đoạn sau chưa tính lại.
>
> **Liên quan:** `docs/plans/2026-11-26-implementation-plan-v6.md` · `backend-techstack.md` · `go-for-spring-developers.md`

File này trả lời 4 câu: **các vai trò khác nhau thế nào · vì sao đi SWE trước · mỗi giai đoạn học gì và dừng ở đâu · muốn rẽ sang AI/ML thì còn thiếu gì**.

---

## 1. Bức tranh: 5 vai trò hay bị gọi lẫn

| Vai trò | Việc hằng ngày | Kỹ năng lõi | Toán cần | Đường vào thường gặp |
|---|---|---|---|---|
| **Backend SWE** | API, database, hệ thống nhiều service, độ tin cậy | Ngôn ngữ + DB + concurrency + test + system design | DSA, toán rời rạc | Intern / fresher — nhiều vị trí nhất |
| **AI Engineer** (applied / LLM) | Ghép model **có sẵn** vào sản phẩm: RAG, agent, đánh giá chất lượng, tối ưu chi phí và độ trễ | Kỹ năng SWE + retrieval + prompt + **evals** | Thấp – vừa | Từ SWE chuyển sang là gần nhất |
| **ML Engineer** | **Huấn luyện** và vận hành model: pipeline dữ liệu, training, serving, giám sát | Kỹ năng SWE + ML + MLOps | Vừa – cao (đại số tuyến tính, xác suất, tối ưu) | Thường cần nền ML vững hoặc kinh nghiệm SWE trước |
| **Data Scientist** | Phân tích, thí nghiệm, mô hình thống kê, trả lời câu hỏi kinh doanh | Thống kê, SQL, Python | Cao | Ngành toán / thống kê / dữ liệu |
| **Research Scientist** | Tạo ra phương pháp và model mới, viết paper | Toán, đọc và viết paper | Rất cao | Thường cần thạc sĩ / tiến sĩ |

Tên gọi ở mỗi công ty một khác — **đọc phần mô tả công việc**, đừng tin chức danh.

Điểm cần thấy trong bảng: **AI Engineer và ML Engineer đều có "kỹ năng SWE" ở cột lõi.** Model chỉ là một hộp trong sơ đồ; phần còn lại là dữ liệu chảy vào, API phục vụ ra, xử lý lỗi, giám sát — đúng những thứ em đang học.

```mermaid
flowchart LR
    SWE["Backend SWE<br/>(thân cây)"] --> AIE["AI Engineer<br/>+ retrieval, evals, agent"]
    SWE --> MLE["ML Engineer<br/>+ ML, deep learning, MLOps"]
    AIE -.->|"+ nền ML"| MLE
    MLE -.->|"+ toán, paper"| RS["Research"]
```

---

## 2. Chiến lược: SWE là thân cây, AI là cành

**Lựa chọn:** dồn phần lớn thời gian vào backend cho tới khi có kỳ intern đầu tiên; AI học theo kiểu "làm được và giải thích được" qua chính các project. Sau kỳ intern mới quyết định có rẽ hẳn hay không.

| | |
|---|---|
| **Vì sao** | (1) Kỹ năng backend dùng được cho cả 3 vai trò đầu bảng — học nó không bao giờ phí. (2) Vị trí intern backend nhiều hơn hẳn vị trí intern ML. (3) Biết lý thuyết ML mà không đưa được vào hệ thống chạy thật thì khó tạo ra giá trị; ngược lại thì vẫn làm việc được. (4) Chính em đã nói mục tiêu là "SWE + AI". |
| **Phương án khác** | (a) Dồn toàn lực vào ML ngay từ bây giờ (toán, deep learning, Kaggle). (b) Chia đôi 50/50. |
| **Đánh đổi** | Em sẽ vào sâu ML **chậm hơn** bạn bè đi thẳng hướng ML khoảng 1 năm. Nếu đích cuối là research thì đây là con đường vòng. Rủi ro của (b): "biết mỗi thứ một ít", không đủ sâu để qua vòng phỏng vấn nào. |
| **Đổi ý khi** | Em nhận ra mình thích phần thí nghiệm–đo đạc (như S2) hơn hẳn phần hệ thống (như S3) → chuyển tỉ lệ sớm hơn, xem mục 6. Hoặc em muốn làm research → cần lộ trình nặng toán, khác file này. |

---

## 3. Lộ trình theo giai đoạn

```mermaid
gantt
    dateFormat YYYY-MM-DD
    axisFormat %m/%Y
    section Backend (thân)
    GĐ0 Project 1 — Spring + RAG        :g0, 2026-11-16, 2027-02-19
    GĐ1 Project 2 — Go + Redis + Kafka  :g1, 2027-02-22, 2027-05-31
    GĐ2 Project 3 + chuẩn bị ứng tuyển  :g2, 2027-06-01, 2027-08-31
    GĐ3 Phỏng vấn + intern              :g3, 2027-09-01, 2028-06-30
    section AI (cành)
    L1 RAG qua project 1                :a1, 2026-11-16, 2027-01-03
    L1.5 Evals + tool calling           :a15, 2027-02-22, 2027-04-15
    L2 ML nền tảng                      :a2, 2027-06-01, 2027-08-31
    L3 Deep learning (nhẹ)              :a3, 2027-09-01, 2028-03-31
    section Luôn chạy
    DSA 2–3 giờ mỗi tuần                :d, 2026-11-16, 2028-06-30
```

### GĐ0 — Bây giờ → 19/02/2027: Project 1 tới `v1.0.0`

- **Làm:** theo plan. Docker (S6), PostgreSQL sâu (S3, S7), test + CI (S7-A), auth (S7-C).
- **AI trong giai đoạn này:** L1 — chính là S2, S4, S5. Không học thêm gì ngoài project.
- **Bằng chứng khi xong:** repo chạy bằng 1 lệnh, 5 ADR, số liệu p95, trả lời được 10 câu ở mục 8 của plan.

### GĐ1 — 22/02 → 05/2027: Project 2 (Go + Redis + Kafka)

- **Làm:** `backend-techstack.md` mục 9 (ví mini, hoặc phương án em chọn). Go → Postgres bằng SQL tay → Redis → Kafka, mỗi lúc 1 thứ mới.
- **AI trong giai đoạn này:** L1.5, khoảng 1–2 giờ/tuần, làm trên chính project 1 (xem mục 5).
- **Bằng chứng khi xong:** bài test tải chứng minh không mất và không trùng tiền; giải thích được outbox và consumer idempotent.

### GĐ2 — Hè 2027: Project 3 + chuẩn bị ứng tuyển

- **Project 3 — chọn theo hướng em nghiêng về:**

  | Hướng | Project | Chứng minh |
  |---|---|---|
  | Thuần SWE | Tự viết 1 thành phần hạ tầng nhỏ: rate limiter phân tán, job queue, hoặc key-value store có replication | Hiểu sâu hệ thống phân tán |
  | **SWE + AI** | **Một hệ thống ML nhỏ trọn vòng đời:** dữ liệu → train 1 model đơn giản → đóng gói → API phục vụ → giám sát → train lại | Em làm được đúng việc của ML Engineer, ở quy mô nhỏ |

  Hướng thứ 2 là cây cầu rẻ nhất sang ML Engineer: model có thể rất đơn giản (phân loại văn bản bằng scikit-learn), còn giá trị nằm ở **đường ống xung quanh nó** — phần em đã giỏi sẵn.
- **AI trong giai đoạn này:** L2 — hè là lúc duy nhất có khoảng thời gian liền để học toán và ML nền.
- **Ứng tuyển:** mỗi công ty mở đơn theo lịch riêng, nhiều nơi mở trước kỳ thực tập vài tháng. **Tự tra lịch của từng công ty em nhắm tới và ghi vào đây** — anh không có thông tin chính xác về lịch tuyển của họ.

### GĐ3 — Năm 3: phỏng vấn và intern

- **Làm:** tăng DSA lên 6–8 giờ/tuần trong 2–3 tháng trước mùa phỏng vấn; mock interview (kể project + system design); ôn môn nền ở trường (hệ điều hành, mạng, cơ sở dữ liệu) — đây là nội dung phỏng vấn thật.
- **AI trong giai đoạn này:** L3 ở nhịp chậm, chỉ khi không ảnh hưởng phỏng vấn.
- **Sau kỳ intern đầu:** điểm quyết định — mục 6.

### Chia giờ mỗi tuần

| Giai đoạn | Project | Đọc / lab tech stack | AI | DSA |
|---|---|---|---|---|
| GĐ0 | 13 giờ | 2 giờ | 0 (nằm trong project) | +2–3 giờ |
| GĐ1 | 11 giờ | 2 giờ | 2 giờ | +2–3 giờ |
| GĐ2 (hè, nhiều giờ hơn) | 12 giờ | 2 giờ | 8–10 giờ | +4 giờ |
| GĐ3 | 6 giờ | 1 giờ | 2 giờ | 6–8 giờ |

**Về DSA:** giờ DSA ghi dấu `+` vì nó **nằm ngoài** quỹ 15 giờ mà plan v5 dùng để tính ngày. Nếu em lấy 3 giờ DSA từ trong quỹ đó, mọi mốc của plan v5 sẽ trễ khoảng 20% — chấp nhận được, nhưng phải biết trước. Bỏ hẳn DSA thì không được: vòng đầu của hầu hết công ty lớn là bài thuật toán, và không project nào thay thế được nó.

---

## 4. Nhánh backend — checklist kỹ năng

Mức: ⬜ chưa · 🔶 đang học · ✅ làm được và giải thích được.

| Nhóm | Kỹ năng | Học ở đâu | Hiện tại |
|---|---|---|---|
| Ngôn ngữ | Java + Spring Boot | Project 1 | 🔶 |
| | Go | Project 2 | ⬜ |
| | Python đủ dùng (FastAPI) | Project 1 — S4 | 🔶 |
| API | REST semantics, status code, ProblemDetail, pagination | S1 | ✅ |
| | Upload, streaming (SSE), auth (JWT) | S3, S5, S7-C | ⬜ |
| Database | JPA, transaction, migration | S0–S1 | 🔶 |
| | Index, `EXPLAIN`, isolation, locking | `backend-techstack.md` mục 3 | ⬜ |
| Concurrency | Async, race condition, idempotency | S3-3 | ⬜ |
| Test | Unit, web slice | S1-3 | 🔶 |
| | Integration với DB thật, CI | S7-A | ⬜ |
| Hệ thống | Giao tiếp giữa service, timeout, retry, circuit breaker | S4, S7-B | ⬜ |
| | Cache, message queue, outbox | Project 2 | ⬜ |
| Vận hành | Docker, Compose | S6 | 🔶 |
| | Log, metric, correlation ID | S7-B | ⬜ |
| Nền tảng | DSA | Hằng tuần | ? — em tự điền |
| | Hệ điều hành, mạng, CSDL | Môn ở trường | ? — em tự điền |
| Mềm | Viết ADR, kể chuyện về đánh đổi | Plan v5 | 🔶 |
| | Giải thích kỹ thuật bằng tiếng Anh | Learning log (em đang viết bằng tiếng Anh — giữ thói quen này) | 🔶 |

Cập nhật bảng này sau mỗi Ownership Gate.

---

## 5. Nhánh AI — 5 bậc, và vạch dừng

Mỗi bậc có **vạch dừng**: tới đó là đủ cho mục tiêu tương ứng, không cần leo tiếp.

| Bậc | Nội dung | Thời lượng | Sản phẩm chứng minh | Đủ cho |
|---|---|---|---|---|
| **L0** | Gọi API model: sinh văn bản, embedding | ✅ đã xong | `spike_rag.py` | — |
| **L1** | **RAG trọn vẹn:** chunking, vector search, prompt bám tài liệu, trích dẫn, streaming, đầu ra có cấu trúc | Nằm trong project 1 | `smart-doc-assistant` v0.1 | 🛑 **SWE có dùng AI** — đủ cho intern backend |
| **L1.5** | **Evals + tool calling:** đo chất lượng bằng con số; cho model gọi hàm; agent đơn giản; chi phí, độ trễ, prompt injection | 15–25 giờ | Bộ đánh giá cho project 1 | 🛑 **AI Engineer mức khởi đầu** |
| **L2** | **ML nền tảng:** toán tối thiểu, hồi quy, cây quyết định, overfitting, train/validation/test, các chỉ số đánh giá | 60–80 giờ | 1 model trên dữ liệu bảng + project 3 hướng AI | Nói chuyện được với ML Engineer; đọc hiểu được 1 pipeline training |
| **L3** | **Deep learning:** PyTorch, backprop, transformer, attention, tokenizer, vì sao embedding hoạt động, fine-tuning ở mức khái niệm | 80–120 giờ | Tự viết 1 GPT tí hon theo hướng dẫn | Nền để ứng tuyển ML Engineer mức đầu |
| **L4** | **ML systems / MLOps:** pipeline dữ liệu, theo dõi thí nghiệm, model registry, serving (batch vs online), giám sát drift, A/B test | Học qua việc làm thật | Hệ thống ML chạy production | 🛑 **ML Engineer** |

### L1.5 chi tiết — bậc đáng tiền nhất với em

Đây là chỗ một SWE khác biệt với người "chỉ biết gọi API": **chứng minh bằng số rằng thay đổi của mình làm hệ thống tốt lên**. Nó cũng chính là tư duy test em đang rèn, áp dụng cho AI.

Làm trên project 1, sau `v1.0.0`:

1. **Bộ câu hỏi vàng:** 20–30 câu hỏi trên 2–3 tài liệu thật, mỗi câu ghi sẵn trang chứa đáp án và ý chính của câu trả lời. (3 câu hỏi kiểm thử trong `NOTES.md` chính là hạt giống.)
2. **Đo retrieval:** với mỗi câu, top-k có chứa đúng trang không? → `recall@k`. Đây là con số khách quan, không cần model chấm.
3. **Đo câu trả lời:** đúng ý chưa, có bịa ngoài tài liệu không. Chấm tay 30 câu là làm được; dùng model khác chấm thì nhanh hơn nhưng phải kiểm tra lại vì nó cũng sai.
4. **Chạy lại khi đổi gì đó:** đổi chunk size / k / prompt → chạy cả bộ → so bảng số. Đây chính là regression test cho AI.
5. **Ghi chi phí và độ trễ** mỗi lần chạy.

Kết quả: một dòng CV kiểu *"xây bộ đánh giá 30 câu; đổi chunk 500 → 800 token làm recall@5 tăng từ X% lên Y%"*. Rất ít ứng viên intern có dòng này.

**Tool calling / agent:** cho model gọi hàm do em định nghĩa (tìm tài liệu, tra cứu), vòng lặp gọi–nhận–gọi tiếp, giới hạn số bước, xử lý khi model gọi sai. Chỗ thực hành tự nhiên là UC-15 (Research Agent) đang nằm trong Backlog.

### Toán tối thiểu cho L2 — không nhiều như em tưởng

| Mảng | Cần đúng những gì | Dùng để hiểu |
|---|---|---|
| Đại số tuyến tính | Vector, tích vô hướng, nhân ma trận, chuẩn (độ dài) | Embedding, cosine similarity — em đã dùng ở S2 |
| Giải tích | Đạo hàm, đạo hàm riêng, quy tắc chuỗi | Gradient descent, backprop |
| Xác suất – thống kê | Phân phối, kỳ vọng, phương sai, xác suất có điều kiện | Chỉ số đánh giá, overfitting, vì sao cần tập test |

Học toán **khi gặp chỗ cần nó**, không học trước cả giáo trình.

---

## 6. Từ SWE rẽ sang AI / ML Engineer

### Những gì em mang theo được

| Kỹ năng backend | Dùng lại ở phía AI/ML |
|---|---|
| API, streaming, timeout, retry | Phục vụ model, gọi model bên ngoài |
| Kafka, pipeline, idempotency | Đường ống dữ liệu và feature; chạy lại job training an toàn |
| PostgreSQL, mô hình dữ liệu | Lưu metadata, `pgvector`, dữ liệu huấn luyện |
| Redis | Cache kết quả model, giới hạn tần suất gọi API tốn tiền |
| Docker, CI | Đóng gói model, tự động hóa train–deploy |
| Test, "Compile ≠ Done" | Evals — test của hệ thống AI |
| Log, metric, correlation ID | Giám sát chất lượng model theo thời gian |
| Viết ADR, cân nhắc đánh đổi | Chọn model, cân chi phí ↔ chất lượng ↔ độ trễ |

### Hai cây cầu

| | → **AI Engineer** | → **ML Engineer** |
|---|---|---|
| Còn thiếu | L1.5 + kinh nghiệm chạy AI trong sản phẩm thật | L2 + L3 + L4 |
| Thời gian thêm (bán thời gian) | ~2–3 tháng | ~9–12 tháng |
| Bằng chứng cần có | Project có bộ đánh giá và số liệu; xử lý chi phí, độ trễ, lỗi | Hệ thống ML trọn vòng đời; hiểu model đủ để debug khi nó học sai |
| Toán | Gần như không thêm | Bắt buộc (bảng ở mục 5) |
| Điểm mạnh của người từ SWE sang | Biết làm hệ thống tin cậy — thứ nhiều bản demo AI thiếu | Biết đưa model ra production — phần khó nhất và thiếu người nhất |
| Điểm yếu phải bù | Trực giác về hành vi của model | Nền lý thuyết; kinh nghiệm thí nghiệm |

### Điểm quyết định — sau kỳ intern đầu tiên

Tự hỏi 3 câu, trả lời bằng **việc đã làm** chứ không bằng cảm giác:

1. Trong project 1, em tự nguyện bỏ thêm giờ vào phần nào: thí nghiệm chunking (S2) hay chống race condition (S3)?
2. Em đã làm L1.5 chưa, và có thấy việc đo–sửa–đo lại là thú vị không?
3. Việc ở kỳ intern, phần nào em muốn làm tiếp?

- Nghiêng về hệ thống → ở lại SWE, giữ AI ở L1.5. Đây đã là "SWE + AI" đúng nghĩa.
- Nghiêng về model nhưng thích làm sản phẩm → **AI Engineer**: xin vào team có tính năng AI, học tiếp qua việc.
- Nghiêng về model và muốn hiểu bên trong → **ML Engineer**: dành năm 4 cho L3 + project ML thật, cân nhắc luận văn về ML.

Không có lựa chọn nào đóng cửa các lựa chọn còn lại. Cái giá chỉ là thời gian.

---

## 7. Những thứ **không** học bây giờ

Danh sách này quan trọng ngang danh sách cần học. Với 15 giờ/tuần, mỗi thứ thêm vào là một thứ khác bị đẩy ra.

| Không học lúc này | Vì sao | Khi nào thì học |
|---|---|---|
| Kubernetes sâu | Chưa có hệ thống nào của em cần nhiều máy | Sau project 2, mức khái niệm |
| Bộ công cụ microservice (service discovery, API gateway…) | 2 service chưa cần; phỏng vấn intern hỏi nền tảng | Khi đi làm |
| Fine-tune / train LLM | Tốn GPU, cần L3; RAG + prompt giải quyết phần lớn bài toán sản phẩm | L3 trở đi |
| Framework AI nặng (LangChain, LlamaIndex) làm thứ đầu tiên | Che mất cơ chế. Em đã tự viết RAG bằng tay — đó là thứ tự đúng | Sau L1.5, khi đã biết nó làm hộ cái gì |
| Ngôn ngữ thứ 3 (Rust, C++…) | Java + Go + Python đã đủ rộng; cần **sâu** hơn | Khi công việc đòi hỏi |
| Frontend framework sâu | UI chỉ để demo (D31) | Nếu đổi sang hướng full-stack |
| Chứng chỉ cloud | Nhà tuyển dụng intern nhìn project và phỏng vấn | Khi công ty yêu cầu |

---

## 8. Mốc kiểm tra

| Ngày | Phải có trong tay | Nếu chưa có |
|---|---|---|
| 03/01/2027 | `v0.1.0` chạy bằng `docker compose up` | Cắt S6-1 (UI) xuống mức tối thiểu, không cắt test |
| 19/02/2027 | `v1.0.0`, CI xanh, 5 ADR, số liệu đo | Dời auth sang project 2 (đánh đổi ghi ở mục 6 của plan) |
| 15/04/2027 | Project 2 chạy được Go + Postgres + Redis; bộ evals cho project 1 | Dùng phương án project 2 nhẹ hơn |
| 31/05/2027 | Project 2 xong, có test tải | Bỏ Kafka khỏi phạm vi, giữ outbox + worker đọc bảng |
| 31/08/2027 | Project 3; L2 xong; ~100 bài DSA; CV 1 trang | Ưu tiên DSA + CV trước project 3 |
| Trước mùa phỏng vấn | 3 lần mock interview; trả lời trôi chảy 10 câu ở mục 8 của plan v6 | — |
| Sau intern đầu | Quyết định ở mục 6, ghi lý do | — |

---

## 9. Tài liệu

**Thuật toán**
1. [NeetCode Roadmap](https://neetcode.io/roadmap) — thứ tự chủ đề hợp lý, làm lần lượt

**Hệ thống** — xem mục 12 của `backend-techstack.md`

**L1.5 — AI Engineering**
2. [Building effective agents](https://www.anthropic.com/engineering/building-effective-agents) — khi nào cần agent, khi nào không
3. Sách *AI Engineering* (Chip Huyen) — chương về evaluation và RAG

**L2 — ML nền tảng**
4. [Google Machine Learning Crash Course](https://developers.google.com/machine-learning/crash-course) — miễn phí, ngắn
5. [Machine Learning Specialization](https://www.coursera.org/specializations/machine-learning-introduction) (Andrew Ng) — đầy đủ hơn
6. [3Blue1Brown — Linear Algebra](https://www.3blue1brown.com/topics/linear-algebra) — trực giác hình học cho vector và ma trận
7. Sách *Hands-On Machine Learning* (Aurélien Géron) — phần 1

**L3 — Deep learning**
8. [Neural Networks: Zero to Hero](https://karpathy.ai/zero-to-hero.html) (Andrej Karpathy) — tự viết từ backprop tới GPT nhỏ
9. [3Blue1Brown — Neural Networks](https://www.3blue1brown.com/topics/neural-networks)
10. [Practical Deep Learning](https://course.fast.ai/) (fast.ai) — làm trước, lý thuyết sau
11. [Dive into Deep Learning](https://d2l.ai/) — sách miễn phí có code

**L4 — ML systems**
12. Sách *Designing Machine Learning Systems* (Chip Huyen)
13. [Made With ML](https://madewithml.com/) — MLOps theo kiểu làm project
14. [Full Stack Deep Learning](https://fullstackdeeplearning.com/)

**Công cụ nền**
15. [The Missing Semester of Your CS Education](https://missing.csail.mit.edu/) — shell, git, debug: những thứ trường ít dạy
