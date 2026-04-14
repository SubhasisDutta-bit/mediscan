-- MySQL-compatible version of CreateTables.sql
-- Use this to create a fresh MySQL database for the application

CREATE TABLE user_account (
  user_id        VARCHAR(120) PRIMARY KEY,
  password_hash  TEXT NOT NULL,
  role           VARCHAR(30),
  is_active      BOOLEAN NOT NULL,
  last_login_at  DATETIME,
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_user_account_userid_ci ON user_account (user_id);

CREATE TABLE address (
  address_id   BIGINT AUTO_INCREMENT PRIMARY KEY,
  street1      VARCHAR(200) NOT NULL,
  street2      VARCHAR(200),
  city         VARCHAR(100) NOT NULL,
  state        VARCHAR(100) NOT NULL,
  country      VARCHAR(100) NOT NULL DEFAULT 'India',
  pincode      VARCHAR(12)  NOT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE user_profile (
  user_id        VARCHAR(120) PRIMARY KEY,
  first_name     VARCHAR(60) NOT NULL,
  last_name      VARCHAR(60) NOT NULL,
  preferred_name VARCHAR(60),
  phone_number   VARCHAR(20),
  current_address_id BIGINT,
  avatar_image   LONGBLOB,
  avatar_mime    VARCHAR(100),
  avatar_size    INT,
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_profile_user FOREIGN KEY (user_id) REFERENCES user_account(user_id)
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_member (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id       VARCHAR(120),
  full_name     VARCHAR(200) NOT NULL,
  relationship  VARCHAR(60) NOT NULL,
  date_of_birth DATE,
  sex           VARCHAR(16),
  phone         VARCHAR(40),
  notes         TEXT,
  is_active     BOOLEAN NOT NULL DEFAULT TRUE,
  is_primary    BOOLEAN NOT NULL DEFAULT FALSE,
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_member_user FOREIGN KEY (user_id) REFERENCES user_account(user_id)
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS member_avatar (
  member_id     BIGINT PRIMARY KEY,
  mime_type     TEXT NOT NULL,
  avatar_bytes  LONGBLOB NOT NULL,
  width_px      INT  NOT NULL,
  height_px     INT  NOT NULL,
  checksum_sha1 TEXT,
  updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_member_avatar_member FOREIGN KEY (member_id) REFERENCES user_member(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

-- Note: MySQL CHECK constraints may be parsed but are enforced only on recent versions; keep application-side validation as primary enforcement.

CREATE TABLE IF NOT EXISTS health_issue (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  member_id    BIGINT NOT NULL,
  name         VARCHAR(200) NOT NULL,
  description  TEXT,
  occurred_at  DATETIME NOT NULL,
  resolved_at  DATETIME,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_health_issue_member FOREIGN KEY (member_id) REFERENCES user_member(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS medication (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  member_id     BIGINT NOT NULL,
  name          VARCHAR(200) NOT NULL,
  strength      VARCHAR(100),
  form          VARCHAR(50),
  route         VARCHAR(50),
  dose          VARCHAR(100),
  instructions  TEXT,
  is_prn        BOOLEAN NOT NULL DEFAULT FALSE,
  start_date    DATE NOT NULL,
  end_date      DATE,
  health_issue_id BIGINT,
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_medication_member FOREIGN KEY (member_id) REFERENCES user_member(id) ON DELETE CASCADE,
  CONSTRAINT fk_medication_healthissue FOREIGN KEY (health_issue_id) REFERENCES health_issue(id)
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS medication_dose_time (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  medication_id  BIGINT NOT NULL,
  time_of_day    TIME   NOT NULL,
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT uq_med_time UNIQUE (medication_id, time_of_day),
  CONSTRAINT fk_mdt_med FOREIGN KEY (medication_id) REFERENCES medication(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS medication_intake_log (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  medication_id BIGINT NOT NULL,
  taken_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  amount        VARCHAR(100),
  notes         TEXT,
  CONSTRAINT fk_intake_med FOREIGN KEY (medication_id) REFERENCES medication(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;
CREATE INDEX idx_intake_med_time ON medication_intake_log(medication_id, taken_at);

CREATE TABLE IF NOT EXISTS bmi_record (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  member_id    BIGINT NOT NULL,
  weight_kg    DECIMAL(5,2) NOT NULL,
  height_cm    DECIMAL(5,2) NOT NULL,
  bmi          DECIMAL(4,1) NOT NULL,
  recorded_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  notes        TEXT,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_bmi_member FOREIGN KEY (member_id) REFERENCES user_member(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_bmi_member_date ON bmi_record(member_id, recorded_at);
CREATE INDEX idx_bmi_recorded_at ON bmi_record(recorded_at);
