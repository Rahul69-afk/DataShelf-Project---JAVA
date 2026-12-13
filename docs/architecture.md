# Architecture

## Layered view

```mermaid
flowchart TB
    subgraph Browser["Browser (HTML + CSS + vanilla JS)"]
        P1[index / login / browse / dataset]
        P2[upload / my-datasets / bookmarks]
        P3[compare / api-key / admin / analytics]
        CJ[Chart.js CDN]
    end

    subgraph Script["Scripts (Python, curl)"]
        S1[requests + pandas]
    end

    subgraph Web["Spring Boot web layer"]
        C1["@RestController<br/>Auth, Dataset, Review, Bookmark,<br/>Catalog, Analytics, Admin, ApiV1"]
        I1[ApiKeyInterceptor<br/>/api/v1/**]
        E1[GlobalExceptionHandler<br/>one JSON error shape]
        M1[multipart + static resources]
    end

    subgraph Service["Service layer"]
        SV1[AuthService / ApiKeyService / RateLimiter]
        SV2[DatasetService<br/>upload transaction]
        SV3[ReviewService / BookmarkService]
        SV4[CategoryService / TagService]
        SV5[AnalyticsService]
        SV6[FileStorageService<br/>random names, SHA-256]
    end

    subgraph Profiler["Profiler"]
        PR1[CsvParser<br/>validation]
        PR2[TypeDetector<br/>80% threshold]
        PR3[Statistics<br/>mean/median/stddev/histogram]
        PR4[DatasetProfiler<br/>quality score + explanation]
    end

    subgraph Dao["DAO layer (plain JDBC)"]
        D1[UserDao, ApiKeyDao, CategoryDao, TagDao]
        D2[DatasetDao, DatasetColumnDao]
        D3[ReviewDao, BookmarkDao, DownloadDao, AnalyticsDao]
        D4[Db: one connection per read,<br/>setAutoCommit(false) + commit/rollback per write]
    end

    subgraph Data["Storage"]
        DB[(MySQL 8)]
        FS[uploads/ folder<br/>+ sample-datasets/]
    end

    P1 -->|fetch JSON| C1
    P2 -->|fetch multipart| C1
    P3 -->|fetch JSON| C1
    CJ -.draws.- P3
    S1 -->|X-API-Key| I1
    I1 --> C1
    C1 --> E1
    C1 --> SV1
    C1 --> SV2
    C1 --> SV3
    C1 --> SV4
    C1 --> SV5
    SV2 --> PR1 --> PR2 --> PR3 --> PR4
    SV2 --> SV6
    SV6 --> FS
    SV1 --> D1
    SV2 --> D2
    SV2 --> D4
    SV3 --> D3
    SV5 --> D3
    D1 --> DB
    D2 --> DB
    D3 --> DB
    D4 --> DB
```

## Request path for one JSON call

`browser` -> `fetch()` -> `Tomcat` -> `@RestController` -> `service` -> `DAO` -> `PreparedStatement`
-> `MySQL` -> `ResultSet` -> `LinkedHashMap` (`Views`) -> Jackson -> JSON -> `fetch()` promise ->
DOM.

See `request-flow.md` for the step-by-step explanation.

## Why these choices

| Choice | Reason |
|--------|--------|
| Spring Boot instead of JAX-RS | JSON, multipart and static files work out of the box; one `mvn spring-boot:run` |
| Plain JDBC, no ORM | the project is about SQL: prepared statements, transactions, batch updates, GROUP BY, LIMIT/OFFSET |
| HikariCP | a small pool avoids opening a MySQL connection per request, with a 10 s timeout instead of hanging |
| Random on-disk names | an uploaded name can never choose the path that gets written |
| `Views` (hand-written JSON) | password hashes and full server paths can never leak into a response |
| Rate limiter in memory | simple and enough for one instance; a cluster would use Redis |
| `YEARWEEK()` for charts | the aggregation runs in MySQL; Java only maps rows to labels |
