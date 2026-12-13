# DataShelf - a dataset marketplace with automatic CSV profiling

DataShelf is a MCA mini project for **Java & Enterprise Web Technologies**. Students upload a CSV
dataset; the server profiles it automatically (column types, nulls, statistics, histograms, quality
score); everyone else can browse, search, compare, review, bookmark and download datasets. The whole
feature set is exposed as JSON REST web services, so a Python notebook can use the same API as the
web UI.

- **Java 17 source level** (runs on any installed JDK 17+; verified on JDK 25)
- **Spring Boot 3.5** (`@RestController`, JSON, multipart, embedded Tomcat)
- **Plain JDBC only** - `java.sql.Connection / PreparedStatement / ResultSet`, transactions,
  batch updates, GROUP BY aggregates, pageable queries. **No Hibernate, JPA or Spring Data.**
- **MySQL 8** - one config file (`src/main/resources/application.properties`)
- **HTML + CSS + vanilla JavaScript** with `fetch()` and Chart.js (no JSP, no React)

---

## 1. Why Spring Boot instead of JAX-RS/Jersey

Both were allowed. Spring Boot was chosen because the project needs **JSON + multipart upload +
static front-end + embedded server in one runnable jar**. With Jersey on Tomcat those pieces need
extra wiring (Jackson provider, multipart configuration, a servlet container, a WAR build), while
Spring Boot gives them out of the box while still letting every database call go through plain
JDBC. No ORM is used: every query is written by hand.

---

## 2. Features

| Area | What is implemented |
|------|---------------------|
| Accounts | Register, login (username **or** email), logout, BCrypt passwords, session cookie |
| Roles | MEMBER uploads/reviews/bookmarks/downloads; ADMIN moderates and sees platform analytics |
| Upload | Multipart, 10 MB limit, `.csv` extension check, UTF-8/binary check, consistent column count, duplicate/blank header check |
| Profiling | Type detection (INTEGER, DECIMAL, BOOLEAN, DATE, CATEGORICAL, TEXT), nulls + null %, distinct, min/max/mean/median/std dev, top 5 categorical values, 10-bin histogram |
| Quality | 0-100 score with a human readable explanation, stored per dataset |
| Transaction | Dataset row + stored-file row + column profiles (batch) + tags are written in **one** transaction, the copied file is deleted if it rolls back |
| Discovery | `LIKE` search on title/description, autocomplete, filters (category, tag, rating, size, quality), sorting, pagination |
| Reviews | One rating per member per dataset (unique key), average recomputed inside the same transaction, edit/delete |
| Preview | First N rows + column names as JSON (default 50, max 100) |
| Compare | Two datasets: matching columns, type mismatches, columns only in A / only in B, similarity % |
| API keys | One personal key per member, `X-API-Key` header, 60 requests/minute sliding window (429 + `Retry-After`) |
| Downloads | Every download logged (session or API key), counter incremented in the same transaction, owner chart |
| Analytics | Uploads per week, downloads per category, top datasets, average quality per category, contributors (all aggregated by MySQL) |
| Front end | 12 pages with cards, quality ring, histogram bars, preview table, drag & drop upload, Chart.js charts |

---

## 3. Folder structure

