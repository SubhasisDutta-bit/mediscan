-- ============================================================
-- 05_missing_columns.sql
-- Adds missing columns to existing tables and creates new tables
-- Uses safe IF NOT EXISTS pattern throughout
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

-- ─── user_member: target_weight_kg ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_member' AND COLUMN_NAME = 'target_weight_kg';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE user_member ADD COLUMN target_weight_kg DECIMAL(5,2)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── user_member: avatar_color ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_member' AND COLUMN_NAME = 'avatar_color';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE user_member ADD COLUMN avatar_color VARCHAR(20) DEFAULT \'#4A90D9\'',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── health_issue: severity ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'health_issue' AND COLUMN_NAME = 'severity';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE health_issue ADD COLUMN severity VARCHAR(20) DEFAULT \'MODERATE\' COMMENT \'MILD, MODERATE, SEVERE, CRITICAL\'',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── medication: total_quantity ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication' AND COLUMN_NAME = 'total_quantity';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication ADD COLUMN total_quantity INT',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── medication: remaining_quantity ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication' AND COLUMN_NAME = 'remaining_quantity';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication ADD COLUMN remaining_quantity INT',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── medication: day_mask ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication' AND COLUMN_NAME = 'day_mask';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication ADD COLUMN day_mask VARCHAR(20) DEFAULT \'1111111\' COMMENT \'7 chars for Mon-Sun, 1=active 0=off\'',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── medication: price_per_unit (safe re-add — may already exist from earlier migration) ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication' AND COLUMN_NAME = 'price_per_unit';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication ADD COLUMN price_per_unit DECIMAL(10,2)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── medication_intake_log: skipped ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication_intake_log' AND COLUMN_NAME = 'skipped';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication_intake_log ADD COLUMN skipped BOOLEAN NOT NULL DEFAULT FALSE',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── medication_intake_log: skip_reason ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication_intake_log' AND COLUMN_NAME = 'skip_reason';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication_intake_log ADD COLUMN skip_reason VARCHAR(200)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── medication_intake_log: logged_by ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication_intake_log' AND COLUMN_NAME = 'logged_by';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication_intake_log ADD COLUMN logged_by VARCHAR(120)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── prescription: status ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'prescription' AND COLUMN_NAME = 'status';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE prescription ADD COLUMN status VARCHAR(20) DEFAULT \'ACTIVE\' COMMENT \'ACTIVE, COMPLETED, CANCELLED\'',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── prescription: health_issue_id ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'prescription' AND COLUMN_NAME = 'health_issue_id';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE prescription ADD COLUMN health_issue_id BIGINT, ADD CONSTRAINT fk_prescription_health_issue FOREIGN KEY (health_issue_id) REFERENCES health_issue(id)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── New table: prescription_status_history ───
CREATE TABLE IF NOT EXISTS prescription_status_history (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  prescription_id BIGINT NOT NULL,
  old_status      VARCHAR(20),
  new_status      VARCHAR(20) NOT NULL,
  changed_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  changed_by      VARCHAR(120),
  CONSTRAINT fk_psh_prescription FOREIGN KEY (prescription_id) REFERENCES prescription(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

-- ─── New table: prescription_tag ───
CREATE TABLE IF NOT EXISTS prescription_tag (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  prescription_id BIGINT NOT NULL,
  tag             VARCHAR(60) NOT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_prescription_tag (prescription_id, tag),
  CONSTRAINT fk_pt_prescription FOREIGN KEY (prescription_id) REFERENCES prescription(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

-- ─── New table: password_reset_token ───
CREATE TABLE IF NOT EXISTS password_reset_token (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     VARCHAR(120) NOT NULL,
  token       VARCHAR(255) NOT NULL UNIQUE,
  expires_at  DATETIME NOT NULL,
  used        BOOLEAN NOT NULL DEFAULT FALSE,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES user_account(user_id)
) DEFAULT CHARSET=utf8mb4;

SELECT 'Script 05_missing_columns.sql completed successfully' AS status;
