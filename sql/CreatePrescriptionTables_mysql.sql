-- MySQL-compatible version of CreatePrescriptionTables.sql

CREATE TABLE IF NOT EXISTS prescription (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  member_id       BIGINT NOT NULL,
  doctor_name     VARCHAR(200),
  prescription_date DATE NOT NULL,
  clinic_hospital VARCHAR(200),
  diagnosis       TEXT,
  notes           TEXT,
  prescription_image LONGBLOB,
  image_mime_type VARCHAR(50),
  prescription_file LONGBLOB,
  file_mime_type  VARCHAR(50),
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_prescription_member FOREIGN KEY (member_id) REFERENCES user_member(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS prescription_medicine (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  prescription_id BIGINT NOT NULL,
  medicine_name   VARCHAR(200) NOT NULL,
  strength        VARCHAR(100),
  form            VARCHAR(50),
  dose            VARCHAR(100),
  frequency       VARCHAR(100) NOT NULL,
  duration_days   INT,
  duration_text   VARCHAR(100),
  route           VARCHAR(50),
  instructions    TEXT,
  notes           TEXT,
  price_per_unit  DECIMAL(10,2),
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_pm_prescription FOREIGN KEY (prescription_id) REFERENCES prescription(id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_prescription_member_date ON prescription(member_id, prescription_date DESC);
CREATE INDEX idx_prescription_doctor ON prescription(doctor_name);
CREATE INDEX idx_pm_prescription ON prescription_medicine(prescription_id);
CREATE INDEX idx_pm_medicine_name ON prescription_medicine(medicine_name);

-- Documentation comments can be added as column comments using ALTER TABLE ... MODIFY ... COMMENT '...'
