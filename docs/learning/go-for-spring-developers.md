# Go for Backend, Learned from Spring Boot

> **Written for:** you, with Spring Boot 4 / Java 25 experience from `smart-doc-assistant`
> **Goal:** build a production-shaped REST API in Go and explain every line of it
> **Installed:** Go 1.27 (`go version`)

**How this file works**

- Short code fragments show *language features*. They are not solutions.
- Exercises have hints but no answers. You type everything yourself.
- Your existing rules still apply: **test first**, **Compile ≠ Done**, and answers to 🧠 questions go in `docs/learning-log.md`.
- For each 🧠 question, answer "what breaks if you don't?", not only "what do I do?"

---

## 1. The mindset shift

Spring and Go do the same job with opposite philosophies.

| | Spring Boot | Go |
|---|---|---|
| **Philosophy** | Framework calls your code | Your code calls libraries |
| **Wiring** | Container, annotations, proxies | Plain function calls in `main()` |
| **Errors** | Exceptions travel up invisibly | Errors are return values, handled at each step |
| **Behaviour lives in** | Annotations (`@Transactional`) | Visible statements (`tx.Commit`) |
| **Failure you usually debug** | "Why did this magic not fire?" | "Why did I forget this step?" |

The trade: Go has more lines, but you can follow the whole request by reading code from top to bottom.

**Useful side effect for you:** in Go you must write by hand what Spring does for you. That makes it good practice for your earlier gaps, namely the MVC request pipeline and `Optional`/not-found handling.

---

## 2. Your Spring vocabulary in Go

### Application structure

| Spring | Go | Notes |
|---|---|---|
| `pom.xml` / Maven | `go.mod` + `go` command | Build, test, format and dependencies are built in |
| `@RestController` | Handler struct with methods | Plain struct |
| `@GetMapping("/{id}")` | `mux.HandleFunc("GET /documents/{id}", h.Get)` | Standard library since Go 1.22 |
| `@PathVariable UUID id` | `r.PathValue("id")` then `uuid.Parse` | You get a string, and conversion is your job |
| `@RequestParam` | `r.URL.Query().Get("status")` | Missing and empty both give `""` |
| `@RequestBody` + `@Valid` | `json.NewDecoder(r.Body).Decode(&req)` + your validation | `go-playground/validator` is optional |
| `ResponseEntity.ok(dto)` | Set header, `w.WriteHeader(200)`, encode JSON | Usually wrapped in your own `writeJSON` helper |
| `@Service` | Plain struct with a constructor function | No annotation |
| `@RequiredArgsConstructor` + DI | `NewService(repo)` called in `main()` | "DI" means passing arguments |
| `@RestControllerAdvice` | An error-to-status function, plus middleware | See section 5 |
| Servlet `Filter` | Middleware: `func(http.Handler) http.Handler` | Logging, auth, panic recovery |
| `application.yml` | Environment variables read into a `Config` struct | `os.Getenv` or a small library |

### Data layer

| Spring | Go | Notes |
|---|---|---|
| `JpaRepository` | `pgx` + handwritten SQL, or `sqlc` | **No ORM is the common default.** `GORM` exists, but learn SQL first |
| `Optional<Document>` | `(Document, error)` | Not found is usually an error value |
| `Specification` | Build the SQL conditionally, or `sqlc`'s nullable params | Your `DocumentSpec` becomes visible SQL |
| `Pageable` / `Page<T>` | Your own `limit`/`offset` params and response struct | Sort columns need an allowlist |
| `@Transactional` | `Begin` → work → `Commit`, with `defer Rollback` | Explicit, see section 6 |
| Flyway / Liquibase | `goose` or `golang-migrate` | Same idea |
| Entity lifecycle, dirty checking | **Does not exist** | A struct is only data; nothing is saved unless you run a query |

### Java language

