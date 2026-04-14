-- ============================================================
-- 04_audit_log_table.sql
-- Creates audit_log and saved_report tables
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

-- 1. Audit log table — tracks all user actions
CREATE TABLE IF NOT EXISTS audit_log (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id       VARCHAR(120) NOT NULL,
  action        VARCHAR(60) NOT NULL COMMENT 'LOGIN, LOGOUT, CREATE, UPDATE, DELETE, EXPORT, etc.',
  table_name    VARCHAR(60) COMMENT 'Table affected, if applicable',
  record_id     BIGINT COMMENT 'PK of the affected record, if applicable',
  description   TEXT,
  performed_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES user_account(user_id)
) DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_audit_user    ON audit_log(user_id);
CREATE INDEX idx_audit_action  ON audit_log(action);
CREATE INDEX idx_audit_time    ON audit_log(performed_at DESC);

-- 2. Saved report table — stores generated analytics reports
CREATE TABLE IF NOT EXISTS saved_report (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id       VARCHAR(120) NOT NULL,
  report_type   VARCHAR(60) NOT NULL COMMENT 'ADHERENCE, BMI_TREND, COST, etc.',
  title         VARCHAR(200) NOT NULL,
  parameters    JSON COMMENT 'Input parameters used to generate the report',
  result_data   JSON COMMENT 'Cached result data',
  generated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_report_user FOREIGN KEY (user_id) REFERENCES user_account(user_id)
) DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_report_user ON saved_report(user_id);
CREATE INDEX idx_report_type ON saved_report(report_type);

SELECT 'Script 04_audit_log_table.sql completed successfully' AS status;
