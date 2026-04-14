-- ============================================================
-- 09_stored_procedure.sql
-- Creates get_adherence_report stored procedure
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

DELIMITER //

DROP PROCEDURE IF EXISTS get_adherence_report//

CREATE PROCEDURE get_adherence_report(
  IN p_user_id    VARCHAR(120),
  IN p_start_date DATE,
  IN p_end_date   DATE
)
BEGIN
  -- Returns one row per member+medication with adherence metrics
  -- for the given date range
  SELECT
    um.full_name                          AS member_name,
    med.name                              AS medication_name,
    med.strength,

    -- Calculate scheduled doses in the period
    -- Each dose_time counts once per active day in range
    (SELECT COUNT(*)
       FROM medication_dose_time mdt
      WHERE mdt.medication_id = med.id
    ) * GREATEST(
        DATEDIFF(
          LEAST(COALESCE(med.end_date, p_end_date), p_end_date),
          GREATEST(med.start_date, p_start_date)
        ) + 1,
        0
      )                                   AS scheduled_doses,

    -- Taken doses (not skipped)
    (SELECT COUNT(*)
       FROM medication_intake_log mil
      WHERE mil.medication_id = med.id
        AND mil.taken_at >= p_start_date
        AND mil.taken_at < DATE_ADD(p_end_date, INTERVAL 1 DAY)
        AND (mil.skipped = FALSE OR mil.skipped IS NULL)
    )                                      AS taken_doses,

    -- Skipped doses
    (SELECT COUNT(*)
       FROM medication_intake_log mil
      WHERE mil.medication_id = med.id
        AND mil.taken_at >= p_start_date
        AND mil.taken_at < DATE_ADD(p_end_date, INTERVAL 1 DAY)
        AND mil.skipped = TRUE
    )                                      AS skipped_doses,

    -- Adherence percentage
    CASE
      WHEN (SELECT COUNT(*)
              FROM medication_dose_time mdt
             WHERE mdt.medication_id = med.id
           ) * GREATEST(
               DATEDIFF(
                 LEAST(COALESCE(med.end_date, p_end_date), p_end_date),
                 GREATEST(med.start_date, p_start_date)
               ) + 1, 0
             ) = 0 THEN 0.0
      ELSE ROUND(
        (SELECT COUNT(*)
           FROM medication_intake_log mil
          WHERE mil.medication_id = med.id
            AND mil.taken_at >= p_start_date
            AND mil.taken_at < DATE_ADD(p_end_date, INTERVAL 1 DAY)
            AND (mil.skipped = FALSE OR mil.skipped IS NULL)
        ) * 100.0
        /
        (SELECT COUNT(*)
           FROM medication_dose_time mdt
          WHERE mdt.medication_id = med.id
        ) / GREATEST(
              DATEDIFF(
                LEAST(COALESCE(med.end_date, p_end_date), p_end_date),
                GREATEST(med.start_date, p_start_date)
              ) + 1, 0
            ),
        1
      )
    END                                    AS adherence_pct,

    -- Status label
    CASE
      WHEN (SELECT COUNT(*)
              FROM medication_dose_time mdt
             WHERE mdt.medication_id = med.id
           ) * GREATEST(
               DATEDIFF(
                 LEAST(COALESCE(med.end_date, p_end_date), p_end_date),
                 GREATEST(med.start_date, p_start_date)
               ) + 1, 0
             ) = 0 THEN 'No Data'
      WHEN (SELECT COUNT(*)
           FROM medication_intake_log mil
          WHERE mil.medication_id = med.id
            AND mil.taken_at >= p_start_date
            AND mil.taken_at < DATE_ADD(p_end_date, INTERVAL 1 DAY)
            AND (mil.skipped = FALSE OR mil.skipped IS NULL)
        ) * 100.0
        /
        ((SELECT COUNT(*)
           FROM medication_dose_time mdt
          WHERE mdt.medication_id = med.id
        ) * GREATEST(
              DATEDIFF(
                LEAST(COALESCE(med.end_date, p_end_date), p_end_date),
                GREATEST(med.start_date, p_start_date)
              ) + 1, 0
            )) >= 90 THEN 'Excellent'
      WHEN (SELECT COUNT(*)
           FROM medication_intake_log mil
          WHERE mil.medication_id = med.id
            AND mil.taken_at >= p_start_date
            AND mil.taken_at < DATE_ADD(p_end_date, INTERVAL 1 DAY)
            AND (mil.skipped = FALSE OR mil.skipped IS NULL)
        ) * 100.0
        /
        ((SELECT COUNT(*)
           FROM medication_dose_time mdt
          WHERE mdt.medication_id = med.id
        ) * GREATEST(
              DATEDIFF(
                LEAST(COALESCE(med.end_date, p_end_date), p_end_date),
                GREATEST(med.start_date, p_start_date)
              ) + 1, 0
            )) >= 70 THEN 'Good'
      WHEN (SELECT COUNT(*)
           FROM medication_intake_log mil
          WHERE mil.medication_id = med.id
            AND mil.taken_at >= p_start_date
            AND mil.taken_at < DATE_ADD(p_end_date, INTERVAL 1 DAY)
            AND (mil.skipped = FALSE OR mil.skipped IS NULL)
        ) * 100.0
        /
        ((SELECT COUNT(*)
           FROM medication_dose_time mdt
          WHERE mdt.medication_id = med.id
        ) * GREATEST(
              DATEDIFF(
                LEAST(COALESCE(med.end_date, p_end_date), p_end_date),
                GREATEST(med.start_date, p_start_date)
              ) + 1, 0
            )) >= 50 THEN 'Fair'
      ELSE 'Poor'
    END                                    AS status_label

  FROM medication med
  JOIN user_member um ON um.id = med.member_id
  WHERE um.user_id = p_user_id
    AND med.start_date <= p_end_date
    AND (med.end_date IS NULL OR med.end_date >= p_start_date)
  ORDER BY um.full_name, med.name;
END//

DELIMITER ;

SELECT 'Script 09_stored_procedure.sql completed successfully' AS status;
