-- Migration: add current_address_id and avatar fields to user_profile if missing

ALTER TABLE user_profile
  ADD COLUMN IF NOT EXISTS current_address_id BIGINT;

ALTER TABLE user_profile
  ADD COLUMN IF NOT EXISTS avatar_image LONGBLOB;

ALTER TABLE user_profile
  ADD COLUMN IF NOT EXISTS avatar_mime VARCHAR(100);

ALTER TABLE user_profile
  ADD COLUMN IF NOT EXISTS avatar_size INT;

-- Optionally add a foreign key to address (only if address table exists and key not present)
-- MySQL doesn't support IF NOT EXISTS for adding foreign keys; attempt and ignore failure.
SET @s = (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS tc WHERE tc.TABLE_SCHEMA = DATABASE() AND tc.TABLE_NAME = 'user_profile' AND tc.CONSTRAINT_NAME = 'fk_user_profile_address');
-- If fk not present, try to add it (may fail if address table missing or different column name)
ALTER TABLE user_profile
  ADD CONSTRAINT fk_user_profile_address FOREIGN KEY (current_address_id) REFERENCES address(address_id) ON DELETE SET NULL;
