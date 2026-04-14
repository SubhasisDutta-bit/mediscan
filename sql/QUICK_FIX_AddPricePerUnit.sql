-- QUICK FIX: Run this SQL directly in your PostgreSQL database to fix the error immediately
-- This adds the missing price_per_unit and strength columns

-- Connect to your database first:
-- psql -U postgres -d mediscan

-- Then run these commands:

ALTER TABLE prescription_medicine 
ADD COLUMN IF NOT EXISTS price_per_unit DOUBLE PRECISION;

ALTER TABLE prescription_medicine 
ADD COLUMN IF NOT EXISTS strength VARCHAR(100);

-- Verify the columns were added:
SELECT column_name, data_type 
FROM information_schema.columns 
WHERE table_name = 'prescription_medicine' 
AND column_name IN ('price_per_unit', 'strength');

