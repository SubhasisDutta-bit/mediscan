package com.mediscan.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.Prescription;

/**
 * DAO for managing prescription records Handles CRUD operations for
 * prescription metadata and binary data (images/files)
 */
public class PrescriptionDAO {

    /**
     * List all prescriptions for a member
     */
    public List<Prescription> listByMember(long memberId) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return listByMember(c, memberId);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionDAO.listByMember failed", e);
        }
    }

    /**
     * List prescriptions for a member with optional date range filter
     */
    public List<Prescription> listByMember(long memberId, LocalDate fromDate, LocalDate toDate) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return listByMember(c, memberId, fromDate, toDate);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionDAO.listByMember failed", e);
        }
    }

    /**
     * Find prescription by ID
     */
    public Prescription findById(long id) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return findById(c, id);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionDAO.findById failed", e);
        }
    }

    /**
     * Insert new prescription
     */
    public long insert(Prescription p) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return insert(c, p);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionDAO.insert failed", e);
        }
    }

    /**
     * Update existing prescription
     */
    public int update(Prescription p) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return update(c, p);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionDAO.update failed", e);
        }
    }

    /**
     * Delete prescription
     */
    public int delete(long id) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return delete(c, id);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionDAO.delete failed", e);
        }
    }

    /* ========== Transaction-friendly methods ========== */

    public List<Prescription> listByMember(Connection conn, long memberId) throws SQLException {
        String sql = "SELECT id, member_id, doctor_name, prescription_date, clinic_hospital, "
                + "diagnosis, notes, image_mime_type, file_mime_type, "
                     "created_at, updated_at " +
                + "FROM prescription WHERE member_id = ? ORDER BY prescription_date DESC, created_at DESC";
        List<Prescription> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(map(rs));
                }
            }
        }
        return out;
    }

    public List<Prescription> listByMember(Connection conn, long memberId, LocalDate fromDate, LocalDate toDate)
            throws SQLException {
        String sql = "SELECT id, member_id, doctor_name, prescription_date, clinic_hospital, "
                + "diagnosis, notes, image_mime_type, file_mime_type, " + "created_at, updated_at "
                + "FROM prescription WHERE member_id = ? " + "AND prescription_date >= ? AND prescription_date <= ? "
                + "ORDER BY prescription_date DESC";
        List<Prescription> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, memberId);
            ps.setDate(2, Date.valueOf(fromDate));
            ps.setDate(3, Date.valueOf(toDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(map(rs));
                }
            }
        }
        return out;
    }

    public Prescription findById(Connection conn, long id) throws SQLException {
        String sql = "SELECT id, member_id, doctor_name, prescription_date, clinic_hospital, "
                + "diagnosis, notes, image_mime_type, file_mime_type, " + "created_at, updated_at "
                + "FROM prescription WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }
        }
        return null;
    }

    public long insert(Connection conn, Prescription p) throws SQLException {
        String sql = "INSERT INTO prescription(member_id, doctor_name, prescription_date, clinic_hospital, "
                + "diagnosis, notes, prescription_image, image_mime_type, prescription_file, file_mime_type) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            bindInsert(ps, p);
            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    return rs.next() ? rs.getLong(1) : -1L;
                }
            }
            return -1L;
        } catch (SQLException ex) {
            // If table does not exist, create it and retry once
            String sqlState = ex.getSQLState();
            String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
            if ("42P01".equalsIgnoreCase(sqlState) || msg.contains("relation \"prescription\" does not exist")) {
                createPrescriptionTablesIfMissing(conn);
                // retry once
                try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
                    bind(ps, p);
                    int affected = ps.executeUpdate();
                    if (affected > 0) {
                        try (ResultSet rs = ps.getGeneratedKeys()) {
                            return rs.next() ? rs.getLong(1) : -1L;
                        }
                    }
                    return -1L;
                }
            }
            throw ex;
        }
    }

    public int update(Connection conn, Prescription p) throws SQLException {
        String sql = "UPDATE prescription SET "
                + "doctor_name=?, prescription_date=?, clinic_hospital=?, diagnosis=?, notes=?, "
                + "prescription_image=?, image_mime_type=?, prescription_file=?, file_mime_type=?, "
                + "updated_at=now() " + "WHERE id=? AND member_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindUpdate(ps, p);
            ps.setLong(10, p.getId());
            ps.setLong(11, p.getMemberId());
            return ps.executeUpdate();
        }
    }

    public int delete(Connection conn, long id) throws SQLException {
        String sql = "DELETE FROM prescription WHERE id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate();
        }
    }

    /**
     * Load prescription image from database
     */
    public byte[] loadImage(long id) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            String sql = "SELECT prescription_image FROM prescription WHERE id=?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getBytes("prescription_image");
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionDAO.loadImage failed", e);
        }
        return null;
    }

    /**
     * Load prescription file from database
     */
    public byte[] loadFile(long id) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            String sql = "SELECT prescription_file FROM prescription WHERE id=?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getBytes("prescription_file");
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionDAO.loadFile failed", e);
        }
        return null;
    }

    /* ========== Helpers ========== */

    private void bindInsert(PreparedStatement ps, Prescription p) throws SQLException {
        int i = 1;
        ps.setLong(i++, p.getMemberId());
        ps.setString(i++, p.getDoctorName());
        setNullableDate(ps, i++, p.getPrescriptionDate());
        setNullableString(ps, i++, p.getClinicHospital());
        setNullableString(ps, i++, p.getDiagnosis());
        setNullableString(ps, i++, p.getNotes());

        if (p.getPrescriptionImage() != null && p.getPrescriptionImage().length > 0) {
            ps.setBytes(i++, p.getPrescriptionImage());
        } else {
            ps.setNull(i++, Types.BINARY);
        }
        setNullableString(ps, i++, p.getImageMimeType());

        if (p.getPrescriptionFile() != null && p.getPrescriptionFile().length > 0) {
            ps.setBytes(i++, p.getPrescriptionFile());
        } else {
            ps.setNull(i++, Types.BINARY);
        }
        setNullableString(ps, i++, p.getFileMimeType());
    }

    private void bind(PreparedStatement ps, Prescription p) throws SQLException {
        int i = 1;
        ps.setLong(i++, p.getMemberId());
        ps.setString(i++, p.getDoctorName());
        setNullableDate(ps, i++, p.getPrescriptionDate());
        setNullableString(ps, i++, p.getClinicHospital());
        setNullableString(ps, i++, p.getDiagnosis());
        setNullableString(ps, i++, p.getNotes());

        if (p.getPrescriptionImage() != null && p.getPrescriptionImage().length > 0) {
            ps.setBytes(i++, p.getPrescriptionImage());
        } else {
            ps.setNull(i++, Types.BINARY);
        }
        setNullableString(ps, i++, p.getImageMimeType());

        if (p.getPrescriptionFile() != null && p.getPrescriptionFile().length > 0) {
            ps.setBytes(i++, p.getPrescriptionFile());
        } else {
            ps.setNull(i++, Types.BINARY);
        }
        setNullableString(ps, i++, p.getFileMimeType());

        ps.setString(i++, p.getStatus() != null ? p.getStatus() : "ACTIVE");
        if (p.getHealthIssueId() != null)
            ps.setLong(i++, p.getHealthIssueId());
        else
            ps.setNull(i++, Types.BIGINT);
    }

    private void bindUpdate(PreparedStatement ps, Prescription p) throws SQLException {
        int i = 1;
        ps.setString(i++, p.getDoctorName());
        setNullableDate(ps, i++, p.getPrescriptionDate());
        setNullableString(ps, i++, p.getClinicHospital());
        setNullableString(ps, i++, p.getDiagnosis());
        setNullableString(ps, i++, p.getNotes());

        if (p.getPrescriptionImage() != null && p.getPrescriptionImage().length > 0) {
            ps.setBytes(i++, p.getPrescriptionImage());
        } else {
            ps.setNull(i++, Types.BINARY);
        }
        setNullableString(ps, i++, p.getImageMimeType());

        if (p.getPrescriptionFile() != null && p.getPrescriptionFile().length > 0) {
            ps.setBytes(i++, p.getPrescriptionFile());
        } else {
            ps.setNull(i++, Types.BINARY);
        }
        setNullableString(ps, i++, p.getFileMimeType());
    }

    private void setNullableDate(PreparedStatement ps, int index, java.time.LocalDate date) throws SQLException {
        if (date != null) {
            ps.setDate(index, Date.valueOf(date));
        } else {
            ps.setNull(index, Types.DATE);
        }
    }

    private Prescription map(ResultSet rs) throws SQLException {
        Prescription p = new Prescription();
        p.setId(rs.getLong("id"));
        p.setMemberId(rs.getLong("member_id"));

        // Handle doctor_id dynamically (might not be present in old queries if not
        // updated)
        try {
            long docId = rs.getLong("doctor_id");
            if (!rs.wasNull())
                p.setDoctorId(docId);
        } catch (SQLException ignore) {
        }

        p.setDoctorName(rs.getString("doctor_name"));

        Date pd = rs.getDate("prescription_date");
        p.setPrescriptionDate(pd != null ? pd.toLocalDate() : null);

        p.setClinicHospital(rs.getString("clinic_hospital"));
        p.setDiagnosis(rs.getString("diagnosis"));
        p.setNotes(rs.getString("notes"));
        p.setImageMimeType(rs.getString("image_mime_type"));
        p.setFileMimeType(rs.getString("file_mime_type"));

        java.sql.Timestamp ca = rs.getTimestamp("created_at");
        p.setCreatedAt(ca != null ? ca.toInstant() : null);

        java.sql.Timestamp ua = rs.getTimestamp("updated_at");
        p.setUpdatedAt(ua != null ? ua.toInstant() : null);

        try {
            String status = rs.getString("status");
            if (status != null)
                p.setStatus(status);

            long issueId = rs.getLong("health_issue_id");
            if (!rs.wasNull())
                p.setHealthIssueId(issueId);
        } catch (SQLException ignore) {
        }

        return p;
    }

    private void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value != null && !value.trim().isEmpty()) {
            ps.setString(index, value);
        } else {
            ps.setNull(index, Types.VARCHAR);
        }
    }

    /**
     * Create prescription and prescription_medicine tables if they do not exist.
     * This is a safety net so users can continue without running migrations
     * manually.
     */
    private void createPrescriptionTablesIfMissing(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            // MySQL-compatible DDL
            st.execute("CREATE TABLE IF NOT EXISTS prescription (" + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                    + "member_id BIGINT NOT NULL, " + "doctor_id BIGINT, " + "doctor_name VARCHAR(200), "
                    + "prescription_date DATE NOT NULL, " + "clinic_hospital VARCHAR(200), " + "diagnosis TEXT, "
                    + "notes TEXT, " + "prescription_image LONGBLOB, " + "image_mime_type VARCHAR(50), "
                    + "prescription_file LONGBLOB, " + "file_mime_type VARCHAR(50), "
                    + "status VARCHAR(20) DEFAULT 'ACTIVE', " + "health_issue_id BIGINT, "
                    + "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                    + "updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            // foreign key may be added separately if user_member exists
            try {
                st.execute(
                        "ALTER TABLE prescription ADD CONSTRAINT fk_prescription_member FOREIGN KEY (member_id) REFERENCES user_member(id) ON DELETE CASCADE");
            } catch (SQLException ignored) {
                // ignore if fk cannot be created (table missing) - schema creation is best done
                // via provided SQL files
            }

            st.execute("CREATE TABLE IF NOT EXISTS prescription_medicine (" + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                    + "prescription_id BIGINT NOT NULL, " + "medicine_name VARCHAR(200) NOT NULL, "
                    + "strength VARCHAR(100), " + "form VARCHAR(50), " + "dose VARCHAR(100), "
                    + "frequency VARCHAR(100), " + "duration_days INT, " + "duration_text VARCHAR(100), "
                    + "route VARCHAR(50), " + "instructions TEXT, " + "notes TEXT, "
                    + "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                    + "updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            try {
                st.execute(
                        "ALTER TABLE prescription_medicine ADD CONSTRAINT fk_pm_prescription FOREIGN KEY (prescription_id) REFERENCES prescription(id) ON DELETE CASCADE");
            } catch (SQLException ignored) {
                // ignore if fk cannot be created
            }

            // Index creation (attempt; ignore errors)
            try {
                st.execute("CREATE INDEX idx_prescription_member_date ON prescription(member_id, prescription_date)");
            } catch (SQLException ignored) {
            }
            try {
                st.execute("CREATE INDEX idx_prescription_doctor ON prescription(doctor_name)");
            } catch (SQLException ignored) {
            }
            try {
                st.execute("CREATE INDEX idx_pm_prescription ON prescription_medicine(prescription_id)");
            } catch (SQLException ignored) {
            }
            try {
                st.execute("CREATE INDEX idx_pm_medicine_name ON prescription_medicine(medicine_name)");
            } catch (SQLException ignored) {
            }
        }
    }
}
