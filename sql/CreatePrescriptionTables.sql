-- Upgrade: Prescription Management System
-- This file creates tables for managing doctor prescriptions separately from medication plans
-- Prescriptions serve as historical records of doctor-issued medications

-- Main prescription table - stores prescription metadata
CREATE TABLE IF NOT EXISTS prescription (
  id              BIGSERIAL PRIMARY KEY,
  member_id       BIGINT NOT NULL REFERENCES user_member(id) ON DELETE CASCADE,
  doctor_name     VARCHAR(200),
  prescription_date DATE NOT NULL,
  clinic_hospital VARCHAR(200),
  diagnosis       TEXT,
  notes           TEXT,
  prescription_image BYTEA,          -- Store prescription image as binary data
  image_mime_type VARCHAR(50),       -- e.g., image/png, image/jpeg
  prescription_file BYTEA,           -- Store prescription file (e.g., PDF)
  file_mime_type  VARCHAR(50),       -- e.g., application/pdf
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ck_prescription_doctor_name CHECK (length(btrim(doctor_name)) > 0)
);

-- Junction table: Links prescriptions to their medicines with detailed dosing info
CREATE TABLE IF NOT EXISTS prescription_medicine (
  id              BIGSERIAL PRIMARY KEY,
  prescription_id BIGINT NOT NULL REFERENCES prescription(id) ON DELETE CASCADE,
  medicine_name   VARCHAR(200) NOT NULL,
  strength        VARCHAR(100),
  form            VARCHAR(50),
  dose            VARCHAR(100),
  frequency       VARCHAR(100),     -- e.g., "2 times daily", "Once a day"
  duration_days   INTEGER,          -- How many days
  duration_text   VARCHAR(100),     -- Alternative: "For 7 days", "Until finished"
  route           VARCHAR(50),
  instructions    TEXT,
  notes           TEXT,             -- Additional notes about this specific medicine in this prescription
  price_per_unit  DECIMAL(10,2),   -- Price per unit (e.g., per tablet, per mL)
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ck_pm_medicine_name_not_blank CHECK (length(btrim(medicine_name)) > 0),
  CONSTRAINT ck_pm_frequency_not_blank CHECK (length(btrim(frequency)) > 0),
  CONSTRAINT ck_pm_duration_days_positive CHECK (duration_days IS NULL OR duration_days > 0)
);

-- Index for faster lookups
CREATE INDEX IF NOT EXISTS idx_prescription_member_date ON prescription(member_id, prescription_date DESC);
CREATE INDEX IF NOT EXISTS idx_prescription_doctor ON prescription(doctor_name);
CREATE INDEX IF NOT EXISTS idx_pm_prescription ON prescription_medicine(prescription_id);
CREATE INDEX IF NOT EXISTS idx_pm_medicine_name ON prescription_medicine(medicine_name);

-- Comments for documentation
COMMENT ON TABLE prescription IS 'Stores doctor-issued prescriptions with metadata and optional images';
COMMENT ON TABLE prescription_medicine IS 'Junction table linking prescriptions to individual medicines with dosing details';
COMMENT ON COLUMN prescription.prescription_image IS 'Binary storage for prescription image (handwritten/digital)';
COMMENT ON COLUMN prescription.prescription_file IS 'Binary storage for prescription file (PDF, etc.)';
COMMENT ON COLUMN prescription_medicine.frequency IS 'Medication frequency description (e.g., "2 times daily")';
COMMENT ON COLUMN prescription_medicine.duration_days IS 'Duration in days (nullable if using duration_text)';
COMMENT ON COLUMN prescription_medicine.duration_text IS 'Duration as text (e.g., "Until finished", "For 7 days")';

