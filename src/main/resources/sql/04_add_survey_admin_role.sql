-- ==============================================================================
-- UC-01: Widen app_user.role from legacy MySQL ENUM to VARCHAR(20)
-- Target DB: MySQL 8.0 / TiDB Cloud
-- Why: Databases initialized by Hibernate ddl-auto=update created role as
--      ENUM('COE_ADMIN','SUPER_ADMIN'), which rejects 'SURVEY_ADMIN'.
-- Safe to re-run (idempotent).
-- ==============================================================================

ALTER TABLE app_user
    MODIFY COLUMN role VARCHAR(20) NOT NULL;
