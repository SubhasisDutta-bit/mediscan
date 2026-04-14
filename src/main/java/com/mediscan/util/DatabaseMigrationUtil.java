package com.mediscan.util;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import com.mediscan.db.DBConnection;

/**
 * Utility to check and apply database migrations automatically on startup.
 */
public class DatabaseMigrationUtil {

    private static boolean columnExists(Connection conn, String tableName, String columnName) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        // Try both upper and lower case for compatibility
        try (ResultSet rs = meta.getColumns(null, null, tableName, columnName)) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = meta.getColumns(null, null, tableName.toUpperCase(), columnName.toUpperCase())) {
            return rs.next();
        }
    }

    private static boolean tableExists(Connection conn, String tableName) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(null, null, tableName, new String[]{"TABLE"})) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = meta.getTables(null, null, tableName.toUpperCase(), new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    /**
     * Ensures prescription_medicine table has required columns.
     * Uses MySQL-compatible SQL syntax (DOUBLE not DOUBLE PRECISION).
     */
    public static void ensurePrescriptionMedicineColumns() {
        try (Connection conn = DBConnection.getInstance().getConnection()) {

            if (!tableExists(conn, "prescription_medicine")) {
                System.out.println("[MIGRATION] prescription_medicine table not found — skipping column check");
                return;
            }

            boolean priceExists    = columnExists(conn, "prescription_medicine", "price_per_unit");
            boolean strengthExists = columnExists(conn, "prescription_medicine", "strength");

            if (!priceExists || !strengthExists) {
                System.out.println("[MIGRATION] Adding missing columns to prescription_medicine...");
                boolean origAutoCommit = conn.getAutoCommit();
                try {
                    conn.setAutoCommit(false);
                    try (Statement stmt = conn.createStatement()) {
                        if (!priceExists) {
                            // FIX: MySQL uses DOUBLE, not DOUBLE PRECISION
                            stmt.execute("ALTER TABLE prescription_medicine ADD COLUMN price_per_unit DOUBLE");
                            System.out.println("[MIGRATION] Added price_per_unit column");
                        }
                        if (!strengthExists) {
                            stmt.execute("ALTER TABLE prescription_medicine ADD COLUMN strength VARCHAR(100)");
                            System.out.println("[MIGRATION] Added strength column");
                        }
                        conn.commit();
                        System.out.println("[MIGRATION] Migration completed successfully");
                    } catch (SQLException e) {
                        conn.rollback();
                        System.err.println("[MIGRATION] Error: " + e.getMessage());
                    }
                } finally {
                    conn.setAutoCommit(origAutoCommit);
                }
            } else {
                System.out.println("[MIGRATION] All required columns exist");
            }

        } catch (SQLException e) {
            // Do NOT let migration failure crash the app
            System.err.println("[MIGRATION] Warning — could not check schema: " + e.getMessage());
        }
    }

    /**
     * Adds {@code status} and {@code severity} to {@code health_issue} when missing (older MySQL dumps).
     */
    public static void ensureHealthIssueColumns() {
        try (Connection conn = DBConnection.getInstance().getConnection()) {

            if (!tableExists(conn, "health_issue")) {
                System.out.println("[MIGRATION] health_issue table not found — skipping column check");
                return;
            }

            boolean statusExists = columnExists(conn, "health_issue", "status");
            boolean severityExists = columnExists(conn, "health_issue", "severity");

            if (!statusExists || !severityExists) {
                System.out.println("[MIGRATION] Adding missing columns to health_issue...");
                boolean origAutoCommit = conn.getAutoCommit();
                try {
                    conn.setAutoCommit(false);
                    try (Statement stmt = conn.createStatement()) {
                        if (!statusExists) {
                            stmt.execute("ALTER TABLE health_issue ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE'");
                            System.out.println("[MIGRATION] Added status column");
                        }
                        if (!severityExists) {
                            stmt.execute("ALTER TABLE health_issue ADD COLUMN severity VARCHAR(20) NOT NULL DEFAULT 'MODERATE'");
                            System.out.println("[MIGRATION] Added severity column");
                        }
                        conn.commit();
                        System.out.println("[MIGRATION] health_issue migration completed successfully");
                    } catch (SQLException e) {
                        conn.rollback();
                        System.err.println("[MIGRATION] Error: " + e.getMessage());
                    }
                } finally {
                    conn.setAutoCommit(origAutoCommit);
                }
            } else {
                System.out.println("[MIGRATION] health_issue columns up to date");
            }

        } catch (SQLException e) {
            System.err.println("[MIGRATION] Warning — could not check health_issue schema: " + e.getMessage());
        }
    }

    public static void ensurePrescriptionIdColumns() {
        try (Connection conn = DBConnection.getInstance().getConnection()) {
            boolean origAutoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                try (Statement stmt = conn.createStatement()) {
                    boolean changesMade = false;

                    if (tableExists(conn, "medication")) {
                        if (!columnExists(conn, "medication", "prescription_id")) {
                            stmt.execute("ALTER TABLE medication ADD COLUMN prescription_id BIGINT");
                            System.out.println("[MIGRATION] Added prescription_id to medication");
                            changesMade = true;
                        }
                    }

                    if (tableExists(conn, "health_issue")) {
                        if (!columnExists(conn, "health_issue", "prescription_id")) {
                            stmt.execute("ALTER TABLE health_issue ADD COLUMN prescription_id BIGINT");
                            System.out.println("[MIGRATION] Added prescription_id to health_issue");
                            changesMade = true;
                        }
                    }

                    if (changesMade) {
                        conn.commit();
                        System.out.println("[MIGRATION] prescription_id columns added successfully");
                    } else {
                        System.out.println("[MIGRATION] prescription_id columns up to date");
                    }
                } catch (SQLException e) {
                    conn.rollback();
                    System.err.println("[MIGRATION] Error: " + e.getMessage());
                }
            } finally {
                conn.setAutoCommit(origAutoCommit);
            }
        } catch (SQLException e) {
            System.err.println("[MIGRATION] Warning — could not check prescription_id schema: " + e.getMessage());
        }
    }

    public static void runMigrations() {
        System.out.println("[MIGRATION] Checking database schema...");
        try {
            ensurePrescriptionMedicineColumns();
            ensureHealthIssueColumns();
            ensurePrescriptionIdColumns();
        } catch (Exception e) {
            // Migration errors must never prevent app from starting
            System.err.println("[MIGRATION] Non-fatal migration error: " + e.getMessage());
        }
    }
}
