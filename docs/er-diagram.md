# Entity-Relationship diagram

```mermaid
erDiagram
    USERS ||--o| API_KEYS : "has one"
    USERS ||--o{ DATASETS : "uploads"
    USERS ||--o{ REVIEWS : "writes"
    USERS ||--o{ BOOKMARKS : "saves"
    USERS ||--o{ DOWNLOADS : "makes"
    API_KEYS ||--o{ DOWNLOADS : "authorises"
    CATEGORIES ||--o{ DATASETS : "groups"
    DATASETS ||--|| DATASET_FILES : "has one file record"
    DATASETS ||--o{ DATASET_COLUMNS : "has one profile row per column"
    DATASETS ||--o{ DATASET_TAGS : "is tagged with"
    TAGS ||--o{ DATASET_TAGS : "labels"
    DATASETS ||--o{ REVIEWS : "receives"
    DATASETS ||--o{ BOOKMARKS : "is saved in"
    DATASETS ||--o{ DOWNLOADS : "is downloaded in"

    USERS {
        bigint id PK
        varchar username UK "3-40 chars"
        varchar email UK
        varchar password_hash "BCrypt, cost 10"
        varchar role "MEMBER or ADMIN"
        datetime created_at
    }

    API_KEYS {
        bigint id PK
        bigint user_id FK
        varchar api_key UK "ds_ + 48 hex"
        datetime created_at
        datetime last_used_at
    }

    CATEGORIES {
        bigint id PK
        varchar name UK
        varchar description
    }

    TAGS {
        bigint id PK
        varchar name UK
    }

    DATASETS {
        bigint id PK
        bigint owner_id FK
        bigint category_id FK "nullable"
        varchar title
        text description
        varchar license
        varchar source
        int row_count
        int column_count
        varchar status "PENDING, APPROVED, REJECTED"
        varchar rejection_reason
        int quality_score "0-100"
        varchar quality_explanation
        int download_count
        decimal rating_avg
        int rating_count
        datetime created_at
        datetime updated_at
    }

    DATASET_FILES {
        bigint id PK
        bigint dataset_id FK "unique"
        varchar original_filename "display only"
        varchar stored_filename "32 random hex + .csv"
        varchar file_path "uploads/..."
        bigint file_size
        char checksum_sha256 "64 hex"
        datetime created_at
    }

    DATASET_COLUMNS {
        bigint id PK
        bigint dataset_id FK
        int position "unique per dataset"
        varchar column_name
        varchar detected_type "INTEGER DECIMAL BOOLEAN DATE CATEGORICAL TEXT"
        decimal type_confidence "0-100"
        int null_count
        decimal null_percentage
        int unique_count
        varchar min_value
        varchar max_value
        decimal mean_value
        decimal median_value
        decimal stddev_value
        text top_values "JSON: [{value, count}]"
        text histogram "JSON: [{from, to, count}]"
    }

    DATASET_TAGS {
        bigint dataset_id PK,FK
        bigint tag_id PK,FK
    }

    REVIEWS {
        bigint id PK
        bigint dataset_id FK
        bigint user_id FK
        tinyint rating "CHECK 1-5"
        varchar review_text
        datetime created_at
        datetime updated_at
    }

    BOOKMARKS {
        bigint id PK
        bigint user_id FK
        bigint dataset_id FK
        datetime created_at
    }

    DOWNLOADS {
        bigint id PK
        bigint dataset_id FK
        bigint user_id FK "nullable"
        bigint api_key_id FK "nullable"
        varchar client_ip
        datetime downloaded_at
    }
```

## Constraints worth pointing out in the viva

| Constraint | Why it exists |
|------------|---------------|
| `UNIQUE (user_id, dataset_id)` on `reviews` | one rating per member per dataset, enforced by MySQL, not by Java |
| `UNIQUE (dataset_id, position)` on `dataset_columns` | one profile row per column position |
| `UNIQUE (dataset_id)` on `dataset_files` | exactly one stored file per dataset |
| `UNIQUE (user_id, dataset_id)` on `bookmarks` | bookmarking twice is harmless (`INSERT IGNORE`) |
| `CHECK (rating BETWEEN 1 AND 5)` | the database also rejects a bad rating (verified: `rating = 6` fails) |
| `FULLTEXT (title, description)` | full-text search capability; the API uses `LIKE` for portable prefix/substring search |
| `ON DELETE CASCADE` | deleting a dataset removes its file record, profiles, tags, reviews, bookmarks and downloads |
| `ON DELETE SET NULL` on `datasets.category_id` | deleting a category keeps its datasets (they become uncategorised) |
