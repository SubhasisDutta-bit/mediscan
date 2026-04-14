package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;

public class PrescriptionTagDAO {

    public List<String> listByPrescription(long prescriptionId) {
        String sql = "SELECT tag FROM prescription_tag WHERE prescription_id = ? ORDER BY created_at";
        
        List<String> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setLong(1, prescriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(rs.getString("tag"));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionTagDAO.listByPrescription failed", e);
        }
        return out;
    }

    public boolean addTag(long prescriptionId, String tag) {
        if (tag == null || tag.trim().isEmpty()) return false;
        
        String sql = "INSERT IGNORE INTO prescription_tag (prescription_id, tag) VALUES (?, ?)";
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setLong(1, prescriptionId);
            ps.setString(2, tag.trim().toUpperCase());
            return ps.executeUpdate() > 0;
            
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionTagDAO.addTag failed", e);
        }
    }

    public boolean removeTag(long prescriptionId, String tag) {
        if (tag == null || tag.trim().isEmpty()) return false;
        
        String sql = "DELETE FROM prescription_tag WHERE prescription_id = ? AND tag = ?";
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setLong(1, prescriptionId);
            ps.setString(2, tag.trim().toUpperCase());
            return ps.executeUpdate() > 0;
            
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionTagDAO.removeTag failed", e);
        }
    }

    public boolean setTags(long prescriptionId, List<String> tags) {
        try (Connection conn = DBConnection.getInstance().getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Delete existing
                try (PreparedStatement delPs = conn.prepareStatement("DELETE FROM prescription_tag WHERE prescription_id = ?")) {
                    delPs.setLong(1, prescriptionId);
                    delPs.executeUpdate();
                }
                
                // Add new
                if (tags != null && !tags.isEmpty()) {
                    String sql = "INSERT INTO prescription_tag (prescription_id, tag) VALUES (?, ?)";
                    try (PreparedStatement insPs = conn.prepareStatement(sql)) {
                        for (String tag : tags) {
                            if (tag != null && !tag.trim().isEmpty()) {
                                insPs.setLong(1, prescriptionId);
                                insPs.setString(2, tag.trim().toUpperCase());
                                insPs.addBatch();
                            }
                        }
                        insPs.executeBatch();
                    }
                }
                
                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("PrescriptionTagDAO.setTags failed", e);
        }
    }
}