| Java | Go |
|---|---|
| `class` | `struct` + methods |
| `record DocumentResponse(...)` | `struct` with `json:"..."` tags |
| `implements DocumentService` | Nothing: a type satisfies an interface if the methods match |
| `extends` | No inheritance; use composition and embedding |
| `public` / `private` | `Uppercase` = visible outside the package, `lowercase` = private to it |
| `enum DocumentStatus` | `type Status string` + `const` values (**no compiler-enforced closed set**) |
| `try` / `catch` / `finally` | `if err != nil` and `defer` |
| `null` | `nil`, but only for pointers, slices, maps, channels, funcs and interfaces |
| `List<T>` / `Map<K,V>` | `[]T` / `map[K]V` |
| `Stream.map/filter` | Usually a `for` loop |
| MapStruct | A plain function, e.g. `toResponse(doc)` |
| Virtual thread | Goroutine (`go f()`), the closest match |
| `ThreadLocal` | `context.Context`, passed explicitly as the first argument |
| JUnit + Mockito | `testing` + `httptest` + small handwritten fakes |

---

## 3. Language features that will surprise you

### Zero values replace uninitialized and `null`

Every variable starts usable: `0`, `""`, `false`, or `nil` for reference-like types. A `Document{}` has an empty string for `Title`, not `null`.

🧠 **Q1.** A client sends JSON without a `title`. Your Go struct has `Title string`. How do you tell "missing" from "sent as empty"? Find two approaches and compare them.

### Multiple returns and explicit errors

```go
doc, err := repo.FindByID(ctx, id)
if err != nil {
    return Document{}, fmt.Errorf("find document %s: %w", id, err)
}
```

`%w` *wraps* the error, like `new RuntimeException("msg", cause)`. It keeps the cause inspectable through `errors.Is` and `errors.As`.

### Interfaces are implicit and small

Java declares the interface beside the implementation. Go usually declares it **where it is used**:

```go
// In the service package: only what this service needs
type documentStore interface {
    FindByID(ctx context.Context, id uuid.UUID) (Document, error)
}
```

Proverb: **"Accept interfaces, return structs."** Your `DocumentService` + `DocumentServiceImplementation` pair would normally be one concrete `Service` struct in Go, with no interface until a consumer needs one.

🧠 **Q2.** Why is the `DocumentService` interface less necessary in Go than a `documentStore` interface? Think about who needs to swap what in tests.

### Pointers, without arithmetic

Everything in Go is passed by value, including structs. Passing a pointer lets the callee modify the original and avoids copying a large struct.

```go
func (d Document)  Title() string     { ... } // value receiver: works on a copy
func (d *Document) Rename(t string)   { ... } // pointer receiver: changes the original
```

Rule of thumb: if any method needs a pointer receiver, make them all pointer receivers.

### `defer` is your `finally`

`defer` runs when the **function** returns, not when the block ends. It's the equivalent of try-with-resources:

```go
rows, err := pool.Query(ctx, sql, args...)
if err != nil { return nil, err }
defer rows.Close()
```

### Tooling worth learning on day one

```bash
go mod init example.com/doclite   # create go.mod
go run ./cmd/api                  # run
go test ./...                     # all tests
go test -race ./...               # tests with the data race detector
go vet ./...                      # catch suspicious code
gofmt -w .                        # one standard format, nothing to debate
```

---

## 4. The request pipeline: what Spring was hiding

Compare this to what you learned about the MVC pipeline in Sprint 1. Each step on the left is code you write yourself on the right.

```mermaid
flowchart LR
  subgraph Spring["Spring does this for you"]
    A1[DispatcherServlet] --> A2[HandlerMapping]
    A2 --> A3[Argument conversion<br/>String to UUID]
    A3 --> A4[Controller]
    A4 --> A5[Jackson serializes DTO]
    A3 -. exception .-> A6[HandlerExceptionResolver<br/>@RestControllerAdvice]
  end
  subgraph Go["You write this in Go"]
    B1[http.Server] --> B2[ServeMux match]
    B2 --> B3["uuid.Parse(r.PathValue)"]
    B3 --> B4[service call]
    B4 --> B5[json encode]
    B3 -. err .-> B6[writeError + return]
    B4 -. err .-> B6
  end
```

Your `getDocumentById` in pseudocode, as a Go handler:

```text
function Get(w, r):
    id = parse UUID from path value
    if parse failed → write 400 problem response, RETURN
    doc, err = service.Get(r.Context(), id)
    if err → map err to a status, write the problem response, RETURN
    write 200 + JSON
```

