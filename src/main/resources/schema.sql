-- =====================================================================
--  DataShelf - MySQL 8 schema
--  Run with:  mysql -u root -p < schema.sql
--  or simply start the app: DatabaseInitializer applies this file on boot.
-- =====================================================================

CREATE TABLE IF NOT EXISTS users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(40)  NOT NULL,
    email         VARCHAR(120) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(10)  NOT NULL DEFAULT 'MEMBER',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_username (username),
    UNIQUE KEY uq_users_email (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- One personal API key per member (X-API-Key for scripts).
CREATE TABLE IF NOT EXISTS api_keys (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    user_id      BIGINT      NOT NULL,
    api_key      VARCHAR(64) NOT NULL,
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at DATETIME    NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_api_keys_key (api_key),
    KEY idx_api_keys_user (user_id),
    CONSTRAINT fk_api_keys_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS categories (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(60)  NOT NULL,
    description VARCHAR(255) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_categories_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS tags (
    id   BIGINT      NOT NULL AUTO_INCREMENT,
    name VARCHAR(40) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_tags_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Dataset metadata (search + sorting columns are indexed; title/description are FULLTEXT).
CREATE TABLE IF NOT EXISTS datasets (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    owner_id            BIGINT       NOT NULL,
    category_id         BIGINT       NULL,
    title               VARCHAR(150) NOT NULL,
    description         TEXT         NULL,
    license             VARCHAR(60)  NULL,
    source              VARCHAR(120) NULL,
    row_count           INT          NOT NULL DEFAULT 0,
    column_count        INT          NOT NULL DEFAULT 0,
    status              VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    rejection_reason    VARCHAR(255) NULL,
    quality_score       INT          NOT NULL DEFAULT 0,
    quality_explanation VARCHAR(500) NULL,
    download_count      INT          NOT NULL DEFAULT 0,
    rating_avg          DECIMAL(3,2) NOT NULL DEFAULT 0,
    rating_count        INT          NOT NULL DEFAULT 0,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_datasets_status (status),
    KEY idx_datasets_category (category_id),
    KEY idx_datasets_quality (quality_score),
    KEY idx_datasets_downloads (download_count),
    KEY idx_datasets_rating (rating_avg),
    KEY idx_datasets_created (created_at),
    KEY idx_datasets_owner (owner_id),
    FULLTEXT KEY ft_datasets_title_description (title, description),
    CONSTRAINT fk_datasets_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_datasets_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- The stored file record: random name, path, size and SHA-256 checksum.
CREATE TABLE IF NOT EXISTS dataset_files (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    dataset_id        BIGINT       NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename   VARCHAR(80)  NOT NULL,
    file_path         VARCHAR(400) NOT NULL,
    file_size         BIGINT       NOT NULL,
    checksum_sha256   CHAR(64)     NOT NULL,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_dataset_files_dataset (dataset_id),
    CONSTRAINT fk_dataset_files_dataset FOREIGN KEY (dataset_id) REFERENCES datasets (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS dataset_tags (
    dataset_id BIGINT NOT NULL,
    tag_id     BIGINT NOT NULL,
    PRIMARY KEY (dataset_id, tag_id),
    KEY idx_dataset_tags_tag (tag_id),
    CONSTRAINT fk_dataset_tags_dataset FOREIGN KEY (dataset_id) REFERENCES datasets (id) ON DELETE CASCADE,
    CONSTRAINT fk_dataset_tags_tag FOREIGN KEY (tag_id) REFERENCES tags (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- One profile row per column, written with addBatch/executeBatch.
CREATE TABLE IF NOT EXISTS dataset_columns (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    dataset_id      BIGINT        NOT NULL,
    position        INT           NOT NULL,
    column_name     VARCHAR(120)  NOT NULL,
    detected_type   VARCHAR(20)   NOT NULL,
    type_confidence DECIMAL(5,2)  NOT NULL,
    null_count      INT           NOT NULL,
    null_percentage DECIMAL(5,2)  NOT NULL,
    unique_count    INT           NOT NULL,
    min_value       VARCHAR(120)  NULL,
    max_value       VARCHAR(120)  NULL,
    mean_value      DECIMAL(20,6) NULL,
    median_value    DECIMAL(20,6) NULL,
    stddev_value    DECIMAL(20,6) NULL,
    top_values      TEXT          NULL,
    histogram       TEXT          NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_dataset_columns_position (dataset_id, position),
    CONSTRAINT fk_dataset_columns_dataset FOREIGN KEY (dataset_id) REFERENCES datasets (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- One rating per member per dataset (the unique key enforces it in the database).
CREATE TABLE IF NOT EXISTS reviews (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    dataset_id  BIGINT        NOT NULL,
    user_id     BIGINT        NOT NULL,
    rating      TINYINT       NOT NULL,
    review_text VARCHAR(1000) NULL,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_reviews_user_dataset (user_id, dataset_id),
    KEY idx_reviews_dataset (dataset_id),
    CONSTRAINT fk_reviews_dataset FOREIGN KEY (dataset_id) REFERENCES datasets (id) ON DELETE CASCADE,
    CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS bookmarks (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    user_id    BIGINT   NOT NULL,
    dataset_id BIGINT   NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_bookmarks_user_dataset (user_id, dataset_id),
    KEY idx_bookmarks_user (user_id),
    CONSTRAINT fk_bookmarks_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_bookmarks_dataset FOREIGN KEY (dataset_id) REFERENCES datasets (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS downloads (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    dataset_id    BIGINT      NOT NULL,
    user_id       BIGINT      NULL,
    api_key_id    BIGINT      NULL,
    client_ip     VARCHAR(60) NULL,
    downloaded_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_downloads_dataset (dataset_id),
    KEY idx_downloads_time (downloaded_at),
    KEY idx_downloads_user (user_id),
    CONSTRAINT fk_downloads_dataset FOREIGN KEY (dataset_id) REFERENCES datasets (id) ON DELETE CASCADE,
    CONSTRAINT fk_downloads_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_downloads_api_key FOREIGN KEY (api_key_id) REFERENCES api_keys (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
