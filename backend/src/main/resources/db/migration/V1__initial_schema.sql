-- ============================================================================
-- Project X — Database Migration: V1__initial_schema.sql
-- Phase 8.3: Domain Tables for Multi-Platform Developer Dashboard
-- Platforms Supported: LEETCODE, GEEKSFORGEEKS, CODECHEF
-- Character Set: utf8mb4, Collation: utf8mb4_unicode_ci, Engine: InnoDB
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Table 1: platform_accounts
-- Tracks external developer profiles across LeetCode, GFG, and CodeChef.
-- Supports one active account per platform while preserving historical accounts.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS platform_accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    platform VARCHAR(32) NOT NULL,
    username VARCHAR(100) NOT NULL,
    display_name VARCHAR(150) NULL,
    profile_url VARCHAR(500) NULL,
    avatar_url VARCHAR(500) NULL,
    country VARCHAR(100) NULL,
    institution VARCHAR(255) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_platform_account_username UNIQUE (platform, username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_platform_accounts_active ON platform_accounts (platform, is_active);
CREATE INDEX idx_platform_accounts_username ON platform_accounts (username);

-- ----------------------------------------------------------------------------
-- Table 2: daily_snapshots
-- Captures daily performance metrics per platform account.
-- Enforces one snapshot per account per snapshot date (Asia/Kolkata boundary).
-- Observation timestamp is stored in UTC. Nullable metrics preserve unknown vs zero.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS daily_snapshots (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    snapshot_date DATE NOT NULL,
    total_solved INT NULL,
    easy_solved INT NULL,
    medium_solved INT NULL,
    hard_solved INT NULL,
    basic_solved INT NULL,
    school_solved INT NULL,
    coding_score INT NULL,
    monthly_score INT NULL,
    contest_rating DOUBLE NULL,
    highest_rating DOUBLE NULL,
    global_rank INT NULL,
    country_rank INT NULL,
    institute_rank INT NULL,
    stars VARCHAR(20) NULL,
    division VARCHAR(20) NULL,
    accepted_submissions INT NULL,
    total_submissions INT NULL,
    acceptance_rate DOUBLE NULL,
    current_streak INT NULL,
    max_streak INT NULL,
    total_active_days INT NULL,
    metric_coverage_start DATE NULL,
    metric_coverage_end DATE NULL,
    provenance VARCHAR(32) NOT NULL DEFAULT 'LIVE',
    observed_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_daily_snapshots_account FOREIGN KEY (account_id)
        REFERENCES platform_accounts (id) ON DELETE RESTRICT,
    CONSTRAINT uk_daily_snapshots_account_date UNIQUE (account_id, snapshot_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_daily_snapshots_date ON daily_snapshots (snapshot_date);
CREATE INDEX idx_daily_snapshots_account_observed ON daily_snapshots (account_id, observed_at);

-- ----------------------------------------------------------------------------
-- Table 3: activity_records
-- Daily activity event counts (submissions, accepted submissions, problems solved).
-- Enforces uniqueness across (account_id, activity_date, activity_type).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS activity_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    activity_date DATE NOT NULL,
    activity_count INT NOT NULL,
    activity_type VARCHAR(32) NOT NULL,
    source VARCHAR(50) NULL,
    provenance VARCHAR(32) NOT NULL DEFAULT 'LIVE',
    observed_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_activity_records_account FOREIGN KEY (account_id)
        REFERENCES platform_accounts (id) ON DELETE RESTRICT,
    CONSTRAINT uk_activity_account_date_type UNIQUE (account_id, activity_date, activity_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_activity_records_account_date ON activity_records (account_id, activity_date);
CREATE INDEX idx_activity_records_date ON activity_records (activity_date);

-- ----------------------------------------------------------------------------
-- Table 4: contest_history
-- Historical contest participation and ratings (LeetCode, CodeChef).
-- Stable platform contest identifier prevents duplicates per account.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS contest_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    contest_code VARCHAR(100) NOT NULL,
    contest_name VARCHAR(255) NOT NULL,
    contest_date DATE NULL,
    contest_timestamp TIMESTAMP NULL,
    contest_rank INT NULL,
    rating_before DOUBLE NULL,
    rating_after DOUBLE NULL,
    rating_change DOUBLE NULL,
    is_rated BOOLEAN NOT NULL DEFAULT TRUE,
    provenance VARCHAR(32) NOT NULL DEFAULT 'LIVE',
    observed_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_contest_history_account FOREIGN KEY (account_id)
        REFERENCES platform_accounts (id) ON DELETE RESTRICT,
    CONSTRAINT uk_contest_account_code UNIQUE (account_id, contest_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_contest_history_account_date ON contest_history (account_id, contest_date);
CREATE INDEX idx_contest_history_code ON contest_history (contest_code);

-- ----------------------------------------------------------------------------
-- Table 5: sync_logs
-- Audit log of synchronization attempts with external platform APIs.
-- Nullable account_id allows logging initial connection failures before account creation.
-- Never stores secrets, passwords, cookies, or authorization tokens.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sync_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NULL,
    platform VARCHAR(32) NOT NULL,
    sync_status VARCHAR(32) NOT NULL,
    provider_used VARCHAR(100) NULL,
    started_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP NOT NULL,
    duration_ms BIGINT NULL,
    error_message TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sync_logs_account FOREIGN KEY (account_id)
        REFERENCES platform_accounts (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_sync_logs_platform_status ON sync_logs (platform, sync_status);
CREATE INDEX idx_sync_logs_account_started ON sync_logs (account_id, started_at);
CREATE INDEX idx_sync_logs_started ON sync_logs (started_at);
