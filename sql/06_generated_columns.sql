-- ============================================================
-- 06_generated_columns.sql
-- Adds computed/generated columns to existing tables
-- NOTE: MySQL does not allow non-deterministic functions (NOW, CURDATE)
--   in generated columns, so date-dependent columns are handled as
--   regular columns computed at the application/view level.
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

-- ─── bmi_record: bmi_category (STORED generated column — deterministic) ───
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'bmi_record' AND COLUMN_NAME = 'bmi_category';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE bmi_record ADD COLUMN bmi_category VARCHAR(20) GENERATED ALWAYS AS (
    CASE
      WHEN bmi < 18.5 THEN ''Underweight''
      WHEN bmi < 25.0 THEN ''Normal''
      WHEN bmi < 30.0 THEN ''Overweight''
      ELSE ''Obese''
    END
  ) STORED',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── prescription_medicine: total_cost (STORED generated column — deterministic) ───
-- total_cost = price_per_unit * duration_days (if both non-null)
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'prescription_medicine' AND COLUMN_NAME = 'total_cost';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE prescription_medicine ADD COLUMN total_cost DECIMAL(12,2) GENERATED ALWAYS AS (price_per_unit * duration_days) STORED',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ─── NOTE: The following columns use CURDATE()/NOW() and CANNOT be generated columns in MySQL.
-- They are instead computed at query time (in views or DAO code):
--   health_issue.duration_days   → DATEDIFF(COALESCE(resolved_at, NOW()), occurred_at)
--   medication.days_remaining    → DATEDIFF(end_date, CURDATE())
--   medication.is_active_today   → CURDATE() >= start_date AND (end_date IS NULL OR CURDATE() <= end_date)
-- These are available via the member_health_summary and member_bmi_stats views.
-- DAO code should compute them inline using SQL expressions.

SELECT 'Script 06_generated_columns.sql completed successfully' AS status;
