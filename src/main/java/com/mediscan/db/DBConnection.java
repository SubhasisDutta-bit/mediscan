package com.mediscan.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * DBConnection provides a simple singleton that reads DB config from
 * `db.properties`. When the primary DB is unreachable and
 * `db.fallbackToMemory=true` is set, an in-memory H2 database is created and
 * bootstrapped from `sql/h2-initial-schema.sql`.
 */
public class DBConnection {
    private static DBConnection instance;

    private String url;
    private String username;
    private String password;
    private String driver;
    private boolean fallbackToMemory = false;
    private volatile boolean h2Initialized = false;

    private DBConnection() {
        loadProperties();
        // Do not eagerly fail here if driver is not present; callers may choose
        // fallback
        try {
            if (driver != null && !driver.isBlank())
                Class.forName(driver);
        } catch (ClassNotFoundException ignored) {
            // driver may not be present in dev fallback scenarios
        }
    }

    public static synchronized DBConnection getInstance() {
        if (instance == null)
            instance = new DBConnection();
        return instance;
    }

    public Connection getConnection() throws SQLException {
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException ex) {
            if (fallbackToMemory) {
                System.out
                        .println("[DB] Primary DB unreachable; falling back to in-memory H2 DB for local development");
                try {
                    Class.forName("org.h2.Driver");
                } catch (ClassNotFoundException e) {
                    throw new RuntimeException("H2 driver not found on classpath", e);
                }

                // Use a file-backed H2 database under ./data to persist data across restarts
                Path dataDir = Paths.get(System.getProperty("user.dir"), "data");
                try {
                    if (!Files.exists(dataDir))
                        Files.createDirectories(dataDir);
                } catch (Exception e) {
                    System.out.println(
                            "[DB] Warning: failed to create data directory for H2 fallback: " + e.getMessage());
                }
                String dbFile = dataDir.resolve("mediscan").toString();
                String h2Url = "jdbc:h2:file:" + dbFile + ";DB_CLOSE_ON_EXIT=FALSE";
                String h2User = "sa";
                String h2Pass = "";
                Connection conn = DriverManager.getConnection(h2Url, h2User, h2Pass);

                if (!h2Initialized) {
                    synchronized (this) {
                        if (!h2Initialized) {
                            try {
                                initializeH2Schema(conn);
                            } catch (Exception e) {
                                System.err.println("[DB] Failed to initialize H2 schema: " + e.getMessage());
                            }
                            h2Initialized = true;
                        }
                    }
                }
                return conn;
            }
            throw ex;
        }
    }

    /**
     * Initialize H2 schema using a deterministic baseline then any other scripts.
     */
    private void initializeH2Schema(Connection conn) {
        Path sqlDir = Paths.get(System.getProperty("user.dir"), "sql");
        if (!Files.exists(sqlDir) || !Files.isDirectory(sqlDir)) {
            System.out.println("[DB] No sql/ folder found at " + sqlDir + ", skipping H2 schema initialization");
            return;
        }

        // Execute baseline file first
        Path baseline = sqlDir.resolve("h2-initial-schema.sql");
        try (Statement st = conn.createStatement()) {
            if (Files.exists(baseline)) {
                String sql = Files.lines(baseline).collect(Collectors.joining(System.lineSeparator()));
                for (String part : sql.split(";")) {
                    String trimmed = part.trim();
                    if (trimmed.isEmpty())
                        continue;
                    try {
                        st.execute(trimmed);
                    } catch (SQLException ex) {
                        System.out.println("[DB] Warning executing baseline: " + ex.getMessage());
                    }
                }
                System.out.println("[DB] Executed " + baseline.getFileName());
            }

            // Then other sql files
            Files.list(sqlDir)
                    .filter(p -> p.toString().toLowerCase().endsWith(".sql")
                            && !p.getFileName().toString().equalsIgnoreCase("h2-initial-schema.sql"))
                    .sorted().forEach(p -> {
                        try {
                            String sql = Files.lines(p).collect(Collectors.joining(System.lineSeparator()));
                            for (String part : sql.split(";")) {
                                String trimmed = part.trim();
                                if (trimmed.isEmpty())
                                    continue;
                                try {
                                    st.execute(trimmed);
                                } catch (SQLException ex) {
                                    System.out.println(
                                            "[DB] Warning executing " + p.getFileName() + ": " + ex.getMessage());
                                }
                            }
                            System.out.println("[DB] Executed " + p.getFileName());
                        } catch (Exception e) {
                            System.err.println(
                                    "[DB] Failed reading/executing " + p.getFileName() + ": " + e.getMessage());
                        }
                    });

            // Safe ALTERs for prescription columns (ignored if missing)
            String[] alters = new String[] { "ALTER TABLE prescription ADD doctor_name VARCHAR(200)",
                    "ALTER TABLE prescription ADD prescription_date DATE",
                    "ALTER TABLE prescription ADD clinic_hospital VARCHAR(200)",
                    "ALTER TABLE prescription ADD diagnosis CLOB", "ALTER TABLE prescription ADD notes CLOB",
                    "ALTER TABLE prescription ADD prescription_image BLOB",
                    "ALTER TABLE prescription ADD image_mime_type VARCHAR(50)",
                    "ALTER TABLE prescription ADD prescription_file BLOB",
                    "ALTER TABLE prescription ADD file_mime_type VARCHAR(50)",
                    "ALTER TABLE medication ADD prescription_id BIGINT",
                    "ALTER TABLE health_issue ADD prescription_id BIGINT" };
            for (String a : alters) {
                try {
                    st.execute(a);
                    System.out.println("[DB] Applied: " + a);
                } catch (SQLException ignore) {
                }
            }

            // Ensure core tables/columns via metadata
            try {
                ensureCoreSchema(conn);
            } catch (Exception ex) {
                System.out.println("[DB] Warning ensureCoreSchema: " + ex.getMessage());
            }

        } catch (Exception e) {
            System.err.println("[DB] initializeH2Schema failed: " + e.getMessage());
        }
    }

    private void ensureCoreSchema(Connection conn) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        try (Statement st = conn.createStatement()) {
            if (!tableExists(md, "MEDICATION")) {
                try {
                    st.execute("CREATE TABLE medication (" + "id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,"
                            + "member_id BIGINT, name VARCHAR(255), strength VARCHAR(100), form VARCHAR(80),"
                            + "route VARCHAR(80), dose VARCHAR(120), instructions CLOB, is_prn BOOLEAN DEFAULT FALSE,"
                            + "start_date DATE, end_date DATE, health_issue_id BIGINT, price_per_unit DECIMAL(15,4),"
                            + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                            + ")");
                } catch (SQLException ignore) {
                }
            }

            if (!tableExists(md, "HEALTH_ISSUE")) {
                try {
                    st.execute(
                            "CREATE TABLE health_issue (id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, member_id BIGINT, name VARCHAR(255), description CLOB, occurred_at TIMESTAMP, resolved_at TIMESTAMP, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
                } catch (SQLException ignore) {
                }
            }

            if (!tableExists(md, "BMI_RECORD")) {
                try {
                    st.execute(
                            "CREATE TABLE bmi_record (id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, member_id BIGINT, weight_kg DOUBLE, height_cm DOUBLE, bmi DOUBLE, recorded_at TIMESTAMP, notes CLOB)");
                } catch (SQLException ignore) {
                }
            }

            if (!tableExists(md, "PRESCRIPTION_MEDICINE")) {
                try {
                    st.execute(
                            "CREATE TABLE prescription_medicine (id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, prescription_id BIGINT, medicine_name VARCHAR(255), strength VARCHAR(120), form VARCHAR(80), dose VARCHAR(120), frequency VARCHAR(120), duration_days INT, duration_text VARCHAR(255), route VARCHAR(80), instructions CLOB, notes CLOB, price_per_unit DECIMAL(15,4), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
                } catch (SQLException ignore) {
                }
            }

            if (tableExists(md, "PRESCRIPTION")) {
                ensureColumn(md, st, "PRESCRIPTION", "DOCTOR_NAME", "VARCHAR(200)");
                ensureColumn(md, st, "PRESCRIPTION", "PRESCRIPTION_DATE", "DATE");
                ensureColumn(md, st, "PRESCRIPTION", "CLINIC_HOSPITAL", "VARCHAR(200)");
                ensureColumn(md, st, "PRESCRIPTION", "DIAGNOSIS", "CLOB");
                ensureColumn(md, st, "PRESCRIPTION", "PRESCRIPTION_IMAGE", "BLOB");
                ensureColumn(md, st, "PRESCRIPTION", "IMAGE_MIME_TYPE", "VARCHAR(50)");
                ensureColumn(md, st, "PRESCRIPTION", "PRESCRIPTION_FILE", "BLOB");
                ensureColumn(md, st, "PRESCRIPTION", "FILE_MIME_TYPE", "VARCHAR(50)");
            }

            if (tableExists(md, "HEALTH_ISSUE")) {
                ensureColumn(md, st, "HEALTH_ISSUE", "STATUS", "VARCHAR(32) DEFAULT 'ACTIVE'");
                ensureColumn(md, st, "HEALTH_ISSUE", "SEVERITY", "VARCHAR(20) DEFAULT 'MODERATE'");
                ensureColumn(md, st, "HEALTH_ISSUE", "PRESCRIPTION_ID", "BIGINT");
            }

            if (tableExists(md, "MEDICATION")) {
                ensureColumn(md, st, "MEDICATION", "PRESCRIPTION_ID", "BIGINT");
            }
        }
    }

    private boolean tableExists(DatabaseMetaData md, String tableName) throws SQLException {
        try (java.sql.ResultSet rs = md.getTables(null, null, tableName.toUpperCase(), null)) {
            return rs.next();
        }
    }

    private boolean columnExists(DatabaseMetaData md, String tableName, String columnName) throws SQLException {
        try (java.sql.ResultSet rs = md.getColumns(null, null, tableName.toUpperCase(), columnName.toUpperCase())) {
            return rs.next();
        }
    }

    private void ensureColumn(DatabaseMetaData md, Statement st, String tableName, String columnName,
            String columnDef) {
        try {
            if (!columnExists(md, tableName, columnName)) {
                try {
                    st.execute("ALTER TABLE " + tableName + " ADD " + columnName + " " + columnDef);
                } catch (SQLException ignore) {
                }
            }
        } catch (SQLException ignored) {
        }
    }

    private void loadProperties() {
        try (InputStream input = DBConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (input == null)
                throw new RuntimeException("db.properties not found in classpath");
            Properties props = new Properties();
            props.load(input);
            this.url = props.getProperty("db.url");
            this.username = props.getProperty("db.username");
            this.password = props.getProperty("db.password");
            this.driver = props.getProperty("db.driver");
            this.fallbackToMemory = Boolean.parseBoolean(props.getProperty("db.fallbackToMemory", "false"));
        } catch (IOException ex) {
            throw new RuntimeException("Error loading db.properties", ex);
        }
    }

}
