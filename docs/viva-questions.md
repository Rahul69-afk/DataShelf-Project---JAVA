# Viva questions (20) with model answers

### 1. What are the steps to execute a query with JDBC?

1. Load/get a connection: here `HikariCP` gives a `Connection` from the pool.
2. Create a `PreparedStatement` with the SQL (values as `?`).
3. Bind parameters: `setLong`, `setString`, `setDouble` (and `setNull` for nulls).
4. `executeQuery()` for SELECT, `executeUpdate()` for INSERT/UPDATE/DELETE.
5. Read the `ResultSet` with `next()` and typed getters.
6. Close everything - this project uses try-with-resources so the `ResultSet`, `Statement` and
   `Connection` close automatically, even on an exception.

In this project the driver is never loaded by hand: `mysql-connector-j` registers itself, and Spring
Boot creates the pool from `spring.datasource.*`.

### 2. PreparedStatement vs Statement?

`Statement` concatenates SQL text, so a value like `' OR 1=1 --` becomes SQL and can change the query
(SQL injection). `PreparedStatement` sends the SQL once with `?` placeholders and the values
separately, so a value stays a value. It is also faster when the same query runs repeatedly because
MySQL can reuse the parsed statement. Every query that carries input in DataShelf uses
`PreparedStatement`; the only `Statement` is used for the trusted `schema.sql` / `sample-data.sql`
scripts, which have no values at all.

### 3. What is a transaction and what is ACID?

