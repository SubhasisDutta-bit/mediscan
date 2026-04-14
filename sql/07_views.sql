-- ============================================================
-- 07_views.sql
-- Creates summary views for dashboard and analytics
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

-- ─── member_health_summary VIEW ───
-- One row per member with aggregated health stats for dashboard cards
CREATE OR REPLACE VIEW member_health_summary AS
SELECT
  m.id                    AS member_id,
  m.user_id,
  m.full_name,
  m.relationship,
  m.avatar_color,

  -- Active medications count
  (SELECT COUNT(*)
     FROM medication med
    WHERE med.member_id = m.id
      AND med.start_date <= CURDATE()
      AND (med.end_date IS NULL OR med.end_date >= CURDATE())
  ) AS active_medication_count,

  -- Open (unresolved) health issues
  (SELECT COUNT(*)
     FROM health_issue hi
    WHERE hi.member_id = m.id
      AND hi.resolved_at IS NULL
  ) AS open_health_issues,

  -- Latest BMI
  (SELECT br.bmi
     FROM bmi_record br
    WHERE br.member_id = m.id
    ORDER BY br.recorded_at DESC
    LIMIT 1
  ) AS latest_bmi,

  -- Latest BMI category
  (SELECT br.bmi_category
     FROM bmi_record br
    WHERE br.member_id = m.id
    ORDER BY br.recorded_at DESC
    LIMIT 1
  ) AS latest_bmi_category,

  -- Medications expiring in next 7 days
  (SELECT COUNT(*)
     FROM medication med
    WHERE med.member_id = m.id
      AND med.end_date BETWEEN CURDATE() AND DATE_ADD(CURDATE(), INTERVAL 7 DAY)
  ) AS expiring_count,

  -- Doses taken this month
  (SELECT COUNT(*)
     FROM medication_intake_log mil
     JOIN medication med ON med.id = mil.medication_id
    WHERE med.member_id = m.id
      AND mil.taken_at >= DATE_FORMAT(CURDATE(), '%Y-%m-01')
      AND (mil.skipped = FALSE OR mil.skipped IS NULL)
  ) AS doses_this_month,

  -- Prescriptions count
  (SELECT COUNT(*)
     FROM prescription p
    WHERE p.member_id = m.id
  ) AS prescription_count

FROM user_member m
WHERE m.is_active = TRUE;


-- ─── member_bmi_stats VIEW ───
-- One row per member with BMI statistics for BMI panel stat cards
CREATE OR REPLACE VIEW member_bmi_stats AS
SELECT
  m.id          AS member_id,
  m.full_name,

  COUNT(br.id)            AS total_readings,
  MIN(br.bmi)             AS min_bmi,
  MAX(br.bmi)             AS max_bmi,
  ROUND(AVG(br.bmi), 1)   AS avg_bmi,

  -- Latest record values (subquery for latest row)
  (SELECT b2.bmi FROM bmi_record b2 WHERE b2.member_id = m.id ORDER BY b2.recorded_at DESC LIMIT 1)
    AS latest_bmi,
  (SELECT b2.bmi_category FROM bmi_record b2 WHERE b2.member_id = m.id ORDER BY b2.recorded_at DESC LIMIT 1)
    AS latest_bmi_category,
  (SELECT b2.weight_kg FROM bmi_record b2 WHERE b2.member_id = m.id ORDER BY b2.recorded_at DESC LIMIT 1)
    AS latest_weight_kg,

  -- BMI change: latest minus previous
  (SELECT b2.bmi FROM bmi_record b2 WHERE b2.member_id = m.id ORDER BY b2.recorded_at DESC LIMIT 1)
  -
  (SELECT b2.bmi FROM bmi_record b2 WHERE b2.member_id = m.id ORDER BY b2.recorded_at DESC LIMIT 1 OFFSET 1)
    AS bmi_change

FROM user_member m
LEFT JOIN bmi_record br ON br.member_id = m.id
WHERE m.is_active = TRUE
GROUP BY m.id, m.full_name;

SELECT 'Script 07_views.sql completed successfully' AS status;
