-- ==============================================================================
-- AUTH-BE-01: App User table (coe_id references external Master Data API)
-- Target DB: MySQL 8.0 / TiDB Cloud
-- ==============================================================================

CREATE TABLE IF NOT EXISTS app_user (
    user_id       BIGINT       NOT NULL AUTO_INCREMENT,
    name          VARCHAR(150) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NULL,
    role          VARCHAR(20)  NOT NULL,
    coe_id        BIGINT       NULL,
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_app_user_email UNIQUE (email)
);
