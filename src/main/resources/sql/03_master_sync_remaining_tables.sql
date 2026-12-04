-- ==============================================================================
-- AUTH-BE-02: Remaining Master Data Tables (read-only mirror from existing API)
-- Target DB: MySQL 8.0 / TiDB Cloud
-- ==============================================================================

CREATE TABLE IF NOT EXISTS mentor (
    mentor_id BIGINT       NOT NULL,
    name      VARCHAR(150) NOT NULL,
    email     VARCHAR(255) NOT NULL,
    PRIMARY KEY (mentor_id)
);

CREATE TABLE IF NOT EXISTS learner (
    learner_id BIGINT       NOT NULL,
    name       VARCHAR(150) NOT NULL,
    email      VARCHAR(255) NOT NULL,
    PRIMARY KEY (learner_id)
);

CREATE TABLE IF NOT EXISTS lab_learner (
    lab_id     BIGINT NOT NULL,
    learner_id BIGINT NOT NULL,
    PRIMARY KEY (lab_id, learner_id),
    CONSTRAINT fk_lab_learner_lab FOREIGN KEY (lab_id) REFERENCES lab (lab_id),
    CONSTRAINT fk_lab_learner_learner FOREIGN KEY (learner_id) REFERENCES learner (learner_id)
);

ALTER TABLE lab
    ADD CONSTRAINT fk_lab_mentor FOREIGN KEY (mentor_id) REFERENCES mentor (mentor_id);
