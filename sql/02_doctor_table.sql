-- ============================================================
-- 02_doctor_table.sql
-- Creates doctor master table and links to prescription
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

-- 1. Create doctor master table
CREATE TABLE IF NOT EXISTS doctor (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  name              VARCHAR(200) NOT NULL,
  specialization    VARCHAR(200),
  clinic_hospital   VARCHAR(200),
  phone             VARCHAR(40),
  license_number    VARCHAR(80),
  is_active         BOOLEAN NOT NULL DEFAULT TRUE,
  created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_doctor_name ON doctor(name);

-- 2. Add doctor_id FK to prescription
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'prescription' AND COLUMN_NAME = 'doctor_id';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE prescription ADD COLUMN doctor_id BIGINT, ADD CONSTRAINT fk_prescription_doctor FOREIGN KEY (doctor_id) REFERENCES doctor(id)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3. Migrate existing doctor_name text into doctor table (de-duped)
--    Only runs if there are prescriptions with doctor_name set but no doctor_id
INSERT INTO doctor (name)
  SELECT DISTINCT doctor_name
    FROM prescription
   WHERE doctor_name IS NOT NULL
     AND doctor_name <> ''
     AND doctor_id IS NULL
     AND NOT EXISTS (SELECT 1 FROM doctor d WHERE d.name = prescription.doctor_name);

-- 4. Back-fill doctor_id from the newly inserted doctor records
UPDATE prescription p
  JOIN doctor d ON d.name = p.doctor_name
   SET p.doctor_id = d.id
 WHERE p.doctor_id IS NULL;

SELECT 'Script 02_doctor_table.sql completed successfully' AS status;
