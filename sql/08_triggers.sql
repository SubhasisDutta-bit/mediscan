-- ============================================================
-- 08_triggers.sql
-- Creates triggers for automated logging and stock management
-- Run in MySQL Workbench against your mediscan database
-- ============================================================

DELIMITER //

-- ─── 1. Decrement stock on intake ───
-- When an intake log is inserted (and not skipped), reduce remaining_quantity by 1
-- NOTE: BEFORE trigger must come first since AFTER trigger reads updated value
DROP TRIGGER IF EXISTS trg_decrement_stock//

CREATE TRIGGER trg_decrement_stock
BEFORE INSERT ON medication_intake_log
FOR EACH ROW
BEGIN
  -- Only decrement if dose was actually taken (not skipped)
  IF NEW.skipped = FALSE OR NEW.skipped IS NULL THEN
    UPDATE medication
       SET remaining_quantity = GREATEST(COALESCE(remaining_quantity, 0) - 1, 0)
     WHERE id = NEW.medication_id
       AND remaining_quantity IS NOT NULL;
  END IF;
END//


-- ─── 2. Log medication completion ───
-- When an intake log is inserted and stock is depleted, record in audit_log
DROP TRIGGER IF EXISTS trg_log_medication_completion//

CREATE TRIGGER trg_log_medication_completion
AFTER INSERT ON medication_intake_log
FOR EACH ROW
BEGIN
  DECLARE v_remaining INT;
  DECLARE v_med_name  VARCHAR(200);
  DECLARE v_user_id   VARCHAR(120);

  -- Only check if not a skipped dose
  IF NEW.skipped = FALSE OR NEW.skipped IS NULL THEN
    SELECT remaining_quantity, name INTO v_remaining, v_med_name
      FROM medication
     WHERE id = NEW.medication_id;

    IF v_remaining IS NOT NULL AND v_remaining <= 0 THEN
      -- Get the user_id through member
      SELECT um.user_id INTO v_user_id
        FROM medication med
        JOIN user_member um ON um.id = med.member_id
       WHERE med.id = NEW.medication_id
       LIMIT 1;

      INSERT INTO audit_log (user_id, action, table_name, record_id, description)
      VALUES (COALESCE(v_user_id, 'SYSTEM'), 'MEDICATION_COMPLETED', 'medication',
              NEW.medication_id,
              CONCAT('Medication "', v_med_name, '" stock depleted'));
    END IF;
  END IF;
END//


-- ─── 3. Prescription status history ───
-- Tracks every status change on the prescription table
DROP TRIGGER IF EXISTS trg_prescription_status_history//

CREATE TRIGGER trg_prescription_status_history
AFTER UPDATE ON prescription
FOR EACH ROW
BEGIN
  IF OLD.status <> NEW.status OR (OLD.status IS NULL AND NEW.status IS NOT NULL) THEN
    INSERT INTO prescription_status_history (prescription_id, old_status, new_status)
    VALUES (NEW.id, OLD.status, NEW.status);
  END IF;
END//

DELIMITER ;

SELECT 'Script 08_triggers.sql completed successfully' AS status;