```
Java Mini/
├── pom.xml                          Maven build (Spring Boot, JDBC driver, HikariCP, BCrypt, Commons CSV)
├── schema.sql                       MySQL 8 schema (tables, FKs, indexes, FULLTEXT)
├── sample-data.sql                  5 users, 8 categories, 18 tags, 24 datasets, reviews, bookmarks, 8 weeks of downloads
├── sample-datasets/                 6 real-looking CSVs with deliberate missing values
│   ├── student_marks.csv
│   ├── city_temperatures.csv
│   ├── product_sales.csv
│   ├── movie_ratings.csv
│   ├── employee_salaries.csv
│   └── library_loans.csv
├── docs/
│   ├── er-diagram.md                Mermaid ER diagram
│   ├── architecture.md              Mermaid architecture diagram
│   ├── sequence-diagrams.md         Upload/profile and API-key download sequences
│   ├── request-flow.md              Browser -> fetch -> controller -> service -> DAO -> JDBC -> MySQL -> JSON
│   └── viva-questions.md            20 viva questions with answers
├── uploads/                         Uploaded CSV files (random 32-hex names, created on first start)
└── src/
    ├── main/java/com/datashelf/
    │   ├── DataShelfApplication.java            entry point
    │   ├── config/    DataSourceConfig (Hikari), Db (connections + transactions),
    │   │              DatabaseInitializer, Settings, SqlScripts, WebConfig
    │   ├── controller/ Auth, Dataset, Review, Bookmark, Catalog, Analytics, Admin, ApiV1
    │   ├── dao/       User, ApiKey, Category, Tag, Dataset, DatasetColumn, Review,
    │   │              Bookmark, Download, Analytics (all plain JDBC)
    │   ├── exception/ ApiException + 8 subclasses + GlobalExceptionHandler
    │   ├── model/     User, ApiKey, Category, Tag, Dataset, DatasetColumn, Review,
    │   │              Download, Page, ValueCount, HistogramBin
    │   ├── profiler/  CsvParser, TypeDetector, Statistics, DatasetProfiler, ColumnProfile, DatasetProfile
    │   ├── service/   AuthService, ApiKeyService, DatasetService, ReviewService, BookmarkService,
    │   │              CategoryService, TagService, AnalyticsService, FileStorageService,
    │   │              RateLimiter, SampleDataLoader
    │   ├── util/      Hashing (SHA-256), Ratings, Views (JSON mapping)
    │   └── web/       SessionAuth, ApiKeyInterceptor
    ├── main/resources/
    │   ├── application.properties   all settings
    │   └── static/                  index, login, browse, dataset, upload, my-datasets,
    │                                my-downloads, bookmarks, compare, api-key, admin, analytics
    │       └── assets/css/app.css, assets/js/app.js
    └── test/java/com/datashelf/     30 JUnit 5 tests
```

---

## 4. Setup and run

### 4.1 Create the database and the application user (once)

```sql
CREATE DATABASE datashelf CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'datashelf'@'localhost' IDENTIFIED BY 'datashelf';
GRANT ALL PRIVILEGES ON datashelf.* TO 'datashelf'@'localhost';
FLUSH PRIVILEGES;
```

Run that as an administrator (`mysql -u root -p`). Then either let the application apply the schema
on startup (it does), or apply it yourself:

```bash
mysql -u datashelf -p datashelf < schema.sql
```

### 4.2 Configure

`src/main/resources/application.properties` is the **only** config file:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/datashelf?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8
spring.datasource.username=datashelf
spring.datasource.password=datashelf
```

`DB_URL`, `DB_USER`, `DB_PASS` and `DATASHELF_PORT` environment variables override these without
editing the file.

### 4.3 Build, test, run

```bash
mvn clean test          # 30 JUnit tests (no database required)
mvn spring-boot:run      # http://localhost:8080
```

or `mvn clean package` and `java -jar target/datashelf-1.0.0.jar`.

On the first start, `DatabaseInitializer` applies `schema.sql`, then `SampleDataLoader` loads
`sample-data.sql` and **profiles all 24 sample datasets with the real profiling engine** (copying each
sample CSV into `uploads/` with a random name and SHA-256). The second start does nothing extra.

### 4.4 Default logins

| Username | Password | Role |
|----------|----------|------|
| `admin` | `Admin@123` | ADMIN |
| `asha` | `Member@123` | MEMBER |
| `ravi` | `Member@123` | MEMBER |
| `meera` | `Member@123` | MEMBER |
| `karthik` | `Member@123` | MEMBER |

`asha` also has a seeded demo API key: `GET /api/me/api-key` after logging in shows it (regenerate it
if you want a fresh one).

---

## 5. Database design

Eleven tables: `users`, `api_keys`, `categories`, `tags`, `datasets`, `dataset_files`,
`dataset_columns`, `dataset_tags`, `reviews`, `bookmarks`, `downloads` (see `docs/er-diagram.md`).

Highlights:

- `reviews` has `UNIQUE (user_id, dataset_id)` - the database itself prevents a second rating.
- `datasets` has indexes on `status`, `category_id`, `quality_score`, `download_count`,
  `rating_avg`, `created_at`, `owner_id`, and `FULLTEXT (title, description)`.
- `dataset_columns` stores one profile row per column; it is filled with `addBatch()` /
  `executeBatch()`, one network round trip for the whole file.
- `dataset_files` stores the random stored name, the path, the size and a 64 character SHA-256.

---

## 6. REST API

All endpoints return JSON except `/download` (CSV) and `/logout` / `DELETE` (204, no body).
Every list endpoint returns `{"content":[...], "page":1, "size":12, "total":21, "totalPages":2}`.
Errors always look like this:

```json
{ "timestamp": "2026-12-05T13:35:34.37Z", "status": 404,
  "error": "NOT_FOUND", "message": "Dataset 9999 was not found.",
  "path": "/api/datasets/9999" }
