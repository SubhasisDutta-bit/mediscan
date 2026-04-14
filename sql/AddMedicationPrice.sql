-- Migration: Add price_per_unit column to medication table
-- This enables cost tracking for medications

ALTER TABLE medication ADD COLUMN IF NOT EXISTS price_per_unit DECIMAL(10,2);

COMMENT ON COLUMN medication.price_per_unit IS 'Price per unit (e.g., per tablet, per mL). Nullable for existing records.';

