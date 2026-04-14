package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.BmiRecord;

public class BmiRecordDAO {
    private static volatile Boolean bmiCategoryColumnExists;

    private static boolean hasBmiCategoryColumn(Connection conn) {
        Boolean cached = bmiCategoryColumnExists;
        if (cached != null) return cached.booleanValue();
        synchronized (BmiRecordDAO.class) {
            cached = bmiCategoryColumnExists;
            if (cached != null) return cached.booleanValue();
            boolean exists = false;
            try (ResultSet cols = conn.getMetaData().getColumns(null, null, "bmi_record", "bmi_category")) {
                exists = cols.next();
            } catch (SQLException ignore) {
                exists = false;
            }
            if (!exists) {
                try (ResultSet cols = conn.getMetaData().getColumns(null, null, "BMI_RECORD", "BMI_CATEGORY")) {
                    exists = cols.next();
                } catch (SQLException ignore) {
                    exists = false;
                }
            }
            bmiCategoryColumnExists = Boolean.valueOf(exists);
            return exists;
        }
    }
    
    public Long insert(BmiRecord record) throws SQLException {
        String sql = "INSERT INTO bmi_record (member_id, weight_kg, height_cm, bmi, recorded_at, notes) VALUES (?, ?, ?, ?, ?, ?)";
        
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            stmt.setLong(1, record.getMemberId());
            stmt.setDouble(2, record.getWeight());
            stmt.setDouble(3, record.getHeight());
            stmt.setDouble(4, record.getBmi());
            // Use explicit setTimestamp for portability across DB drivers
            if (record.getRecordedAt() != null) {
                stmt.setTimestamp(5, Timestamp.from(record.getRecordedAt()));
            } else {
                stmt.setTimestamp(5, new Timestamp(System.currentTimeMillis()));
            }
            stmt.setString(6, record.getNotes());
            
            int affectedRows = stmt.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Creating BMI record failed, no rows affected.");
            }
            
            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Creating BMI record failed, no ID obtained.");
                }
            }
        }
    }
    
    public boolean update(BmiRecord record) throws SQLException {
        String sql = "UPDATE bmi_record SET weight_kg = ?, height_cm = ?, bmi = ?, recorded_at = ?, notes = ? WHERE id = ?";
        
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setDouble(1, record.getWeight());
            stmt.setDouble(2, record.getHeight());
            stmt.setDouble(3, record.getBmi());
            // Use explicit setTimestamp for portability and correct driver handling
            if (record.getRecordedAt() != null) {
                stmt.setTimestamp(4, Timestamp.from(record.getRecordedAt()));
            } else {
                stmt.setTimestamp(4, new Timestamp(System.currentTimeMillis()));
            }
            stmt.setString(5, record.getNotes());
            stmt.setLong(6, record.getId());
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    public boolean delete(Long id) throws SQLException {
        String sql = "DELETE FROM bmi_record WHERE id = ?";
        
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, id);
            return stmt.executeUpdate() > 0;
        }
    }
    
    public BmiRecord findById(Long id) throws SQLException {
        try (Connection conn = DBConnection.getInstance().getConnection()) {
            boolean hasCategory = hasBmiCategoryColumn(conn);
            String sql = "SELECT id, member_id, weight_kg, height_cm, bmi, recorded_at, notes"
                    + (hasCategory ? ", bmi_category" : "")
                    + " FROM bmi_record WHERE id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            
                stmt.setLong(1, id);
            
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToBmiRecord(rs);
                    }
                }
            }
        }
        return null;
    }
    
    public List<BmiRecord> listByMember(Long memberId) throws SQLException {
        return listByMember(memberId, null, null);
    }
    
    public List<BmiRecord> listByMember(Long memberId, Instant startDate, Instant endDate) throws SQLException {
        try (Connection conn = DBConnection.getInstance().getConnection()) {
            boolean hasCategory = hasBmiCategoryColumn(conn);
            StringBuilder sql = new StringBuilder("SELECT id, member_id, weight_kg, height_cm, bmi, recorded_at, notes");
            if (hasCategory) sql.append(", bmi_category");
            sql.append(" FROM bmi_record WHERE member_id = ?");
            
            if (startDate != null) {
                sql.append(" AND recorded_at >= ?");
            }
            if (endDate != null) {
                sql.append(" AND recorded_at <= ?");
            }
            sql.append(" ORDER BY recorded_at DESC");

            try (PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            
                int paramIndex = 1;
                stmt.setLong(paramIndex++, memberId);
            
                if (startDate != null) {
                    stmt.setObject(paramIndex++, startDate);
                }
                if (endDate != null) {
                    stmt.setObject(paramIndex++, endDate);
                }
            
                List<BmiRecord> records = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        records.add(mapResultSetToBmiRecord(rs));
                    }
                }
                return records;
            }
        }
    }
    
    public List<BmiRecord> listByUser(String userId) throws SQLException {
        try (Connection conn = DBConnection.getInstance().getConnection()) {
            boolean hasCategory = hasBmiCategoryColumn(conn);
            String sql = "SELECT br.id, br.member_id, br.weight_kg, br.height_cm, br.bmi, br.recorded_at, br.notes"
                        + (hasCategory ? ", br.bmi_category" : "")
                        + " FROM bmi_record br "
                        + " JOIN user_member um ON br.member_id = um.id "
                        + " WHERE um.user_id = ? "
                        + " ORDER BY br.recorded_at DESC";

            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            
                stmt.setString(1, userId);
            
                List<BmiRecord> records = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        records.add(mapResultSetToBmiRecord(rs));
                    }
                }
                return records;
            }
        }
    }
    
    public BmiRecord getLatestByMember(Long memberId) throws SQLException {
        try (Connection conn = DBConnection.getInstance().getConnection()) {
            boolean hasCategory = hasBmiCategoryColumn(conn);
            String sql = "SELECT id, member_id, weight_kg, height_cm, bmi, recorded_at, notes"
                    + (hasCategory ? ", bmi_category" : "")
                    + " FROM bmi_record WHERE member_id = ? ORDER BY recorded_at DESC LIMIT 1";

            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            
                stmt.setLong(1, memberId);
            
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToBmiRecord(rs);
                    }
                }
            }
        }
        return null;
    }
    
    public List<BmiRecord> getRecentByMember(Long memberId, int days) throws SQLException {
        Instant startDate = Instant.now().minusSeconds(days * 24 * 60 * 60);
        return listByMember(memberId, startDate, null);
    }
    
    private BmiRecord mapResultSetToBmiRecord(ResultSet rs) throws SQLException {
        BmiRecord record = new BmiRecord();
        record.setId(rs.getLong("id"));
        record.setMemberId(rs.getLong("member_id"));
        record.setWeight(rs.getDouble("weight_kg"));
        record.setHeight(rs.getDouble("height_cm"));
        record.setBmi(rs.getDouble("bmi"));
        
        // Handle timestamp conversion robustly across drivers
        java.sql.Timestamp ts = null;
        try {
            ts = rs.getTimestamp("recorded_at");
        } catch (SQLException ignore) {
            // fallback to getObject for drivers that return java.time types
            Object timestamp = rs.getObject("recorded_at");
            if (timestamp instanceof java.sql.Timestamp) ts = (java.sql.Timestamp) timestamp;
            else if (timestamp instanceof java.time.LocalDateTime) ts = java.sql.Timestamp.valueOf((java.time.LocalDateTime) timestamp);
            else if (timestamp instanceof java.sql.Date) ts = new java.sql.Timestamp(((java.sql.Date) timestamp).getTime());
        }
        if (ts != null) record.setRecordedAt(ts.toInstant());
        
        record.setNotes(rs.getString("notes"));
        
        try {
            record.setBmiCategory(rs.getString("bmi_category"));
        } catch (SQLException ignore) {}

        return record;
    }
}
