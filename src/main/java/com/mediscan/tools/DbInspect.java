package com.mediscan.tools;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import com.mediscan.dao.MemberDAO;
import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.dao.UserAccountDAO;
import com.mediscan.dao.UserProfileDAO;
import com.mediscan.db.DBConnection;
import com.mediscan.model.Address;
import com.mediscan.model.Medication;
import com.mediscan.model.Member;
import com.mediscan.model.Relationship;
import com.mediscan.util.PasswordUtil;

/**
 * Simple DB inspection tool to list duplicates in `user_member` and optionally remove them.
 * Usage:
 *   java -cp <classpath> com.mediscan.tools.DbInspect         # report duplicates
 *   java -cp <classpath> com.mediscan.tools.DbInspect --clean # remove duplicate rows (keep lowest id)
 *   java -cp <classpath> com.mediscan.tools.DbInspect --seed-demo [--users 15 --days 120 --records 24 --password Test@123 --domain mediscan.local]
 *   java -cp <classpath> com.mediscan.tools.DbInspect --verify-demo [--domain mediscan.local]
 */
public class DbInspect {
    public static void main(String[] args) {
        boolean clean = false;
        boolean seedDemo = false;
        boolean verifyDemo = false;
        for (String a : args) {
            if ("--clean".equalsIgnoreCase(a)) clean = true;
            if ("--seed-demo".equalsIgnoreCase(a)) seedDemo = true;
            if ("--verify-demo".equalsIgnoreCase(a)) verifyDemo = true;
        }

        try (Connection c = DBConnection.getInstance().getConnection()) {
            if (seedDemo) {
                runSeedDemo(c, args);
                return;
            }
            if (verifyDemo) {
                runVerifyDemo(c, args);
                return;
            }

            Map<String, List<Long>> map = new HashMap<>();
            String sql = "SELECT id, user_id, full_name, relationship FROM user_member ORDER BY user_id, relationship, id";
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long id = rs.getLong("id");
                    String user = rs.getString("user_id");
                    String rel = rs.getString("relationship");
                    String key = (user != null ? user.toLowerCase() : "") + "::" + (rel != null ? rel.toUpperCase() : "");
                    map.computeIfAbsent(key, k -> new ArrayList<>()).add(id);
                }
            }

