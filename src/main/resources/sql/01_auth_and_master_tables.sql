-- ==============================================================================
-- AUTH-BE-01: Master Data (read-only) + App User tables
-- Target DB: MySQL 8.0 / TiDB Cloud
-- ==============================================================================

CREATE TABLE IF NOT EXISTS coe (
    coe_id     BIGINT       NOT NULL,
    code       VARCHAR(30)  NOT NULL,
    name       VARCHAR(150) NOT NULL,
    head_name  VARCHAR(150) NULL,
    head_email VARCHAR(255) NULL,
    PRIMARY KEY (coe_id),
    CONSTRAINT uk_coe_code UNIQUE (code)
);

CREATE TABLE IF NOT EXISTS lab_type (
    lab_type_id BIGINT       NOT NULL,
    name        VARCHAR(100) NOT NULL,
    PRIMARY KEY (lab_type_id),
    CONSTRAINT uk_lab_type_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS academic_year (
    academic_year_id BIGINT      NOT NULL,
    label            VARCHAR(20) NOT NULL,
    enrolment_year   SMALLINT    NULL,
    PRIMARY KEY (academic_year_id),
    CONSTRAINT uk_academic_year_label UNIQUE (label)
);

CREATE TABLE IF NOT EXISTS semester (
    semester_id BIGINT      NOT NULL,
    semester_no SMALLINT    NOT NULL,
    name        VARCHAR(50) NOT NULL,
    PRIMARY KEY (semester_id),
    CONSTRAINT uk_semester_no UNIQUE (semester_no)
);

CREATE TABLE IF NOT EXISTS lab (
    lab_id           BIGINT      NOT NULL,
    code             VARCHAR(30) NOT NULL,
    coe_id           BIGINT      NOT NULL,
    lab_type_id      BIGINT      NOT NULL,
    academic_year_id BIGINT      NOT NULL,
    mentor_id        BIGINT      NULL,
    PRIMARY KEY (lab_id),
    CONSTRAINT uk_lab_coe_code UNIQUE (coe_id, code),
    CONSTRAINT fk_lab_coe FOREIGN KEY (coe_id) REFERENCES coe (coe_id),
    CONSTRAINT fk_lab_lab_type FOREIGN KEY (lab_type_id) REFERENCES lab_type (lab_type_id),
    CONSTRAINT fk_lab_academic_year FOREIGN KEY (academic_year_id) REFERENCES academic_year (academic_year_id)
);

CREATE TABLE IF NOT EXISTS app_user (
    user_id       BIGINT       NOT NULL AUTO_INCREMENT,
    name          VARCHAR(150) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NULL,
    role          VARCHAR(20)  NOT NULL,
    coe_id        BIGINT       NULL,
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_app_user_email UNIQUE (email),
    CONSTRAINT fk_app_user_coe FOREIGN KEY (coe_id) REFERENCES coe (coe_id)
);
