-- MySQL-compatible migration to add price_per_unit and strength to prescription_medicine

ALTER TABLE prescription_medicine
  ADD COLUMN IF NOT EXISTS price_per_unit DECIMAL(10,2);

ALTER TABLE prescription_medicine
  ADD COLUMN IF NOT EXISTS strength VARCHAR(100);

-- To add comments on columns in MySQL, use MODIFY with COMMENT, for example:
-- ALTER TABLE prescription_medicine MODIFY COLUMN price_per_unit DECIMAL(10,2) COMMENT 'Price per unit (e.g., per tablet, per mL)';
-- ALTER TABLE prescription_medicine MODIFY COLUMN strength VARCHAR(100) COMMENT 'Medication strength (e.g., "250mg")';