A transaction is a group of statements that succeed or fail together. ACID: **Atomicity** (all or
nothing), **Consistency** (constraints stay valid), **Isolation** (concurrent transactions do not see
each other's uncommitted work), **Durability** (a commit survives a crash). In MySQL with InnoDB this
comes from the engine; in Java it starts with `setAutoCommit(false)` and ends with `commit()` or
`rollback()`.

### 4. Where does DataShelf use a transaction and why?

`DatasetService.create()` writes four things: the `datasets` row, the `dataset_files` row, the
`dataset_columns` rows and the tag links. `Db.inTransaction()` runs them with auto-commit off; on any
failure it rolls back, and the copied CSV is deleted. Without this, a dataset could appear in search
with no profile or no file. The same helper is used for a download (log row + counter), a review
(review row + new average), approve/reject, and the seeding loader.

### 5. What are batch updates and where are they used?

`addBatch()` queues statements and `executeBatch()` sends them in one round trip. When profiling a
wide CSV, `DatasetColumnDao.insertBatch()` adds one INSERT per column and executes the batch once,
so 40 columns cost one network call instead of 40.

### 6. How is pagination implemented?

`LIMIT ? OFFSET ?` with `offset = (page - 1) * size`. `size` is clamped (`datashelf.page-size-max`
= 50), `page` is at least 1, and a separate `COUNT(*)` query with the **same** WHERE builder gives
the total. The JSON returns `page`, `size`, `total`, `totalPages`.

### 7. Which indexes exist and why?

`datasets`: status, category_id, quality_score, download_count, rating_avg, created_at, owner_id -
these are the filter and sort columns. `reviews.dataset_id`, `downloads.dataset_id`,
`bookmarks.user_id`, `dataset_columns.dataset_id` are foreign-key indexes so joins do not scan whole
tables. `FULLTEXT (title, description)` allows full-text search; the API uses `LIKE` for simple
substring and prefix matching, which needs no special syntax.

### 8. REST vs SOAP?

SOAP is XML in an envelope with a WSDL contract, heavy and strict. REST uses HTTP verbs
(GET/POST/PUT/DELETE) on resource URLs with JSON, and is stateless per request (DataShelf keeps only
a login cookie, and the API-key API has no session at all). For a browser front end and a Python
script, JSON REST is simpler and smaller.

### 9. Why JSON?

It is native to JavaScript (`JSON.parse` is built in), it is smaller than XML, Jackson converts Java
objects/maps in one line, and pandas can read it with `response.json()`. Also, the JSON shape here is
built by hand in `Views`, which keeps password hashes and file paths out of responses.

### 10. What is AJAX and where is it used?

AJAX is a request made by JavaScript without reloading the page. `assets/js/app.js` wraps `fetch()`;
every page loads its data after `boot()`, the search box fetches autocomplete after 220 ms of no
typing, and reviews/bookmarks update in place.

### 11. How is the file upload secured?

- Size: 10 MB checked in the service; Spring rejects a bigger request with 413.
- Type: extension must be `.csv`, and the first bytes must be text (no NUL byte, valid UTF-8) - a PNG
  renamed to `.csv` gets 415.
- Content: header present, at least one row, every row the same width, unique header names.
- Name: the file is written as `32 random hex chars + .csv`; the original name is only display
  metadata and keeps just its last path segment (`../../evil.csv` becomes `evil.csv`).
- Path: `FileStorageService.resolve()` normalises the stored path and requires it to start with
  `uploads/`.
- Disk: review/bookmark/file writes happen in a transaction; on failure the file is deleted.

### 12. How does type detection work?

For each column the non-null values are tested against candidates in a fixed order: BOOLEAN
(`true/false/yes/no` only, so `0/1` stays INTEGER), INTEGER, DECIMAL (must contain `.` or an
exponent), DATE (7 patterns). The first candidate where at least **80%** of values match wins, and
that ratio becomes `type_confidence` - so a column that is 90% numbers and 10% "n/a" is still INTEGER
with 0.9 confidence. If nothing reaches 80%, the column is CATEGORICAL when it has at most 50 distinct
values and at most 50% distinct values, otherwise TEXT.

### 13. How is the quality score computed?

`score = 40 * completeness + 25 * (1 - duplicate row ratio) + 35 * type consistency`, rounded to
0-100.

- completeness = 1 - null cells / all cells (how much of the file is filled in),
- duplicate rows = rows that exactly repeat an earlier row (they add no information),
- type consistency = average of the per-column confidences, weighted by non-null cells.

The explanation stored with the score shows each part, e.g. `Completeness 98.2% -> 39.3/40;
duplicate rows 0 of 24 (0.0%) -> 25.0/25; type consistency 99.4% -> 34.8/35; total 99.1 -> 99`.

### 14. How is the average rating kept correct?

`reviews` has `UNIQUE (user_id, dataset_id)`, so one member can rate a dataset once - the database
enforces it, not the Java code. After insert/update/delete the service reads all ratings for the
dataset and stores `rating_avg = Ratings.average(...)` rounded to two decimals plus the new count, in
the same transaction. If the transaction rolls back, the old average stays.

### 15. Session login vs API key?

The web UI uses an HTTP session: login writes the user id into the session and rotates the session id
(`changeSessionId()`), the cookie is `HttpOnly`, and the role is read from the database on every
request. Scripts cannot manage cookies, so each member can generate one API key (`ds_` + 48 hex) and
send it as `X-API-Key`. The interceptor resolves the key, records `last_used_at`, applies the rate
limit, and stores the owner on the request. Regenerating deletes the old key in the same transaction.

### 16. How does the rate limiter work?

Each key has a deque of request timestamps. Before a request, timestamps older than 60 seconds are
dropped; if 60 remain, the request is rejected with 429 and `Retry-After` = seconds until the oldest
request leaves the window. Otherwise the current time is appended. It is a sliding window, kept in
memory; a cluster would need Redis.

### 17. How are passwords stored?

With BCrypt (cost 10): `BCrypt.hashpw(password, BCrypt.gensalt(10))`, verified with
`BCrypt.checkpw`. BCrypt adds a random salt per hash and is deliberately slow, so a stolen database
cannot be turned into passwords with a fast hash table (unlike a plain SHA-256). The hash is never
sent to a client.

### 18. Why a DAO layer and a connection pool?

The DAO keeps SQL in one place per table, so the service layer only expresses rules. The pool
(HikariCP, 10 connections) avoids a TCP + login handshake per request and fails fast with a 10 s
timeout instead of hanging. `Db` concentrates `getConnection()` and try-with-resources in one class,
so no DAO can leak a connection.

### 19. How works the schema comparison?

Both datasets must be approved. Their `dataset_columns` are read, and column names are compared with
type strings: same name and type -> matching, same name different type -> mismatch, present in one only
-> onlyInA / onlyInB. Similarity = matching / union of column names, in percent.

### 20. What would you improve with more time?

Hashing API keys in the database (only showing the key once), a real pagination cursor for very large
tables, moving the rate limiter and sessions to Redis for a cluster, storing profiles in a table with
a JSON column type instead of TEXT, computing the histogram in SQL, and adding integration tests with
Testcontainers instead of only unit tests.
