package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.AuditLogEntry;

public class AuditLogDAO {

    public long insert(String userId, String action, String tableName, Long recordId, String description) {
        try (Connection c = DBConnection.getInstance().getConnection()) {
            return insert(c, userId, action, tableName, recordId, description);
        } catch (SQLException e) {
            // Audit log failures should not bubble up and break application flow
            System.err.println("[WARN] AuditLogDAO.insert failed: " + e.getMessage());
            return -1;
        }
    }

    public long insert(Connection conn, String userId, String action, String tableName, Long recordId, String description) throws SQLException {
        String sql = "INSERT INTO audit_log (user_id, action, table_name, record_id, description, performed_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        
        try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, userId != null ? userId : "SYSTEM");
            ps.setString(2, action);
            
            if (tableName != null) ps.setString(3, tableName);
            else ps.setNull(3, Types.VARCHAR);
            
            if (recordId != null) ps.setLong(4, recordId);
            else ps.setNull(4, Types.BIGINT);
            
            if (description != null) ps.setString(5, description);
            else ps.setNull(5, Types.VARCHAR);
            
            ps.setTimestamp(6, Timestamp.from(Instant.now()));
            
            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) return rs.getLong(1);
                }
            }
            return -1;
        }
    }

    public List<AuditLogEntry> getRecentLogs(String userId, int limit) {
        String sql = "SELECT id, user_id, action, table_name, record_id, description, performed_at " +
                     "FROM audit_log WHERE user_id = ? ORDER BY performed_at DESC LIMIT ?";
        
        List<AuditLogEntry> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, userId);
            ps.setInt(2, limit);
            
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(map(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[WARN] AuditLogDAO.getRecentLogs failed: " + e.getMessage());
        }
        return out;
    }

    private AuditLogEntry map(ResultSet rs) throws SQLException {
        AuditLogEntry entry = new AuditLogEntry();
        entry.setId(rs.getLong("id"));
        entry.setUserId(rs.getString("user_id"));
        entry.setAction(rs.getString("action"));
        entry.setTableName(rs.getString("table_name"));
        
        long recordId = rs.getLong("record_id");
        if (!rs.wasNull()) {
            entry.setRecordId(recordId);
        }
        
        entry.setDescription(rs.getString("description"));
        
        Timestamp ts = rs.getTimestamp("performed_at");
        if (ts != null) {
            entry.setPerformedAt(ts.toInstant());
        }
        
        return entry;
    }
}
