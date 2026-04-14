-- Safe migration: add user_profile columns only if they do not already exist
-- This uses dynamic SQL to avoid errors on MySQL versions without IF NOT EXISTS for ALTER

-- Add `current_address_id` if missing
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_profile' AND COLUMN_NAME = 'current_address_id';
SET @sql = IF(@col_exists = 0, 'ALTER TABLE user_profile ADD COLUMN current_address_id BIGINT', 'SELECT "ok_current_address"');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Add `avatar_image` if missing
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_profile' AND COLUMN_NAME = 'avatar_image';
SET @sql = IF(@col_exists = 0, 'ALTER TABLE user_profile ADD COLUMN avatar_image LONGBLOB', 'SELECT "ok_avatar_image"');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Add `avatar_mime` if missing
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_profile' AND COLUMN_NAME = 'avatar_mime';
SET @sql = IF(@col_exists = 0, 'ALTER TABLE user_profile ADD COLUMN avatar_mime VARCHAR(100)', 'SELECT "ok_avatar_mime"');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Add `avatar_size` if missing
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_profile' AND COLUMN_NAME = 'avatar_size';
SET @sql = IF(@col_exists = 0, 'ALTER TABLE user_profile ADD COLUMN avatar_size INT', 'SELECT "ok_avatar_size"');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Note: this script intentionally does not add the foreign key constraint to avoid failures
-- when the `address` table or matching types are not present. Add FK separately if desired.
