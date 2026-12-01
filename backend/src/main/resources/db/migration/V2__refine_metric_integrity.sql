-- ============================================================================
-- Project X — Database Migration: V2__refine_metric_integrity.sql
-- Phase 8.4: Metric Integrity & Schema Refinement
-- 1. Make contest is_rated nullable to support unrated / unspecified contests.
-- 2. Add migration_origin to daily_snapshots, activity_records, and contest_history
--    to cleanly decouple runtime data provenance (LIVE, IMPORTED) from migration
--    mechanisms (LEGACY_JSON_CACHE, REALTIME_SYNC, etc.).
-- 3. Enforce strictly one active account per platform using a deterministic
--    generated column and unique constraint (uk_platform_single_active).
-- Character Set: utf8mb4, Collation: utf8mb4_unicode_ci, Engine: InnoDB
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Refine contest_history is_rated nullability
-- ----------------------------------------------------------------------------
ALTER TABLE contest_history 
    MODIFY COLUMN is_rated BOOLEAN NULL DEFAULT NULL;

-- ----------------------------------------------------------------------------
-- 2. Decouple data origin from migration origin
-- ----------------------------------------------------------------------------
ALTER TABLE daily_snapshots 
    ADD COLUMN migration_origin VARCHAR(64) NULL DEFAULT NULL AFTER provenance;

ALTER TABLE activity_records 
    ADD COLUMN migration_origin VARCHAR(64) NULL DEFAULT NULL AFTER provenance;

ALTER TABLE contest_history 
    ADD COLUMN migration_origin VARCHAR(64) NULL DEFAULT NULL AFTER provenance;

-- ----------------------------------------------------------------------------
-- 3. Enforce at most one active profile per platform
-- A generated virtual column evaluates to platform when is_active is TRUE,
-- and NULL when is_active is FALSE. Because SQL unique constraints permit
-- multiple NULL entries, this cleanly permits any number of inactive historical
-- accounts while strictly prohibiting multiple active accounts for the same platform.
-- ----------------------------------------------------------------------------
ALTER TABLE platform_accounts 
    ADD COLUMN active_platform VARCHAR(32) GENERATED ALWAYS AS (
        CASE WHEN is_active = TRUE THEN platform ELSE NULL END
    ) VIRTUAL;

CREATE UNIQUE INDEX uk_platform_single_active ON platform_accounts (active_platform);