            boolean found = false;
            for (Map.Entry<String, List<Long>> e : map.entrySet()) {
                List<Long> ids = e.getValue();
                if (ids.size() > 1) {
                    found = true;
                    System.out.println("Duplicate members for key=" + e.getKey() + " -> ids=" + ids);
                    if (clean) {
                        // keep smallest id, delete others
                        long keep = ids.stream().mapToLong(Long::longValue).min().orElse(ids.get(0));
                        for (Long id : ids) {
                            if (id == keep) continue;
                            try (PreparedStatement del = c.prepareStatement("DELETE FROM user_member WHERE id = ?")) {
                                del.setLong(1, id);
                                int d = del.executeUpdate();
                                System.out.println("Deleted id=" + id + " (rows=" + d + ")");
                            }
                        }
                    }
                }
            }
            if (!found) System.out.println("No duplicate user_member rows detected.");
            else if (!clean) System.out.println("Run with --clean to remove duplicate rows (keeps lowest id per user+relationship).");
        } catch (SQLException ex) {
            System.err.println("DbInspect failed: " + ex.getMessage());
            ex.printStackTrace(System.err);
        }
    }

    private static void runSeedDemo(Connection conn, String[] args) throws SQLException {
        int users = intArg(args, "--users", 15);
        int days = intArg(args, "--days", 120);
        int recordsPerUser = intArg(args, "--records", 24);
        String password = strArg(args, "--password", "Test@123");
        long seed = longArg(args, "--seed", 42L);
        String domain = strArg(args, "--domain", "mediscan.local");

        ensureRequiredTables(conn);

        UserAccountDAO accountDAO = new UserAccountDAO();
        UserProfileDAO profileDAO = new UserProfileDAO();
        MemberDAO memberDAO = new MemberDAO();
        MedicationDAO medicationDAO = new MedicationDAO();
        MedicationDoseTimeDAO doseTimeDAO = new MedicationDoseTimeDAO();
        Random rnd = new Random(seed);

        boolean origAuto = conn.getAutoCommit();
        conn.setAutoCommit(false);
        int created = 0;
        int skipped = 0;
        int bmiInserted = 0;
        try {
            for (int i = 1; i <= users; i++) {
                String email = String.format(Locale.ROOT, "demo%02d@%s", i, domain);
                String first = demoFirstName(i);
                String last = demoLastName(i);

                if (accountDAO.exists(conn, email)) {
                    skipped++;
                    continue;
                }

                String hash = PasswordUtil.hash(password);
                accountDAO.insert(conn, email, hash, "USER");
                profileDAO.insert(conn, email, first, last);

                // Address: create one per user and link it to user_profile.current_address_id
                long addressId = insertAddress(conn, i, rnd);
                try (PreparedStatement up = conn.prepareStatement(
                        "UPDATE user_profile SET current_address_id = ?, updated_at = NOW() WHERE LOWER(user_id)=LOWER(?)")) {
                    up.setLong(1, addressId);
                    up.setString(2, email);
                    up.executeUpdate();
                }

                Member self = new Member();
                self.setUserId(email);
                self.setFullName(first + " " + last);
                self.setRelationship(Relationship.SELF);
                self.setActive(true);
                self.setPrimary(true);
                self.setSex((i % 2 == 0) ? "F" : "M");
                self.setDateOfBirth(LocalDate.now().minusYears(18 + (i % 30)).minusDays(i * 7L));
                long memberId = memberDAO.insert(conn, self);

                double heightCm = clamp(152 + rnd.nextGaussian() * 10.0 + (i % 7) * 1.5, 145, 195);
                double baseBmi = clamp(21.5 + rnd.nextGaussian() * 2.5 + (i % 5) * 0.7, 16.5, 34.5);
                double baseWeightKg = bmiToWeight(baseBmi, heightCm);

                bmiInserted += insertBmiHistory(conn, memberId, heightCm, baseWeightKg, days, recordsPerUser, rnd);

                // Timings: create a starter medication with scheduled dose times
                long medId = insertStarterMedication(conn, memberId, medicationDAO, i);
                seedDoseTimes(conn, doseTimeDAO, medId);
                created++;
            }
            conn.commit();
        } catch (Exception e) {
            try { conn.rollback(); } catch (SQLException ignore) {}
            throw (e instanceof SQLException) ? (SQLException) e : new SQLException(e);
        } finally {
            try { conn.setAutoCommit(origAuto); } catch (SQLException ignore) {}
        }

        System.out.println("[DEMO-SEED] createdUsers=" + created + " skippedExisting=" + skipped + " bmiRowsInserted=" + bmiInserted);
        System.out.println("[DEMO-SEED] Login user: demo01@" + domain + " (or demo02..., etc). Password: " + password);
    }

    private static void runVerifyDemo(Connection conn, String[] args) throws SQLException {
        String domain = strArg(args, "--domain", "mediscan.local");
        String like = "demo%@" + domain;

        System.out.println("[DEMO-VERIFY] Connected to: " + conn.getMetaData().getDatabaseProductName()
                + " (" + conn.getMetaData().getURL() + ")");

        long users = scalarLong(conn, "SELECT COUNT(*) FROM user_account WHERE LOWER(user_id) LIKE LOWER(?)", like);
        long profiles = scalarLong(conn, "SELECT COUNT(*) FROM user_profile WHERE LOWER(user_id) LIKE LOWER(?)", like);
        long members = scalarLong(conn, "SELECT COUNT(*) FROM user_member WHERE LOWER(user_id) LIKE LOWER(?)", like);
        long selfMembers = scalarLong(conn,
                "SELECT COUNT(*) FROM user_member WHERE LOWER(user_id) LIKE LOWER(?) AND UPPER(relationship)='SELF'", like);
        long bmiRows = scalarLong(conn,
                "SELECT COUNT(*) FROM bmi_record br JOIN user_member um ON br.member_id = um.id WHERE LOWER(um.user_id) LIKE LOWER(?)", like);
        long bmiUsersWithAtLeast1 = scalarLong(conn,
                "SELECT COUNT(DISTINCT um.user_id) FROM bmi_record br JOIN user_member um ON br.member_id = um.id WHERE LOWER(um.user_id) LIKE LOWER(?)", like);

        long addressLinked = 0;
        try {
            addressLinked = scalarLong(conn,
                    "SELECT COUNT(*) FROM user_profile up WHERE LOWER(up.user_id) LIKE LOWER(?) AND up.current_address_id IS NOT NULL",
                    like);
        } catch (SQLException ignore) {}

        long doseTimes = 0;
        try {
            doseTimes = scalarLong(conn,
                    "SELECT COUNT(*) FROM medication_dose_time mdt JOIN medication m ON mdt.medication_id = m.id JOIN user_member um ON m.member_id = um.id WHERE LOWER(um.user_id) LIKE LOWER(?)",
                    like);
        } catch (SQLException ignore) {}

        System.out.println("[DEMO-VERIFY] demoLike=" + like);
        System.out.println("[DEMO-VERIFY] user_account rows = " + users);
        System.out.println("[DEMO-VERIFY] user_profile rows = " + profiles);
        System.out.println("[DEMO-VERIFY] user_member rows = " + members + " (SELF=" + selfMembers + ")");
        System.out.println("[DEMO-VERIFY] user_profile rows with address linked = " + addressLinked);
        System.out.println("[DEMO-VERIFY] bmi_record rows for demo users = " + bmiRows);
        System.out.println("[DEMO-VERIFY] demo users with >=1 BMI row = " + bmiUsersWithAtLeast1);
        System.out.println("[DEMO-VERIFY] medication_dose_time rows for demo users = " + doseTimes);

        System.out.println("[DEMO-VERIFY] Sample latest BMI (first 5 users):");
        String sampleSql = "SELECT um.user_id, um.full_name, br.bmi, br.weight_kg, br.height_cm, br.recorded_at "
                + "FROM user_member um "
                + "JOIN bmi_record br ON br.member_id = um.id "
                + "WHERE LOWER(um.user_id) LIKE LOWER(?) AND UPPER(um.relationship)='SELF' "
                + "ORDER BY um.user_id ASC, br.recorded_at DESC";

        try (PreparedStatement ps = conn.prepareStatement(sampleSql)) {
            ps.setString(1, like);
            try (ResultSet rs = ps.executeQuery()) {
                String lastUser = null;
                int shownUsers = 0;
                while (rs.next()) {
                    String user = rs.getString("user_id");
                    if (lastUser != null && user != null && user.equalsIgnoreCase(lastUser)) continue;
                    lastUser = user;
                    shownUsers++;
                    System.out.println("  - " + user
                            + " | " + safe(rs.getString("full_name"))
                            + " | BMI=" + rs.getString("bmi")
                            + " (wt=" + rs.getString("weight_kg") + "kg, ht=" + rs.getString("height_cm") + "cm)"
                            + " @ " + rs.getString("recorded_at"));
                    if (shownUsers >= 5) break;
                }
                if (shownUsers == 0) System.out.println("  (no BMI rows found for demo users)");
            }
        }
    }

    private static void ensureRequiredTables(Connection conn) throws SQLException {
        if (!tableExists(conn, "user_account") || !tableExists(conn, "user_profile") || !tableExists(conn, "user_member")) {
            throw new SQLException("Core tables missing (user_account/user_profile/user_member). Create schema first.");
        }
        if (!tableExists(conn, "bmi_record")) {
            throw new SQLException("Table bmi_record not found. Create schema first.");
        }
    }

    private static boolean tableExists(Connection conn, String table) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getTables(null, null, table, new String[] { "TABLE" })) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = conn.getMetaData().getTables(null, null, table.toUpperCase(Locale.ROOT), new String[] { "TABLE" })) {
            return rs.next();
        }
    }

    private static int insertBmiHistory(Connection conn, long memberId, double heightCm, double baseWeightKg, int days, int records, Random rnd)
            throws SQLException {
        String sql = "INSERT INTO bmi_record (member_id, weight_kg, height_cm, bmi, recorded_at, notes) VALUES (?, ?, ?, ?, ?, ?)";
        int inserted = 0;

        Instant now = Instant.now();
        double step = (records <= 1) ? 0 : (double) days / (records - 1);

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int r = 0; r < records; r++) {
                double dayOffset = (r * step) + (rnd.nextGaussian() * 1.2);
                if (dayOffset < 0) dayOffset = 0;
                if (dayOffset > days) dayOffset = days;

                Instant t = now.minusSeconds((long) (dayOffset * 24 * 60 * 60));

                double drift = (r - (records / 2.0)) * 0.04;
                double noise = rnd.nextGaussian() * 0.6;
                double weightKg = clamp(baseWeightKg + drift + noise, 38, 140);

                double bmi = round1(weightToBmi(weightKg, heightCm));
                weightKg = round2(weightKg);
                double heightRounded = round2(heightCm);

                ps.setLong(1, memberId);
                ps.setBigDecimal(2, BigDecimal.valueOf(weightKg));
                ps.setBigDecimal(3, BigDecimal.valueOf(heightRounded));
                ps.setBigDecimal(4, BigDecimal.valueOf(bmi));
                ps.setTimestamp(5, Timestamp.from(t));
                ps.setString(6, "demo seed");
                ps.addBatch();
            }

            int[] res = ps.executeBatch();
            for (int x : res) if (x >= 0) inserted += x;
        }

        return inserted;
    }

    private static double weightToBmi(double weightKg, double heightCm) {
        double m = heightCm / 100.0;
        return weightKg / (m * m);
    }

    private static double bmiToWeight(double bmi, double heightCm) {
        double m = heightCm / 100.0;
        return bmi * m * m;
    }

    private static double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private static double round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static long scalarLong(Connection conn, String sql, String param) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    private static int intArg(String[] args, String key, int def) {
        for (int i = 0; i < args.length - 1; i++) {
            if (key.equalsIgnoreCase(args[i])) {
                try { return Integer.parseInt(args[i + 1]); } catch (Exception ignore) {}
            }
        }
        return def;
    }

    private static long longArg(String[] args, String key, long def) {
        for (int i = 0; i < args.length - 1; i++) {
            if (key.equalsIgnoreCase(args[i])) {
                try { return Long.parseLong(args[i + 1]); } catch (Exception ignore) {}
            }
        }
        return def;
    }

    private static String strArg(String[] args, String key, String def) {
        for (int i = 0; i < args.length - 1; i++) {
            if (key.equalsIgnoreCase(args[i])) return args[i + 1];
        }
        return def;
    }

    private static String safe(String s) {
        if (s == null) return "";
        return s.replaceAll("\\s+", " ").trim();
    }

    private static String demoFirstName(int i) {
        String[] names = { "Aarav", "Diya", "Vihaan", "Isha", "Arjun", "Anaya", "Kabir", "Myra", "Reyansh", "Sara", "Advait", "Nisha", "Rohan", "Kavya", "Ibrahim" };
        return names[(i - 1) % names.length];
    }

    private static String demoLastName(int i) {
        String[] names = { "Sharma", "Patel", "Gupta", "Iyer", "Singh", "Mehta", "Nair", "Khan", "Das", "Reddy", "Joshi", "Chatterjee", "Kapoor", "Bose", "Jain" };
        return names[(i - 1) % names.length];
    }

    private static long insertAddress(Connection conn, int i, Random rnd) throws SQLException {
        Address a = new Address();
        a.setStreet1("House " + (10 + i) + ", Demo Street");
        a.setStreet2("Near City Park");
        a.setCity(demoCity(i));
        a.setState(demoState(i));
        a.setCountry("India");
        a.setPincode(String.format(Locale.ROOT, "%06d", 100000 + rnd.nextInt(899999)));

        String sql = "INSERT INTO address (street1, street2, city, state, country, pincode, created_at, updated_at) VALUES (?,?,?,?,?,?, NOW(), NOW())";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, a.getStreet1());
            ps.setString(2, a.getStreet2());
            ps.setString(3, a.getCity());
            ps.setString(4, a.getState());
            ps.setString(5, a.getCountry());
            ps.setString(6, a.getPincode());
            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) return rs.getLong(1);
                }
            }
        }
        return -1L;
    }

    private static long insertStarterMedication(Connection conn, long memberId, MedicationDAO medicationDAO, int i) throws SQLException {
        Medication m = new Medication();
        m.setMemberId(memberId);
        m.setName((i % 2 == 0) ? "Vitamin D3" : "Metformin");
        m.setStrength((i % 2 == 0) ? "1000 IU" : "500 mg");
        m.setForm("Tablet");
        m.setRoute("Oral");
        m.setDose("1 tab");
        m.setInstructions("After food");
        m.setPrn(false);
        m.setStartDate(LocalDate.now().minusDays(7));
        m.setEndDate(LocalDate.now().plusDays(30));
        m.setTotalQuantity(60);
        m.setRemainingQuantity(60);
        m.setDayMask("1111111");
        m.setPrescriptionId(null);
        m.setHealthIssueId(null);
        return medicationDAO.insert(conn, m);
    }

    private static void seedDoseTimes(Connection conn, MedicationDoseTimeDAO doseTimeDAO, long medicationId) throws SQLException {
        // Create common schedule times that show up in TodaySchedulePanel
        List<LocalTime> times = new ArrayList<>();
        times.add(LocalTime.of(8, 0));
        times.add(LocalTime.of(20, 0));
        // Replace all (idempotent-ish)
        doseTimeDAO.replaceAll(conn, medicationId, times);
    }

    private static String demoCity(int i) {
        String[] c = { "Bengaluru", "Hyderabad", "Pune", "Chennai", "Kolkata", "Delhi", "Mumbai", "Ahmedabad" };
        return c[(i - 1) % c.length];
    }

    private static String demoState(int i) {
        String[] s = { "Karnataka", "Telangana", "Maharashtra", "Tamil Nadu", "West Bengal", "Delhi", "Maharashtra", "Gujarat" };
        return s[(i - 1) % s.length];
    }
}
