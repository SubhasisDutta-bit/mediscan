-- Migration: Add price_per_unit and ensure strength column exists in prescription_medicine table
-- Run this if upgrading an existing database

-- Add price_per_unit column if it doesn't exist
ALTER TABLE prescription_medicine
ADD COLUMN IF NOT EXISTS price_per_unit DOUBLE PRECISION;

-- Add strength column if it doesn't exist
ALTER TABLE prescription_medicine
ADD COLUMN IF NOT EXISTS strength VARCHAR(100);

-- Add comments for documentation
COMMENT ON COLUMN prescription_medicine.price_per_unit IS 'Price per unit (e.g., per tablet, per mL)';
COMMENT ON COLUMN prescription_medicine.strength IS 'Medication strength (e.g., "250mg", "500mg")';

