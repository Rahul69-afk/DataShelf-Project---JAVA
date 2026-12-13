# Sequence diagrams

## 1. Upload and profile a dataset (one JDBC transaction)

```mermaid
sequenceDiagram
    autonumber
    actor M as Member (browser)
    participant JS as upload page (fetch)
    participant C as DatasetController
    participant S as DatasetService
    participant FS as FileStorageService
    participant PR as DatasetProfiler
    participant DB as Db (JDBC transaction)
    participant MY as MySQL

    M->>JS: drop marks.csv + title, category, tags
    JS->>C: POST /api/datasets (multipart)
    C->>C: SessionAuth.requireUser() -> 401 if no session
    C->>S: create(file, metadata, owner)
    S->>FS: store(file)
    FS->>FS: size <= 10 MB? extension .csv? (else 413 / 415)
    FS->>FS: copy as <32 random hex>.csv, SHA-256
    FS-->>S: StoredFile(name, path, size, checksum)
    S->>PR: parse + profile (uploads/xxxx.csv)
    PR->>PR: UTF-8, NUL byte, header, row width, duplicates
    alt invalid CSV
        PR-->>S: ValidationException
        S->>FS: delete the copied file
        S-->>C: 400 (or 415 for binary)
    else valid CSV
        PR-->>S: DatasetProfile(columns, quality, explanation)
        S->>DB: inTransaction(...)
        DB->>MY: setAutoCommit(false)
        DB->>MY: INSERT datasets (metadata, status PENDING)
        DB->>MY: INSERT dataset_files (random name, SHA-256)
        DB->>MY: INSERT dataset_columns -- addBatch / executeBatch
        DB->>MY: INSERT tags + dataset_tags
        alt every insert succeeded
            DB->>MY: commit
            DB-->>S: new dataset id
            S->>MY: SELECT dataset (joined) 
            S-->>C: JSON dataset + profile
            C-->>JS: 201 Created
        else any insert failed
            DB->>MY: rollback
            S->>FS: delete the copied file
            S-->>C: 500 DATABASE_ERROR
            C-->>JS: JSON error
        end
    end
```

## 2. API-key download with rate limiting

```mermaid
sequenceDiagram
    autonumber
    participant PY as Python script
    participant I as ApiKeyInterceptor
    participant K as ApiKeyService
    participant R as RateLimiter
    participant C as ApiV1Controller
    participant S as DatasetService
    participant DB as MySQL

    PY->>I: GET /api/v1/datasets/3/download<br/>X-API-Key: ds_...
    I->>K: authenticate(header)
    alt header missing
        K-->>PY: 401 UNAUTHORIZED
    else header present
        K->>DB: SELECT api_keys WHERE api_key = ?
        alt key unknown
            K-->>PY: 401 UNAUTHORIZED
        else key valid
            K->>DB: UPDATE api_keys SET last_used_at = NOW()
            K-->>I: ApiKeyContext(key, owner)
            I->>R: check(key.id)
            alt window >= 60 requests in the last 60 s
                R-->>PY: 429 + Retry-After: 53
            else allowed
                R-->>I: ok (timestamp recorded)
                I->>C: preHandle = true, attribute set
                C->>S: prepareDownload(id, owner, keyId, ip)
                S->>DB: inTransaction: verify APPROVED,<br/>INSERT downloads,<br/>UPDATE datasets download_count + 1
                DB-->>S: dataset + file path
                S->>S: resolve path, must stay inside uploads/
                S-->>C: DownloadTicket
                C-->>PY: 200 text/csv + Content-Disposition + X-Checksum-Sha256
            end
        end
    end
```

## 3. First review and average recomputation

```mermaid
sequenceDiagram
    autonumber
    actor M as Member
    participant C as ReviewController
    participant S as ReviewService
    participant R as ReviewDao
    participant D as DatasetDao
    participant MY as MySQL

    M->>C: POST /api/datasets/2/reviews {"rating":5,"review":"..."}
    C->>C: requireUser()
    C->>S: add(datasetId, user, rating, text)
    S->>S: rating must be 1-5, text <= 1000 chars
    S->>MY: SELECT dataset -> must be APPROVED
    S->>MY: inTransaction
    S->>R: findByUserAndDataset -> exists? 409
    S->>R: INSERT reviews
    S->>R: SELECT rating FROM reviews WHERE dataset_id = ?
    S->>S: Ratings.average + round2
    S->>D: UPDATE datasets SET rating_avg = ?, rating_count = ?
    S->>MY: commit
    S-->>C: Review
    C-->>M: 201 Created
```
