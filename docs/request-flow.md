# Request flow: from a click to JSON on the screen

Example: the browse page asks for the most downloaded datasets.

```
Browser (browse.html)
  -> assets/js/app.js: api.get('/api/datasets?sort=downloads&size=12')
  -> fetch() with credentials: 'same-origin' (sends the JSESSIONID cookie)
  -> embedded Tomcat (port 8080)
  -> DispatcherServlet routes to DatasetController.list(...)
  -> method arguments: q, category, tag, minRating, minSizeMb, maxSizeMb,
                       minQuality, maxQuality, sort, page, size
  -> DatasetDao.DatasetQuery(text, category, tag, ..., "APPROVED", null)
  -> DatasetService.list(query, page, size)
     -> DatasetDao.count(connection, query)     one "?"-parameterised COUNT query
     -> DatasetDao.findPage(connection, query, limit, offset)
        -> Db.read(): one connection from the Hikari pool, try-with-resources
        -> PreparedStatement with the shared WHERE builder
        -> LIMIT ? OFFSET ?
        -> MySQL 8 (indexes on status / download_count / rating_avg / created_at)
        -> ResultSet -> Dataset records
  -> new Page<>(content, page, size, total)
  -> Views.page(...) -> LinkedHashMap ({"content","page","size","total","totalPages"})
  -> Jackson serialises the map to JSON
  -> HTTP 200 + Content-Type: application/json
  -> fetch() resolves -> datasetCard() builds HTML -> DOM
```

## Layer responsibilities

| Layer | Responsibility | Must not |
|-------|----------------|----------|
| `static/*.html` + `app.js` | render, validate input, call the API | build SQL |
| `controller` | HTTP verbs, status codes, session check, JSON shape | talk to JDBC directly |
| `service` | rules (ownership, moderation, transactions, profiling) | know about HTTP |
| `dao` | SQL with `PreparedStatement`, `ResultSet` mapping | decide permissions |
| `Db` | borrow/close connections, `setAutoCommit(false)`, commit/rollback | build SQL |
| MySQL | constraints, indexes, aggregates | - |

## Why the loop is safe

1. **Every value is a parameter.** The `WHERE` clause is assembled from fixed fragments, values go
   into `?`; `ORDER BY` comes from a `switch` over fixed strings.
2. **The connection always comes back.** `Db.read` / `Db.inTransaction` use try-with-resources, and
   auto-commit is restored in a `finally`.
3. **A failed write leaves nothing behind.** The transaction rolls back, the service deletes the
   copied upload, and the client gets a JSON error.
4. **The count matches the page.** Both queries share the same filter builder.

## Error path

```
service throws ValidationException (400)
  -> GlobalExceptionHandler.handleApi()
  -> {"timestamp","status","error","message","path"}
  -> app.js turns it into an Error and shows toast(message, 'error')
```

Spring-level failures are mapped too: `MaxUploadSizeExceededException` -> 413,
`MissingServletRequestPartException` -> 400, `HttpMessageNotReadableException` -> 400,
`HttpRequestMethodNotSupportedException` -> 405, `NoResourceFoundException` -> 404,
`TooManyRequestsException` -> 429 with `Retry-After`, anything else -> 500 (stack trace only in the
log).

## Status codes by flow

| Flow | Codes |
|------|-------|
| Login | 200, 400 (missing field), 401 (wrong password) |
| Register | 201, 400 (invalid username/email/password), 409 (taken) |
| Upload | 201, 400 (bad CSV / unknown category / missing part), 401, 413, 415 |
| Preview / profile | 200, 401 (only for non-approved as anonymous), 404 |
| Download | 200, 200 + log, 404 (not visible), 429 (API key) |
| Review | 201, 200 (update), 204 (delete), 400 (rating), 401, 404, 409 (duplicate) |
| Admin | 200, 403 (member), 404, 409 (already approved/rejected) |
| Analytics | 200, 401, 403 |
