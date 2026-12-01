-- ============================================================================
-- Project X — Database Migration: V3__sync_log_and_persistence_refinements.sql
-- Phase 8.5: Continuous Persistence & Sync Log Audit Refinements
-- 1. Add event_type (LIVE_SYNC, MANUAL_IMPORT, MIGRATION) to clearly distinguish
--    migration audit entries from realtime synchronization events.
-- 2. Add message column to store informational summary details on successful runs,
--    ensuring error_message remains strictly NULL on success.
-- 3. Migrate historical audit rows to set message = error_message, error_message = NULL,
--    and event_type = 'MIGRATION'.
-- Character Set: utf8mb4, Collation: utf8mb4_unicode_ci, Engine: InnoDB
-- ============================================================================

ALTER TABLE sync_logs 
    ADD COLUMN event_type VARCHAR(32) NOT NULL DEFAULT 'LIVE_SYNC' AFTER sync_status;

ALTER TABLE sync_logs 
    ADD COLUMN message TEXT NULL AFTER error_message;

CREATE INDEX idx_sync_logs_event_type ON sync_logs (event_type);

-- Clean up historical migration audit logs
UPDATE sync_logs 
SET message = error_message, error_message = NULL 
WHERE sync_status = 'SUCCESS' AND error_message IS NOT NULL;

UPDATE sync_logs 
SET event_type = 'MIGRATION' 
WHERE provider_used = 'LEGACY_JSON_MIGRATION';