⚠️ Notice each `RETURN`. Writing the error response doesn't stop the function. Forgetting `return` after `http.Error` is a classic Go bug: the handler keeps running and writes a second response.

🧠 **Q3.** In Spring, a bad UUID causes `MethodArgumentTypeMismatchException`. Where is the equivalent decision made in Go, and which layer should own it?

---

## 5. From `GlobalExceptionHandler` to error values

Your handler maps exception *types* to status codes. In Go, you map error *values and types*:

| Your Java | Go idiom |
|---|---|
| `class NotFoundException extends RuntimeException` | `var ErrNotFound = errors.New("not found")` (a sentinel) |
| `throw new NotFoundException(...)` | `return Document{}, ErrNotFound`, or wrap it with `%w` |
| `@ExceptionHandler(NotFoundException.class)` | `errors.Is(err, ErrNotFound)` |
| Exception with extra fields | Custom type implementing `Error() string`, checked with `errors.As` |
| `ProblemDetail` | Your own struct, sent as `application/problem+json` (RFC 9457) |

The flow you need to design:

```mermaid
sequenceDiagram
  participant H as Handler
  participant S as Service
  participant R as Repository
  participant DB as PostgreSQL
  H->>S: Get(ctx, id)
  S->>R: FindByID(ctx, id)
  R->>DB: SELECT ...
  DB-->>R: no rows (pgx.ErrNoRows)
  R-->>S: ErrNotFound (translated)
  S-->>H: wrapped error
  H->>H: errors.Is → 404 ProblemDetail
```

**`panic` is not `throw`.** Use it for programmer bugs and impossible states, not for "document not found". `net/http` recovers panics in the handler goroutine, but **a panic in a goroutine you started yourself crashes the whole process** unless that goroutine recovers it.

🧠 **Q4.** Why should the repository translate `pgx.ErrNoRows` to `ErrNotFound` instead of letting the handler check for `pgx.ErrNoRows`? What breaks if you later change database library?

🧠 **Q5.** Your `DocumentResponse` hides `storagePath`. If an internal error message says `open /var/data/abc.pdf: permission denied` and you send `err.Error()` to the client, what did you just leak? Design what gets logged and what gets returned.

---

## 6. From `@Transactional` to explicit transactions

`@Transactional` works through a proxy that keeps the transaction in a `ThreadLocal`. Go has neither, so the same structure is visible:

```go
tx, err := pool.Begin(ctx)
if err != nil { return err }
defer tx.Rollback(ctx) // no effect once committed

// ... queries using tx ...

return tx.Commit(ctx)
```

The lesson you closed in Sprint 1 applies unchanged: the transaction covers only database statements. Deleting a file from disk is **not** rolled back.

**A real case from your code.** `DocumentServiceImplementation.deleteById` reads the document, checks for `PROCESSING`, and then deletes it. That's check-then-act.

🧠 **Q6.** Between the check and the delete, a background job sets the status to `PROCESSING`. What happens? Rewrite the logic in Go using one SQL statement, so the check and the delete are atomic. Hint: `DELETE ... WHERE`, then look at `RowsAffected`.

🧠 **Q7.** After that change, 0 rows affected could mean "does not exist" *or* "is processing". How do you return the right one of 404 and 409? Then ask yourself: is the same race present in your Java code today?

---

## 7. Concurrency: goroutines, channels and `context`

You already know the concept from virtual threads: cheap tasks scheduled onto a few OS threads. `net/http` runs each request in its own goroutine, so **handlers run concurrently by default**, just like Tomcat's worker threads.

| Tool | Use for | Java equivalent |
|---|---|---|
| `go f()` | Start a concurrent task | `Thread.startVirtualThread(f)` |
| `sync.WaitGroup` | Wait for N tasks | `CountDownLatch` |
| `errgroup` (`golang.org/x/sync`) | Wait, get the first error, cancel the rest | `StructuredTaskScope` (preview) |
| Channel | Pass work or results between goroutines | `BlockingQueue` |
| `sync.Mutex` | Protect shared state | `ReentrantLock` |
| `context.Context` | Cancellation and deadlines through the call chain | Partly `@Transactional(timeout)`, `ThreadLocal`; no direct equivalent |

