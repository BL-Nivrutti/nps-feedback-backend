-- ==============================================================================
-- LINK-BE-03 Migration (ONLY for existing DBs that already ran old 05_learner_form_link_tables.sql)
-- Note: Fresh DBs should run the updated 05_learner_form_link_tables.sql directly.
-- Target DB: MySQL 8.0 / TiDB Cloud
-- ==============================================================================

-- 1. Change learner_id from BIGINT to VARCHAR(64) to match MasterDataDto.LearnerDto
ALTER TABLE survey_invitation
    MODIFY COLUMN learner_id VARCHAR(64) NOT NULL;

ALTER TABLE response
    MODIFY COLUMN learner_id VARCHAR(64) NULL;

-- 2. Add token_hash column (SHA-256 hex) for UC-04 hash validation
--    Populate token_hash for any existing rows BEFORE applying NOT NULL + UNIQUE
ALTER TABLE survey_invitation
    ADD COLUMN token_hash CHAR(64) NULL AFTER token;

UPDATE survey_invitation
SET token_hash = LOWER(SHA2(token, 256))
WHERE token_hash IS NULL;

-- Split into separate ALTER TABLE statements for TiDB Cloud compatibility (avoids Error 8200)
ALTER TABLE survey_invitation
    MODIFY COLUMN token_hash CHAR(64) NOT NULL;

ALTER TABLE survey_invitation
    ADD CONSTRAINT uk_survey_invitation_token_hash UNIQUE (token_hash);

-- 3. Enforce one invitation per learner per wave (UC-03)
--    Add new indexes FIRST so fk_survey_invitation_wave keeps a supporting index on wave_id (avoids Error 1553)
--    (Clean up any pre-existing duplicate (wave_id, learner_id) rows before running if present)
ALTER TABLE survey_invitation
    ADD CONSTRAINT uk_survey_invitation_wave_learner UNIQUE (wave_id, learner_id);

ALTER TABLE survey_invitation
    ADD INDEX idx_survey_invitation_wave_lab (wave_id, lab_id);

ALTER TABLE survey_invitation
    DROP INDEX uk_survey_invitation_wave_lab_learner;
