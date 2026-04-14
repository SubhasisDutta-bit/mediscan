package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.PrescriptionMedicine;

/**
 * DAO for managing prescription medicine records
 * Handles medicines within a prescription
 */
public class PrescriptionMedicineDAO {
    
    /**
     * List all medicines for a prescription
     */
    public List<PrescriptionMedicine> listByPrescription(long prescriptionId) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return listByPrescription(c, prescriptionId);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionMedicineDAO.listByPrescription failed", e);
        }
    }

    /**
     * Find prescription medicine by ID
     */
    public PrescriptionMedicine findById(long id) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return findById(c, id);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionMedicineDAO.findById failed", e);
        }
    }

    /**
     * Insert new prescription medicine
     */
    public long insert(PrescriptionMedicine pm) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return insert(c, pm);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionMedicineDAO.insert failed", e);
        }
    }

    /**
     * Update existing prescription medicine
     */
    public int update(PrescriptionMedicine pm) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return update(c, pm);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionMedicineDAO.update failed", e);
        }
    }

    /**
     * Delete prescription medicine
     */
    public int delete(long id) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return delete(c, id);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionMedicineDAO.delete failed", e);
        }
    }

    /**
     * Delete all medicines for a prescription
     */
    public int deleteByPrescription(long prescriptionId) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return deleteByPrescription(c, prescriptionId);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionMedicineDAO.deleteByPrescription failed", e);
        }
    }
    
    /**
     * Insert or update prescription medicine using ON CONFLICT upsert
     * Performs an upsert on prescription_medicine table. On conflict (id), 
     * updates all fields except id and prescription_id.
     * 
     * Fields used: id, prescription_id, medicine_name, strength, form, dose, frequency, 
     * duration_days, duration_text, route, instructions, notes, price_per_unit.
     * 
     * @param med The prescription medicine to insert or update
     * @return The ID of the prescription medicine
     */
    public long insertOrUpdate(PrescriptionMedicine med) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return insertOrUpdate(c, med);
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionMedicineDAO.insertOrUpdate failed", e);
        }
    }
    
    /**
     * Insert or update prescription medicine with transaction using ON CONFLICT upsert
     * Uses PostgreSQL ON CONFLICT syntax to perform upsert operation.
     * On conflict (id), updates all fields except id and prescription_id.
     * 
     * @param conn The database connection
     * @param med The prescription medicine to insert or update
     * @return The ID of the prescription medicine
     * @throws SQLException If a database error occurs
     */
    public long insertOrUpdate(Connection conn, PrescriptionMedicine med) throws SQLException {
        // For MySQL compatibility, avoid Postgres ON CONFLICT syntax.
        // If ID is provided, try an UPDATE first; if no rows updated, perform INSERT.
        boolean hasPrice = tableHasColumn(conn, "prescription_medicine", "price_per_unit");
        if (med.getId() != null && med.getId() > 0) {
            String upd = "UPDATE prescription_medicine SET medicine_name=?, strength=?, form=?, dose=?, frequency=?, " +
                         "duration_days=?, duration_text=?, route=?, instructions=?, notes=? "
                         + (hasPrice ? ", price_per_unit=? " : " ")
                         + ", updated_at=now() WHERE id=?";
            try (PreparedStatement ps = conn.prepareStatement(upd)) {
                int i = 1;
                ps.setString(i++, med.getMedicineName());
                setNullableString(ps, i++, med.getStrength());
                setNullableString(ps, i++, med.getForm());
                setNullableString(ps, i++, med.getDose());
                ps.setString(i++, med.getFrequency());
                setNullableInteger(ps, i++, med.getDurationDays());
                setNullableString(ps, i++, med.getDurationText());
                setNullableString(ps, i++, med.getRoute());
                setNullableString(ps, i++, med.getInstructions());
                setNullableString(ps, i++, med.getNotes());
                if (hasPrice) setNullableDouble(ps, i++, med.getPricePerUnit());
                ps.setLong(i++, med.getId());
                int updated = ps.executeUpdate();
                if (updated > 0) return med.getId();
                // fall through to insert if update affected 0 rows
            }
        }

        // Insert new record and return generated id
        String ins = "INSERT INTO prescription_medicine(prescription_id, medicine_name, strength, form, dose, " +
                     "frequency, duration_days, duration_text, route, instructions, notes" + (hasPrice ? ", price_per_unit) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)" : ") VALUES (?,?,?,?,?,?,?,?,?,?,?)");
        try (PreparedStatement ps = conn.prepareStatement(ins, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            if (hasPrice) bind(ps, med);
            else {
                // bind without price column
                int i = 1;
                ps.setLong(i++, med.getPrescriptionId());
                ps.setString(i++, med.getMedicineName());
                setNullableString(ps, i++, med.getStrength());
                setNullableString(ps, i++, med.getForm());
                setNullableString(ps, i++, med.getDose());
                ps.setString(i++, med.getFrequency());
                setNullableInteger(ps, i++, med.getDurationDays());
                setNullableString(ps, i++, med.getDurationText());
                setNullableString(ps, i++, med.getRoute());
                setNullableString(ps, i++, med.getInstructions());
                setNullableString(ps, i++, med.getNotes());
            }
            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        long id = rs.getLong(1);
                        med.setId(id);
                        return id;
                    }
                }
            }
            throw new SQLException("INSERT failed: no ID returned");
        }
    }

    /* ========== Transaction-friendly methods ========== */

    public List<PrescriptionMedicine> listByPrescription(Connection conn, long prescriptionId) throws SQLException {
        boolean hasPrice = tableHasColumn(conn, "prescription_medicine", "price_per_unit");
        String sql = "SELECT id, prescription_id, medicine_name, strength, form, dose, " +
                     "frequency, duration_days, duration_text, route, instructions, notes " +
                     (hasPrice ? ", price_per_unit, created_at, updated_at " : ", created_at, updated_at ") +
                     "FROM prescription_medicine WHERE prescription_id = ? ORDER BY created_at";
        List<PrescriptionMedicine> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, prescriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(map(rs));
                }
            }
        }
        return out;
    }

    public PrescriptionMedicine findById(Connection conn, long id) throws SQLException {
        boolean hasPrice = tableHasColumn(conn, "prescription_medicine", "price_per_unit");
        String sql = "SELECT id, prescription_id, medicine_name, strength, form, dose, " +
                     "frequency, duration_days, duration_text, route, instructions, notes " +
                     (hasPrice ? ", price_per_unit, created_at, updated_at " : ", created_at, updated_at ") +
                     "FROM prescription_medicine WHERE id = ?";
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

    public long insert(Connection conn, PrescriptionMedicine pm) throws SQLException {
        boolean hasPrice = tableHasColumn(conn, "prescription_medicine", "price_per_unit");
        String sql = "INSERT INTO prescription_medicine(prescription_id, medicine_name, strength, form, dose, " +
                     "frequency, duration_days, duration_text, route, instructions, notes" + (hasPrice ? ", price_per_unit) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)" : ") VALUES (?,?,?,?,?,?,?,?,?,?,?)");
        try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            if (hasPrice) bind(ps, pm);
            else {
                int i = 1;
                ps.setLong(i++, pm.getPrescriptionId());
                ps.setString(i++, pm.getMedicineName());
                setNullableString(ps, i++, pm.getStrength());
                setNullableString(ps, i++, pm.getForm());
                setNullableString(ps, i++, pm.getDose());
                ps.setString(i++, pm.getFrequency());
                setNullableInteger(ps, i++, pm.getDurationDays());
                setNullableString(ps, i++, pm.getDurationText());
                setNullableString(ps, i++, pm.getRoute());
                setNullableString(ps, i++, pm.getInstructions());
                setNullableString(ps, i++, pm.getNotes());
            }
            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    return rs.next() ? rs.getLong(1) : -1L;
                }
            }
            return -1L;
        }
    }

    public int update(Connection conn, PrescriptionMedicine pm) throws SQLException {
        boolean hasPrice = tableHasColumn(conn, "prescription_medicine", "price_per_unit");
        String sql = "UPDATE prescription_medicine SET " +
                 "medicine_name=?, strength=?, form=?, dose=?, frequency=?, " +
                 "duration_days=?, duration_text=?, route=?, instructions=?, notes=? "
                     + (hasPrice ? ", price_per_unit=? " : " ")
                     + ", updated_at=now() WHERE id=? AND prescription_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, pm.getMedicineName());
            setNullableString(ps, i++, pm.getStrength());
            setNullableString(ps, i++, pm.getForm());
            setNullableString(ps, i++, pm.getDose());
            ps.setString(i++, pm.getFrequency());
            setNullableInteger(ps, i++, pm.getDurationDays());
            setNullableString(ps, i++, pm.getDurationText());
            setNullableString(ps, i++, pm.getRoute());
            setNullableString(ps, i++, pm.getInstructions());
            setNullableString(ps, i++, pm.getNotes());
            if (hasPrice) setNullableDouble(ps, i++, pm.getPricePerUnit());
            ps.setLong(i++, pm.getId());
            ps.setLong(i++, pm.getPrescriptionId());
            return ps.executeUpdate();
        }
    }

    public int delete(Connection conn, long id) throws SQLException {
        String sql = "DELETE FROM prescription_medicine WHERE id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate();
        }
    }

    public int deleteByPrescription(Connection conn, long prescriptionId) throws SQLException {
        String sql = "DELETE FROM prescription_medicine WHERE prescription_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, prescriptionId);
            return ps.executeUpdate();
        }
    }

    /* ========== Helpers ========== */

    private void bind(PreparedStatement ps, PrescriptionMedicine pm) throws SQLException {
        int i = 1;
        ps.setLong(i++, pm.getPrescriptionId());
        ps.setString(i++, pm.getMedicineName());
        setNullableString(ps, i++, pm.getStrength());
        setNullableString(ps, i++, pm.getForm());
        setNullableString(ps, i++, pm.getDose());
        ps.setString(i++, pm.getFrequency());
        setNullableInteger(ps, i++, pm.getDurationDays());
        setNullableString(ps, i++, pm.getDurationText());
        setNullableString(ps, i++, pm.getRoute());
        setNullableString(ps, i++, pm.getInstructions());
        setNullableString(ps, i++, pm.getNotes());
        setNullableDouble(ps, i++, pm.getPricePerUnit());
    }

    private PrescriptionMedicine map(ResultSet rs) throws SQLException {
        PrescriptionMedicine pm = new PrescriptionMedicine();
        pm.setId(rs.getLong("id"));
        pm.setPrescriptionId(rs.getLong("prescription_id"));
        pm.setMedicineName(rs.getString("medicine_name"));
        pm.setStrength(rs.getString("strength"));
        pm.setForm(rs.getString("form"));
        pm.setDose(rs.getString("dose"));
        pm.setFrequency(rs.getString("frequency"));
        
        Object dd = rs.getObject("duration_days");
        pm.setDurationDays(dd != null ? ((Number) dd).intValue() : null);
        
        pm.setDurationText(rs.getString("duration_text"));
        pm.setRoute(rs.getString("route"));
        pm.setInstructions(rs.getString("instructions"));
        pm.setNotes(rs.getString("notes"));
        
        Object price = rs.getObject("price_per_unit");
        pm.setPricePerUnit(price != null ? ((Number) price).doubleValue() : null);
        
        java.sql.Timestamp ca = rs.getTimestamp("created_at");
        pm.setCreatedAt(ca != null ? ca.toInstant() : null);
        
        java.sql.Timestamp ua = rs.getTimestamp("updated_at");
        pm.setUpdatedAt(ua != null ? ua.toInstant() : null);
        
        return pm;
    }

    private void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value != null && !value.trim().isEmpty()) {
            ps.setString(index, value);
        } else {
            ps.setNull(index, Types.VARCHAR);
        }
    }

    private void setNullableInteger(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value != null) {
            ps.setInt(index, value);
        } else {
            ps.setNull(index, Types.INTEGER);
        }
    }

    private void setNullableDouble(PreparedStatement ps, int index, Double value) throws SQLException {
        if (value != null) {
            ps.setDouble(index, value);
        } else {
            ps.setNull(index, Types.DECIMAL);
        }
    }

    private boolean tableHasColumn(Connection conn, String tableName, String columnName) {
        try {
            java.sql.DatabaseMetaData md = conn.getMetaData();
            String catalog = null;
            try { catalog = conn.getCatalog(); } catch (Throwable ignore) {}
            String schema = null;
            try { schema = conn.getSchema(); } catch (Throwable ignore) {}
            java.sql.ResultSet cols = md.getColumns(catalog, schema, tableName.toUpperCase(), columnName.toUpperCase());
            boolean exists = cols.next();
            cols.close();
            if (exists) return true;
            cols = md.getColumns(catalog, schema, tableName, columnName);
            exists = cols.next();
            cols.close();
            return exists;
        } catch (SQLException e) {
            return false;
        }
    }
}