```

### 6.1 Auth and account

| Method | Path | Auth | Notes |
|--------|------|------|-------|
| POST | `/api/auth/register` | - | 201; username 3-40 `[A-Za-z0-9_]`, email, password >= 8 chars |
| POST | `/api/auth/login` | - | 200; accepts username **or** email |
| POST | `/api/auth/logout` | session | 204 |
| GET | `/api/auth/me` | - | 200 `{"user":{...}}`; `{"user":{}}` when anonymous |
| GET | `/api/me/api-key` | session | 200; 404 when no key exists yet |
| POST | `/api/me/api-key` | session | 200; creates or **regenerates** (old key dies immediately) |
| GET | `/api/me/datasets` | session | my uploads (all statuses) |
| GET | `/api/me/downloads` | session | my download history |
| GET | `/api/me/stats` | session | uploads/approved/pending/downloads/average quality/bookmarks + weekly downloads |

```bash
curl -c cookies.txt -H "Content-Type: application/json" \
     -d '{"usernameOrEmail":"asha","password":"Member@123"}' \
     http://localhost:8080/api/auth/login
```

```json
{"message":"Logged in as asha","user":{"id":2,"username":"asha",
 "email":"asha@datashelf.local","role":"MEMBER","createdAt":"2026-08-13 00:33"}}
```

### 6.2 Datasets

| Method | Path | Auth | Notes |
|--------|------|------|-------|
| POST | `/api/datasets` | session | multipart: `file` + `title|description|category|tags|license|source`; 201 returns the dataset **with its profile** |
| GET | `/api/datasets` | - | `q, category, tag, minRating, minSizeMb, maxSizeMb, minQuality, maxQuality, sort, page, size` |
| GET | `/api/datasets/{id}` | - | approved, or owner/admin |
| PUT | `/api/datasets/{id}` | owner/admin | JSON metadata update, `tags` replaces all tags |
| DELETE | `/api/datasets/{id}` | owner/admin | 204; deletes rows and the stored file |
| GET | `/api/datasets/{id}/profile` | - | quality + one JSON object per column |
| GET | `/api/datasets/{id}/preview?rows=50` | - | `{columns, rows, shownRows, totalRows}` (max 100 rows) |
| GET | `/api/datasets/{id}/download` | - | streams the CSV, logs the download, sets `X-Checksum-Sha256` |
| GET | `/api/datasets/suggest?q=` | - | title autocomplete |
| GET | `/api/datasets/compare?a=&b=` | - | schema comparison of two approved datasets |

```bash
curl -b cookies.txt -F "file=@sample-datasets/student_marks.csv" \
     -F "title=Student Marks Practice" -F "category=Education" \
     -F "tags=students,csv" -F "license=CC BY 4.0" -F "source=Class register" \
     http://localhost:8080/api/datasets
```

```json
{"id":25,"title":"Student Marks Practice","owner":{"id":2,"username":"asha"},
 "category":{"name":"Education","id":2},"rowCount":24,"columnCount":7,
 "fileSize":926,"qualityScore":99,"status":"PENDING",
 "tags":["csv","students"],"originalFilename":"student_marks.csv",
 "checksumSha256":"0a9fb9b8...","qualityExplanation":
 "Completeness 98.2% -> 39.3/40; duplicate rows 0 of 24 (0.0%) -> 25.0/25; type consistency 99.4% -> 34.8/35; total 99.1 -> 99"}
```

Profile response (one column shown):

```json
{"datasetId":1,"rowCount":24,"columnCount":7,"qualityScore":99,
 "columns":[{"position":0,"name":"marks","detectedType":"INTEGER","typeConfidence":1.0,
   "nullCount":2,"nullPercentage":8.33,"uniqueCount":20,
   "min":"47","max":"93","mean":74.05,"median":77.0,"stddev":13.4,
   "histogram":[{"from":47.0,"to":51.6,"count":1}]}]}