**Context rules**

- It's the first parameter of anything that does I/O: `func (r *Repo) FindByID(ctx context.Context, ...)`.
- In handlers, use `r.Context()`. It's cancelled when the client disconnects.
- Pass it down the call chain; don't store it in a struct.

🧠 **Q8.** A client uploads a document and disconnects. If your background processing job uses `r.Context()`, what happens to it? Which context should it use instead? This maps directly to your upcoming async processing work.

🧠 **Q9.** Every goroutine needs a known way to stop. What leaks if a goroutine blocks forever sending on a channel nobody reads? Would this show up in a test that passes?

---

## 8. Gotchas for Java developers

Each one was confirmed by running it on Go 1.27. Predict the result first, then run it yourself.

| # | Trap | What happens | Java instinct it breaks |
|---|---|---|---|
| 1 | `var s []string` encoded to JSON | Gives `null`, not `[]`; `[]string{}` gives `[]` | "An empty list is an empty list" |
| 2 | Write to a nil map (`var m map[string]int; m["a"] = 1`) | **Panic**. Reading it is fine | Reads and writes fail the same way |
| 3 | `b := a[:2]; b = append(b, 99)` | Can overwrite `a[2]`, because they share an array | `subList` is the nearest match, but `append` is subtler |
| 4 | A nil `*MyErr` returned as `error` | `err != nil` is **true** | "null is null" |
| 5 | Method with a value receiver changes a field | The change is lost, because it edited a copy | Objects are always references |
| 6 | Lowercase struct field | Silently skipped by `encoding/json` | Private fields can still be serialized with Jackson |
| 7 | `defer` inside a loop | Runs at function end, so resources pile up | `try` blocks close per iteration |
| 8 | Unchecked `status := Status("banana")` | Compiles fine; `const` values aren't a closed set | Enums reject unknown values |

Trap 1 is an API contract bug: clients calling `.length` on your `content` field get a crash. Add it to your test list for list endpoints.

---

## 9. Project layout

Go prefers **packaging by feature**, and it **refuses to compile circular imports** between packages.

```text
doclite/
├── cmd/api/main.go             # wiring only: config, pool, handlers, server
├── internal/
│   ├── document/
│   │   ├── document.go         # domain types, status values, errors
│   │   ├── service.go          # business rules
│   │   ├── postgres.go         # SQL
│   │   └── http.go             # handlers, request/response structs
│   └── platform/
│       └── httpx/              # writeJSON, writeProblem, middleware
├── migrations/
└── go.mod
```

- `internal/` is compiler-enforced: other modules can't import it.
- Avoid package names like `utils`, `common`, `models` or `controllers`. Callers read `document.Service`, and the package name is part of that.
- Your layering rules still hold: handlers hold no business logic, and response structs stay separate from storage structs.

🧠 **Q10.** Compare this to your `controllers/services/repositories` layout. If `service.go` needs a database transaction but must not know about `pgx`, where does the transaction boundary go? There's no single right answer. Find two options and pick one.

---

## 10. Testing

| Spring | Go |
|---|---|
| `@WebMvcTest` + `MockMvc` | `httptest.NewRecorder()` + `httptest.NewRequest()` |
| `@ParameterizedTest` | Table-driven test with `t.Run` |
| Mockito | Handwritten fake struct implementing your small interface |
| `@DataJpaTest` + Testcontainers | `testcontainers-go` with real PostgreSQL |
| `assertThat` | `if got != want { t.Errorf(...) }`, or `testify` |

Table-driven shape (fill in the cases and body yourself):

```go
tests := []struct {
    name       string
    pathID     string
    wantStatus int
}{
    // your cases here
}
for _, tt := range tests {
    t.Run(tt.name, func(t *testing.T) { /* ... */ })
}
```

Test files sit next to the code as `xxx_test.go`, and always run with `-race`.

---

## 11. Build it: `doclite`

Rebuild a small version of your document API. You already know the domain, so all your attention can go to Go.

**Keep it in a separate repo**, not inside `smart-doc-assistant`.

