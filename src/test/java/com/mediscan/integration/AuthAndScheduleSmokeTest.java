package com.mediscan.integration;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.dao.UserAccountDAO;
import com.mediscan.model.Medication;
import com.mediscan.model.Member;
import com.mediscan.util.PasswordUtil;

public class AuthAndScheduleSmokeTest {

    @Test
    public void testRegisterLoginAndScheduleFlow() throws Exception {
        String userId = "smoketest_user_" + System.currentTimeMillis();
        String rawPassword = "pass123";
        String hash = PasswordUtil.hash(rawPassword);

        UserAccountDAO uaDao = new UserAccountDAO();
        try {
            uaDao.insert(userId, hash, "USER");
        } catch (Exception ex) {
            // If already exists, continue
            System.out.println("[TEST] Insert user exception (may already exist): " + ex.getMessage());
        }

        // Create minimal user_profile row (some DBs require this)
        com.mediscan.dao.UserProfileDAO profileDao = new com.mediscan.dao.UserProfileDAO();
        try {
            profileDao.insert(userId, "Smoke", "Test");
        } catch (Exception ex) {
            System.out.println("[TEST] Insert profile exception (may already exist): " + ex.getMessage());
        }

        // Verify user can be found
        var ua = uaDao.findById(userId);
        assertNotNull(ua, "UserAccount should be found after insert");
        assertTrue(PasswordUtil.verify(rawPassword, ua.getPasswordHash()), "Password hash should verify");

        // Ensure SELF member exists
        MemberDAO memberDao = new MemberDAO();
        Member self = memberDao.ensureSelfMemberExists(userId);
        assertNotNull(self, "SELF member should exist or be created");
        assertNotNull(self.getId(), "SELF member should have an id");

        // Create a medication for today and add a dose time
        Medication med = new Medication();
        med.setMemberId(self.getId());
        med.setName("SmokeTestMed");
        med.setDose("1 tablet");
        med.setStartDate(LocalDate.now());
        med.setEndDate(LocalDate.now().plusDays(7));

        MedicationDAO medDao = new MedicationDAO();
        long medId = medDao.insert(med);
        assertTrue(medId > 0, "Medication should be inserted");

        MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
        long dtId = doseDao.insert(medId, LocalTime.of(8,0));
        assertTrue(dtId > 0, "Dose time should be inserted");

        var times = doseDao.listTimes(medId);
        assertNotNull(times);
        assertTrue(times.contains(LocalTime.of(8,0)), "Dose times should include 08:00");
    }
}
