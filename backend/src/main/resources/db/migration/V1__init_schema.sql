CREATE TABLE users (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    username       VARCHAR(50)  NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    role           VARCHAR(20)  NOT NULL,
    enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    -- Dinaikkan saat logout: semua token lama milik user langsung tidak berlaku
    token_version  INT          NOT NULL DEFAULT 0,
    created_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'USER'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE assets (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL,
    asset_code  VARCHAR(30)  NOT NULL,
    category    VARCHAR(20)  NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_assets_code UNIQUE (asset_code),
    CONSTRAINT ck_assets_category CHECK (category IN ('LAPTOP', 'PROJECTOR', 'CAMERA', 'MONITOR', 'AUDIO', 'OTHER')),
    CONSTRAINT ck_assets_status CHECK (status IN ('AVAILABLE', 'MAINTENANCE', 'RETIRED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE loans (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    asset_id     BIGINT       NOT NULL,
    borrower_id  BIGINT       NOT NULL,
    start_date   DATE         NOT NULL,
    end_date     DATE         NOT NULL,
    purpose      VARCHAR(500) NOT NULL,
    status       VARCHAR(20)  NOT NULL,
    admin_note   VARCHAR(500) NULL,
    decided_by   BIGINT       NULL,
    decided_at   DATETIME(6)  NULL,
    returned_at  DATETIME(6)  NULL,
    created_at   DATETIME(6)  NOT NULL,
    version      BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_loans_asset FOREIGN KEY (asset_id) REFERENCES assets (id),
    CONSTRAINT fk_loans_borrower FOREIGN KEY (borrower_id) REFERENCES users (id),
    CONSTRAINT fk_loans_decided_by FOREIGN KEY (decided_by) REFERENCES users (id),
    -- Aturan bisnis juga dijaga di level database
    CONSTRAINT ck_loans_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_loans_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'RETURNED')),
    INDEX idx_loans_asset_status_dates (asset_id, status, start_date, end_date),
    INDEX idx_loans_borrower_created (borrower_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