Each stage is done only when: **tests were written first**, `go test -race ./...` and `go vet ./...` pass, and you can answer the 🧠 questions listed.

| Stage | Build | New concepts | Questions |
|---|---|---|---|
| **0. Language** (3–5h) | Finish [A Tour of Go](https://go.dev/tour/), then run all 8 gotchas | Syntax, slices, maps, interfaces | Q1, Q2 |
| **1. In-memory API** (4–6h) | `GET /documents/{id}` and `GET /documents` backed by a map | `net/http`, JSON, `httptest` | Q3 |
| **2. Errors** (3–4h) | `DELETE /documents/{id}`, RFC 9457 errors, logging and panic recovery middleware | Sentinel errors, `errors.Is`, middleware, `slog` | Q4, Q5 |
| **3. PostgreSQL** (6–8h) | Replace the map with `pgx`, plus migrations; filters and pagination with a sort allowlist | SQL, nullable columns, connection pool, Testcontainers | Q6, Q7, Q10 |
| **4. Concurrency** (5–7h) | Background worker that moves `UPLOADED` → `PROCESSING` → `READY` | Goroutines, channels, `context`, the race detector | Q8, Q9 |
| **5. Production shape** (3–4h) | Config from env, graceful shutdown, `/healthz`, multi-stage Dockerfile | `http.Server.Shutdown`, `signal.NotifyContext` | See below |

**Stage 5 question:** you press Ctrl-C while 3 requests and 1 background job are running. List what should happen, in order.

### Edge cases your tests must cover

- `GET /documents/not-a-uuid` → 400
- A valid UUID that doesn't exist → 404
- `?status=banana` → 400 (see gotcha 8)
- `?limit=-1` and `?limit=1000000`
- `?sort=password; DROP TABLE documents` → rejected by your allowlist
- A list with no results → `[]`, not `null` (see gotcha 1)
- Deleting while `PROCESSING` → 409
- Deleting twice → 204, then 404
- Two concurrent deletes → exactly one 204

### Ownership check for yourself

Before calling `doclite` finished, can you do these **without notes**?

1. Trace a request from the TCP connection to the JSON response, naming each function.
2. Explain the difference between a nil slice, an empty slice, and a nil map.
3. Explain why a nil pointer inside an `error` isn't `nil`.
4. Show where a goroutine in your code stops.
5. Describe one thing Go made harder than Spring and one thing it made clearer, using your own code as the example.

---

## 12. When to choose which

Be ready to discuss this in interviews. A balanced answer beats "X is better."

| Go tends to fit | Spring tends to fit |
|---|---|
| Small network services, proxies and infrastructure tools | Large business domains with complex rules |
| Fast startup and a single small deployable binary | Mature enterprise integrations (security, batch, messaging) |
| Teams that value few dependencies and readable control flow | Teams that value convention and a broad, integrated framework |

---

## 13. Resources

Read in this order, and only when your current stage needs them:

1. [A Tour of Go](https://go.dev/tour/): the interactive basics
2. [Effective Go](https://go.dev/doc/effective_go): idioms (it predates generics and modules, so read it for style)
3. [Go Code Review Comments](https://go.dev/wiki/CodeReviewComments): what reviewers will flag
4. [Routing Enhancements for Go 1.22](https://go.dev/blog/routing-enhancements): the `ServeMux` patterns
5. [Working with Errors in Go 1.13](https://go.dev/blog/go1.13-errors): `%w`, `errors.Is`, `errors.As`
6. [Go Concurrency Patterns: Context](https://go.dev/blog/context): how cancellation propagates
7. [Data Race Detector](https://go.dev/doc/articles/race_detector): what `-race` can and can't find
8. [pgx](https://github.com/jackc/pgx) and [sqlc](https://sqlc.dev/): PostgreSQL access
9. *Let's Go* and *Let's Go Further* by Alex Edwards: paid books that follow this same kind of API project

**Keywords to look up when stuck:** `http.Handler`, `http.HandlerFunc`, `ServeMux`, `httptest.ResponseRecorder`, `errors.As`, `pgxpool`, `log/slog`, `signal.NotifyContext`, `errgroup`.
