-- ============================================================
-- 03_drug_interaction_table.sql
-- Creates drug_interaction table and seeds 30 real clinical interactions
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

CREATE TABLE IF NOT EXISTS drug_interaction (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  drug_a          VARCHAR(100) NOT NULL,
  drug_b          VARCHAR(100) NOT NULL,
  severity        VARCHAR(20) NOT NULL COMMENT 'SEVERE, MODERATE, MILD',
  description     TEXT NOT NULL,
  recommendation  TEXT,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_drug_pair (drug_a, drug_b)
) DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_drug_a ON drug_interaction(drug_a);
CREATE INDEX idx_drug_b ON drug_interaction(drug_b);

-- Seed 30 real clinical drug interactions
INSERT IGNORE INTO drug_interaction (drug_a, drug_b, severity, description, recommendation) VALUES
-- SEVERE interactions
('Warfarin',      'Aspirin',        'SEVERE',   'Greatly increases risk of bleeding. Combined anticoagulant and antiplatelet effect.',
 'Avoid combination. If essential, monitor INR closely and watch for signs of bleeding.'),
('Methotrexate',  'Ibuprofen',      'SEVERE',   'NSAIDs reduce renal clearance of methotrexate, leading to toxic levels.',
 'Avoid NSAIDs during methotrexate therapy. Use acetaminophen for pain if needed.'),
('Simvastatin',   'Erythromycin',   'SEVERE',   'Erythromycin inhibits CYP3A4, increasing simvastatin levels and risk of rhabdomyolysis.',
 'Use alternative antibiotic or switch statin to one not metabolised by CYP3A4.'),
('Clopidogrel',   'Omeprazole',     'SEVERE',   'Omeprazole inhibits CYP2C19, reducing conversion of clopidogrel to its active metabolite.',
 'Switch PPI to pantoprazole or use H2 blocker instead.'),
('Lithium',       'Ibuprofen',      'SEVERE',   'NSAIDs decrease renal lithium clearance, causing toxicity.',
 'Avoid NSAIDs. If necessary, monitor lithium levels every 3-5 days.'),
('Metformin',     'Contrast Dye',   'SEVERE',   'Risk of lactic acidosis when metformin is combined with iodinated contrast media.',
 'Stop metformin 48h before and after contrast procedure. Check renal function before restarting.'),
('Digoxin',       'Amiodarone',     'SEVERE',   'Amiodarone increases digoxin serum concentration by ~70%, risk of toxicity.',
 'Reduce digoxin dose by 50% when starting amiodarone. Monitor digoxin levels.'),
('MAO Inhibitors','SSRIs',          'SEVERE',   'Risk of serotonin syndrome — potentially fatal hyperthermia, rigidity, myoclonus.',
 'Contraindicated. Allow 14-day washout between MAOIs and SSRIs.'),
('Potassium',     'Spironolactone', 'SEVERE',   'Both raise potassium levels. Risk of life-threatening hyperkalemia.',
 'Avoid potassium supplements with spironolactone. Monitor serum potassium.'),
('Sildenafil',    'Nitrates',       'SEVERE',   'Severe additive hypotension. Can cause cardiovascular collapse.',
 'Absolutely contraindicated. Do not combine under any circumstances.'),

-- MODERATE interactions
('Ciprofloxacin', 'Antacids',       'MODERATE', 'Aluminium/magnesium antacids chelate ciprofloxacin, reducing absorption by up to 90%.',
 'Take ciprofloxacin 2h before or 6h after antacids.'),
('Metformin',     'Alcohol',        'MODERATE', 'Alcohol potentiates the effect of metformin on lactate metabolism.',
 'Limit alcohol intake. Educate patient on signs of lactic acidosis.'),
('Amlodipine',    'Simvastatin',    'MODERATE', 'Amlodipine increases simvastatin exposure. Risk of myopathy.',
 'Limit simvastatin to 20mg daily when combined with amlodipine.'),
('Levothyroxine', 'Calcium',        'MODERATE', 'Calcium supplements reduce levothyroxine absorption.',
 'Separate doses by at least 4 hours.'),
('Warfarin',      'Paracetamol',    'MODERATE', 'Regular paracetamol use (>2g/day) may increase INR.',
 'Use lowest effective dose. Monitor INR if taking >2g/day for >3 days.'),
('ACE Inhibitors','Potassium',      'MODERATE', 'ACE inhibitors reduce aldosterone, increasing potassium retention.',
 'Monitor serum potassium regularly. Avoid potassium supplements unless levels are low.'),
('Fluconazole',   'Glipizide',      'MODERATE', 'Fluconazole inhibits CYP2C9, increasing glipizide levels and hypoglycemia risk.',
 'Monitor blood glucose closely. Consider reducing glipizide dose.'),
('Metronidazole', 'Alcohol',        'MODERATE', 'Disulfiram-like reaction: nausea, vomiting, flushing, tachycardia.',
 'Avoid all alcohol during and 48h after metronidazole therapy.'),
('Phenytoin',     'Valproic Acid',  'MODERATE', 'Valproic acid displaces phenytoin from protein binding and inhibits its metabolism.',
 'Monitor free phenytoin levels. Adjust dose accordingly.'),
('Prednisone',    'NSAIDs',         'MODERATE', 'Additive risk of GI ulceration and bleeding.',
 'Use gastroprotective agent (PPI). Monitor for GI symptoms.'),

-- MILD interactions
('Aspirin',       'Ibuprofen',      'MILD',     'Ibuprofen may interfere with the antiplatelet effect of low-dose aspirin.',
 'Take aspirin 30min before ibuprofen if both needed.'),
('Metformin',     'Vitamin B12',    'MILD',     'Long-term metformin use may reduce vitamin B12 absorption.',
 'Monitor B12 levels annually. Supplement if deficient.'),
('Lisinopril',    'Aspirin',        'MILD',     'High-dose aspirin may attenuate the antihypertensive effect of ACE inhibitors.',
 'Low-dose aspirin (75-100mg) is generally safe with ACE inhibitors.'),
('Amoxicillin',   'Oral Contraceptives', 'MILD', 'Theoretical reduction in contraceptive efficacy, though evidence is weak.',
 'Use backup contraception during antibiotic course as precaution.'),
('Atorvastatin',  'Grapefruit',     'MILD',     'Grapefruit juice modestly increases atorvastatin levels via CYP3A4 inhibition.',
 'Limit grapefruit intake. Small quantities are usually acceptable.'),
('Iron',          'Tetracycline',   'MILD',     'Iron chelates tetracycline, reducing absorption of both drugs.',
 'Separate doses by at least 2 hours.'),
('Losartan',      'Potassium',      'MILD',     'ARBs can increase potassium. Additive effect with supplements.',
 'Monitor potassium levels periodically.'),
('Omeprazole',    'Iron',           'MILD',     'Proton pump inhibitors reduce gastric acid, decreasing iron absorption.',
 'Consider taking iron with vitamin C to improve absorption.'),
('Ciprofloxacin', 'Caffeine',       'MILD',     'Ciprofloxacin inhibits caffeine metabolism, prolonging its effects.',
 'Reduce caffeine intake during antibiotic course.'),
('Levothyroxine', 'Coffee',         'MILD',     'Coffee may reduce levothyroxine absorption if taken together.',
 'Take levothyroxine on empty stomach, wait 30-60min before coffee.');

SELECT 'Script 03_drug_interaction_table.sql completed successfully' AS status;
