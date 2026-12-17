-- ==============================================================================
-- FORM-BE-01: Survey Form, Form Question Mapping, and Lab Assignment Tables
-- Target DB: MySQL 8.0 / TiDB Cloud
-- Note: Master IDs (coe_id, lab_type_id, academic_year_id, semester_id, lab_id)
--       reference the external Master Data API without local FK constraints.
-- ==============================================================================

CREATE TABLE IF NOT EXISTS survey_form (
    form_id              BIGINT       NOT NULL AUTO_INCREMENT,
    name                 VARCHAR(200) NOT NULL,
    description          TEXT         NULL,
    coe_id               BIGINT       NOT NULL,
    lab_type_id          BIGINT       NOT NULL,
    academic_year_id     BIGINT       NOT NULL,
    semester_id          BIGINT       NOT NULL,
    version              INT          NOT NULL DEFAULT 1,
    status               VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    processing_spec_json JSON         NULL,
    created_by           BIGINT       NOT NULL,
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (form_id),
    CONSTRAINT uk_survey_form_scope_version UNIQUE (coe_id, lab_type_id, academic_year_id, semester_id, version),
    CONSTRAINT fk_survey_form_created_by FOREIGN KEY (created_by) REFERENCES app_user (user_id),
    INDEX idx_survey_form_coe_status (coe_id, status)
);

CREATE TABLE IF NOT EXISTS form_question (
    form_question_id        BIGINT       NOT NULL AUTO_INCREMENT,
    form_id                 BIGINT       NOT NULL,
    question_id             BIGINT       NOT NULL,
    parent_form_question_id BIGINT       NULL,
    sort_order              INT          NOT NULL,
    is_required             BOOLEAN      NOT NULL DEFAULT TRUE,
    reworded_text           TEXT         NULL,
    PRIMARY KEY (form_question_id),
    CONSTRAINT fk_form_question_form FOREIGN KEY (form_id) REFERENCES survey_form (form_id) ON DELETE CASCADE,
    CONSTRAINT fk_form_question_question FOREIGN KEY (question_id) REFERENCES question (question_id),
    INDEX idx_form_question_form_order (form_id, sort_order),
    INDEX idx_form_question_question (question_id)
);

CREATE TABLE IF NOT EXISTS survey_assignment (
    form_id     BIGINT    NOT NULL,
    lab_id      BIGINT    NOT NULL,
    assigned_by BIGINT    NOT NULL,
    assigned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (form_id, lab_id),
    CONSTRAINT fk_survey_assignment_form FOREIGN KEY (form_id) REFERENCES survey_form (form_id) ON DELETE CASCADE,
    CONSTRAINT fk_survey_assignment_user FOREIGN KEY (assigned_by) REFERENCES app_user (user_id),
    INDEX idx_survey_assignment_lab (lab_id)
);