```

### 6.3 Reviews, bookmarks, categories, tags

| Method | Path | Auth | Notes |
|--------|------|------|-------|
| GET | `/api/datasets/{id}/reviews` | - | page + `myReview` + `canReview` |
| POST | `/api/datasets/{id}/reviews` | session | 201; 409 if already reviewed; rating 1-5 |
| PUT | `/api/datasets/{id}/reviews` | session | 200; 404 if nothing to update |
| DELETE | `/api/datasets/{id}/reviews` | session | 204 |
| GET | `/api/bookmarks` | session | my favourites |
| POST | `/api/bookmarks` | session | `{"datasetId":3}`; idempotent |
| DELETE | `/api/bookmarks/{datasetId}` | session | 204 |
| GET | `/api/categories` | - | with approved dataset counts |
| POST / PUT / DELETE | `/api/categories[/{id}]` | admin | create/rename/delete |
| GET | `/api/tags` | - | with counts |
| GET | `/api/tags/suggest?q=` | - | tag autocomplete |
| DELETE | `/api/admin/tags/{id}` | admin | removes a tag (its links cascade) |

### 6.4 Admin

| Method | Path | Notes |
|--------|------|-------|
| GET | `/api/admin/moderation` | pending queue (paginated) |
| POST | `/api/admin/datasets/{id}/approve` | 409 if already approved |
| POST | `/api/admin/datasets/{id}/reject` | `{"reason":"..."}` required |
| DELETE | `/api/admin/reviews/{reviewId}` | remove abusive content, average recomputed |

### 6.5 Analytics (admin, JSON ready for Chart.js)

| Path | Series |
|------|--------|
| `/api/analytics` | everything below in one response |
| `/api/analytics/uploads` | uploads per ISO week |
| `/api/analytics/downloads` | downloads per category |
| `/api/analytics/top-datasets` | top 10 by downloads |
| `/api/analytics/quality-by-category` | average quality per category |
| `/api/analytics/contributors` | uploads + downloads per member |

### 6.6 API-key API (for scripts)

Sent as `X-API-Key: <key>`. 60 requests per minute per key, then `429` with `Retry-After`.

| Path | Notes |
|------|-------|
| `/api/v1/me` | key owner + limit |
| `/api/v1/datasets` | `q, category, tag, sort, page, size` |
| `/api/v1/datasets/{id}` | metadata |
| `/api/v1/datasets/{id}/preview?rows=20` | first rows as JSON |
| `/api/v1/datasets/{id}/download` | CSV, logged against the key |

```bash
curl -H "X-API-Key: ds_..." "http://localhost:8080/api/v1/datasets?sort=downloads&size=3"
```

### 6.7 Python (pandas) example

```python
import requests
import pandas as pd

BASE = "http://localhost:8080/api/v1"
KEY = "ds_your_personal_key"          # from the API key page
headers = {"X-API-Key": KEY}

listing = requests.get(f"{BASE}/datasets", headers=headers,
                       params={"q": "marks", "size": 5})
listing.raise_for_status()
datasets = listing.json()["content"]
print([d["title"] for d in datasets])

dataset_id = datasets[0]["id"]
response = requests.get(f"{BASE}/datasets/{dataset_id}/download", headers=headers)
response.raise_for_status()

with open("dataset.csv", "wb") as file:
    file.write(response.content)

