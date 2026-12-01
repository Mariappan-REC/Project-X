-- ============================================================================
-- Project X — Dedicated MySQL Database and User Provisioning Script
-- Initial Database Setup
--
-- Execution Instructions:
-- 1. Open MySQL Workbench (or run via mysql command-line client as root).
-- 2. Open this script file or copy its contents into a query tab.
-- 3. Replace 'your_mysql_username' and 'YOUR_SECURE_PASSWORD_HERE' with your
--    desired local database credentials.
--    NOTE: Do NOT commit real credentials to version control.
-- 4. Execute the script.
-- ============================================================================

-- 1. Create dedicated database with full UTF-8 Unicode support (utf8mb4)
CREATE DATABASE IF NOT EXISTS projectx_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- 2. Create application user restricted to localhost connection
CREATE USER IF NOT EXISTS 'your_mysql_username'@'localhost'
    IDENTIFIED BY 'YOUR_SECURE_PASSWORD_HERE';

-- 3. Update password in case user already existed
ALTER USER 'your_mysql_username'@'localhost'
    IDENTIFIED BY 'YOUR_SECURE_PASSWORD_HERE';

-- 4. Grant all privileges on projectx_db ONLY to the dedicated application user
GRANT ALL PRIVILEGES ON projectx_db.* TO 'your_mysql_username'@'localhost';

-- 5. Reload privileges
FLUSH PRIVILEGES;

-- ============================================================================
-- Verification Queries (Optional):
-- SHOW DATABASES LIKE 'projectx_db';
-- SELECT user, host FROM mysql.user WHERE user = 'your_mysql_username';
-- SHOW GRANTS FOR 'your_mysql_username'@'localhost';
-- ============================================================================
