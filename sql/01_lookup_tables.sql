-- ============================================================
-- 01_lookup_tables.sql
-- Creates lookup tables and links them to existing tables
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

-- 1. Medication Form lookup
CREATE TABLE IF NOT EXISTS medication_form (
  id          INT AUTO_INCREMENT PRIMARY KEY,
  code        VARCHAR(30) NOT NULL UNIQUE,
  label       VARCHAR(60) NOT NULL,
  is_active   BOOLEAN NOT NULL DEFAULT TRUE
) DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO medication_form (code, label) VALUES
('TABLET',      'Tablet'),
('CAPSULE',     'Capsule'),
('SYRUP',       'Syrup'),
('INJECTION',   'Injection'),
('CREAM',       'Cream'),
('OINTMENT',    'Ointment'),
('DROPS',       'Drops'),
('INHALER',     'Inhaler'),
('PATCH',       'Patch'),
('SUPPOSITORY', 'Suppository'),
('POWDER',      'Powder'),
('GEL',         'Gel'),
('SPRAY',       'Spray'),
('SOLUTION',    'Solution'),
('SUSPENSION',  'Suspension'),
('LOZENGE',     'Lozenge');

-- 2. Administration Route lookup
CREATE TABLE IF NOT EXISTS administration_route (
  id          INT AUTO_INCREMENT PRIMARY KEY,
  code        VARCHAR(30) NOT NULL UNIQUE,
  label       VARCHAR(80) NOT NULL,
  is_active   BOOLEAN NOT NULL DEFAULT TRUE
) DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO administration_route (code, label) VALUES
('ORAL',          'Oral'),
('SUBLINGUAL',    'Sublingual'),
('TOPICAL',       'Topical'),
('INTRAVENOUS',   'Intravenous (IV)'),
('INTRAMUSCULAR', 'Intramuscular (IM)'),
('SUBCUTANEOUS',  'Subcutaneous'),
('INHALATION',    'Inhalation'),
('RECTAL',        'Rectal'),
('OPHTHALMIC',    'Ophthalmic (Eye)'),
('OTIC',          'Otic (Ear)'),
('NASAL',         'Nasal'),
('TRANSDERMAL',   'Transdermal');

-- 3. Member Relationship lookup
CREATE TABLE IF NOT EXISTS member_relationship (
  code        VARCHAR(30) PRIMARY KEY,
  label       VARCHAR(60) NOT NULL,
  sort_order  INT NOT NULL DEFAULT 0
) DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO member_relationship (code, label, sort_order) VALUES
('SELF',        'Self',           1),
('SPOUSE',      'Spouse',         2),
('CHILD',       'Child',          3),
('PARENT',      'Parent',         4),
('SIBLING',     'Sibling',        5),
('GRANDPARENT', 'Grandparent',    6),
('GRANDCHILD',  'Grandchild',     7),
('OTHER',       'Other Relative', 8);

-- 4. Add form_id FK to medication (nullable, existing rows will have NULL)
-- Using safe IF NOT EXISTS pattern
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication' AND COLUMN_NAME = 'form_id';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication ADD COLUMN form_id INT, ADD CONSTRAINT fk_medication_form FOREIGN KEY (form_id) REFERENCES medication_form(id)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 5. Add route_id FK to medication
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'medication' AND COLUMN_NAME = 'route_id';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE medication ADD COLUMN route_id INT, ADD CONSTRAINT fk_medication_route FOREIGN KEY (route_id) REFERENCES administration_route(id)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 6. Add relationship_code FK to user_member
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_member' AND COLUMN_NAME = 'relationship_code';
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE user_member ADD COLUMN relationship_code VARCHAR(30), ADD CONSTRAINT fk_member_relationship FOREIGN KEY (relationship_code) REFERENCES member_relationship(code)',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT 'Script 01_lookup_tables.sql completed successfully' AS status;
