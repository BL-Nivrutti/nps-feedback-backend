-- ==============================================================================
-- LINK-BE-01: Learner Form Link & Minimal Wave Tables
-- Tables: survey_wave, wave_lab, survey_invitation, response, answer
-- Target DB: MySQL 8.0 / TiDB Cloud
-- Note: Master IDs (lab_id, learner_id) reference the external Master Data API
--       without local FK constraints.
-- ==============================================================================

CREATE TABLE IF NOT EXISTS survey_wave (
    wave_id     BIGINT       NOT NULL AUTO_INCREMENT,
    form_id     BIGINT       NOT NULL,
    wave_no     INT          NOT NULL,
    name        VARCHAR(200) NULL,
    start_at    TIMESTAMP    NOT NULL,
    end_at      TIMESTAMP    NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    started_by  BIGINT       NULL,
    started_at  TIMESTAMP    NULL,
    created_by  BIGINT       NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NULL,
    PRIMARY KEY (wave_id),
    CONSTRAINT uk_survey_wave_form_no UNIQUE (form_id, wave_no),
    CONSTRAINT fk_survey_wave_form FOREIGN KEY (form_id) REFERENCES survey_form (form_id),
    CONSTRAINT fk_survey_wave_started_by FOREIGN KEY (started_by) REFERENCES app_user (user_id),
    CONSTRAINT fk_survey_wave_created_by FOREIGN KEY (created_by) REFERENCES app_user (user_id),
    INDEX idx_survey_wave_form_status (form_id, status),
    INDEX idx_survey_wave_period (start_at, end_at)
);

CREATE TABLE IF NOT EXISTS wave_lab (
    wave_lab_id BIGINT      NOT NULL AUTO_INCREMENT,
    wave_id     BIGINT      NOT NULL,
    lab_id      BIGINT      NOT NULL,
    link_token  VARCHAR(64) NOT NULL,
    is_active   BOOLEAN     NOT NULL DEFAULT TRUE,
    disabled_at TIMESTAMP   NULL,
    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (wave_lab_id),
    CONSTRAINT uk_wave_lab_wave_lab UNIQUE (wave_id, lab_id),
    CONSTRAINT uk_wave_lab_token UNIQUE (link_token),
    CONSTRAINT fk_wave_lab_wave FOREIGN KEY (wave_id) REFERENCES survey_wave (wave_id) ON DELETE CASCADE,
    INDEX idx_wave_lab_lab (lab_id)
);

CREATE TABLE IF NOT EXISTS survey_invitation (
    invitation_id   BIGINT       NOT NULL AUTO_INCREMENT,
    wave_id         BIGINT       NOT NULL,
    lab_id          BIGINT       NOT NULL,
    learner_id      VARCHAR(64)  NOT NULL,
    learner_name    VARCHAR(200) NULL,
    learner_email   VARCHAR(255) NOT NULL,
    token           VARCHAR(64)  NOT NULL,
    token_hash      CHAR(64)     NOT NULL,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    disabled_at     TIMESTAMP    NULL,
    delivery_status VARCHAR(20)  NOT NULL DEFAULT 'NOT_SENT',
    sent_by         BIGINT       NULL,
    sent_at         TIMESTAMP    NULL,
    responded_at    TIMESTAMP    NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (invitation_id),
    CONSTRAINT uk_survey_invitation_wave_learner UNIQUE (wave_id, learner_id),
    CONSTRAINT uk_survey_invitation_token UNIQUE (token),
    CONSTRAINT uk_survey_invitation_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_survey_invitation_wave FOREIGN KEY (wave_id) REFERENCES survey_wave (wave_id) ON DELETE CASCADE,
    CONSTRAINT fk_survey_invitation_sent_by FOREIGN KEY (sent_by) REFERENCES app_user (user_id),
    INDEX idx_survey_invitation_wave_lab (wave_id, lab_id),
    INDEX idx_survey_invitation_wave_status (wave_id, delivery_status),
    INDEX idx_survey_invitation_learner (learner_id)
);

CREATE TABLE IF NOT EXISTS response (
    response_id   BIGINT       NOT NULL AUTO_INCREMENT,
    wave_id       BIGINT       NOT NULL,
    form_id       BIGINT       NOT NULL,
    lab_id        BIGINT       NOT NULL,
    learner_id    VARCHAR(64)  NULL,
    invitation_id BIGINT       NULL,
    wave_lab_id   BIGINT       NULL,
    email         VARCHAR(255) NULL,
    source_type   VARCHAR(20)  NOT NULL,
    submitted_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (response_id),
    CONSTRAINT uk_response_invitation UNIQUE (invitation_id),
    CONSTRAINT fk_response_wave FOREIGN KEY (wave_id) REFERENCES survey_wave (wave_id),
    CONSTRAINT fk_response_form FOREIGN KEY (form_id) REFERENCES survey_form (form_id),
    CONSTRAINT fk_response_invitation FOREIGN KEY (invitation_id) REFERENCES survey_invitation (invitation_id),
    CONSTRAINT fk_response_wave_lab FOREIGN KEY (wave_lab_id) REFERENCES wave_lab (wave_lab_id),
    INDEX idx_response_wave_lab (wave_id, lab_id),
    INDEX idx_response_form_wave (form_id, wave_id)
);

CREATE TABLE IF NOT EXISTS answer (
    answer_id        BIGINT       NOT NULL AUTO_INCREMENT,
    response_id      BIGINT       NOT NULL,
    form_question_id BIGINT       NOT NULL,
    row_option_id    BIGINT       NULL,
    option_id        BIGINT       NULL,
    numeric_value    DECIMAL(6,2) NULL,
    text_value       TEXT         NULL,
    PRIMARY KEY (answer_id),
    CONSTRAINT fk_answer_response FOREIGN KEY (response_id) REFERENCES response (response_id) ON DELETE CASCADE,
    CONSTRAINT fk_answer_form_question FOREIGN KEY (form_question_id) REFERENCES form_question (form_question_id),
    CONSTRAINT fk_answer_row_option FOREIGN KEY (row_option_id) REFERENCES question_option (option_id),
    CONSTRAINT fk_answer_option FOREIGN KEY (option_id) REFERENCES question_option (option_id),
    INDEX idx_answer_response_question (response_id, form_question_id),
    INDEX idx_answer_form_question (form_question_id)
);