df = pd.read_csv("dataset.csv")
print(df.shape)
print(df.head())
```

---

## 7. Status codes used

| Code | When |
|------|------|
| 200 | read, login, update |
| 201 | register, upload, first review, bookmark, category |
| 204 | logout, delete dataset/review/bookmark/category |
| 400 | invalid body, bad CSV rows, empty CSV, unknown category, invalid id |
| 401 | no session, wrong password, missing/invalid API key |
| 403 | not the owner, not an admin |
| 404 | unknown dataset/review/endpoint, pending dataset for an anonymous viewer |
| 405 | wrong HTTP method |
| 409 | duplicate username/email, second review, already approved/rejected |
| 413 | file over 10 MB (or request over 12 MB) |
| 415 | not a `.csv`, binary bytes, invalid UTF-8 |
| 429 | more than 60 API-key requests per minute |
| 500 | unexpected error (logged, generic message to the client) |

---

## 8. How the profiler works (short version)

1. **Parse + validate** with Commons CSV: UTF-8 only, no NUL byte, a header, at least one row,
   every row has the same number of columns, header names unique.
2. **Type detection** per column: BOOLEAN (`true/false/yes/no`), INTEGER, DECIMAL (needs a `.` or
   exponent), DATE (7 patterns), then CATEGORICAL when <= 50 distinct values and <= 50% distinct,
   else TEXT. A structured type needs **>= 80%** of values to match; that ratio becomes the column's
   `type_confidence`.
3. **Statistics**: min/max/mean/median/sample standard deviation (n-1) for numbers, top 5 values for
   categorical columns, 10 equal-width bins for numbers.
4. **Quality score**:
   `40 * completeness + 25 * (1 - duplicate rows ratio) + 35 * type consistency`, rounded, with an
   explanation string showing each part.
5. Full details and the viva explanation are in `docs/viva-questions.md`.

---

## 9. Security notes

- Passwords: BCrypt (cost 10); hashes never leave the DAO layer (`Views` builds the JSON by hand).
- Sessions: `HttpOnly` cookie, id rotated on login (`changeSessionId()`), role always read from the
  database.
- Uploads: extension + content checked; the file on disk is named `32 random hex chars + .csv`;
  the original name is display metadata only, and the last path segment is kept. Stored paths are
  re-checked with `Path.normalize()` + `startsWith(uploads/)` before any read.
- SQL: every value is a `?` parameter. `ORDER BY` comes from a fixed list, never from input.
- API keys: the header is required, the 60/min limit is per key, and `429` includes `Retry-After`.

---

## 10. Tests

```bash
mvn test
```

30 JUnit 5 tests, no database needed:

- `TypeDetectorTest` (10): integers, decimals, booleans, 0/1 stays integer, ISO dates, categorical vs
  text, 90% mixed column keeps INTEGER with 0.9 confidence, junk column, all-null column.
- `StatisticsTest` (6): mean, median (odd/even), **sample** standard deviation (2.1381 not 2.0),
  single value, 10-bin histogram totals, identical values in one bin.
- `DatasetProfilerTest` (6): clean file scores 100, missing cells lower completeness (95), duplicate
  rows lower uniqueness (90), numeric statistics + histogram, categorical top values, null %.
- `RatingsTest` (4): no reviews = 0, averages, rounding to 2 decimals, recalculation after deletion.
- `FileStorageServiceTest` (4): path traversal names keep only the last segment, control characters
  stripped, empty names fall back, long names are cut but keep `.csv`.

---

## 11. What was verified

- `mvn test`: 30/30 tests pass.
- The app was started against MySQL 8.0.46 and every endpoint was exercised with `curl`:
  login/logout/register, reviews (add/duplicate/update/delete/recompute), uploads, preview, profile,
  compare, bookmarks, admin approve/reject, category create/delete, analytics, API-key access and the
  rate limit (56 allowed, 14 rejected with `Retry-After`).
- Edge cases confirmed: empty CSV `400`, inconsistent columns `400`, binary renamed to `.csv` `415`,
  11 MB file `413`, `../../evil.csv` stored as `evil.csv` with a random on-disk name, second review
  `409`, missing/invalid API key `401`, unauthorised upload `401`, member on admin endpoint `403`,
  unknown path `404`, `PATCH` `405`.
- Database checks: 26 datasets with 178 column-profile rows (every dataset has profiles), the
  FULLTEXT index exists, no duplicate `(user_id, dataset_id)` review rows, and the
  `CHECK (rating BETWEEN 1 AND 5)` constraint rejects `rating = 6`.
- The web pages and assets return `200`; **the pages were not clicked through in a browser** - check
  the screenshots list below on your machine.

---

## 12. Screenshot checklist for the report

1. Login page (and the register tab)
2. Home page with hero, trending, newest, top rated
3. Browse page with filters filled and pagination
4. Dataset detail: quality ring + explanation
5. Dataset detail: column profile table with type badges and mini histograms
6. Dataset detail: preview table
7. Dataset detail: reviews with your own review and the edit button
8. Upload page after a successful profile (quality + column table)
9. My uploads: statistics cards and the downloads chart
10. My downloads list
11. Favourites page
12. Compare page with two similar datasets
13. API key page with curl + Python snippets
14. Admin moderation console (pending queue + categories)
15. Analytics dashboard (uploads per week, downloads per category, quality per category, top
    datasets, contributors)
16. A terminal screenshot of `mvn test` (30 tests) and one of the API-key `curl` call
