package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.RefillAlert;

public class RefillAlertDAO {

    /**
     * Gets medications for a given user that will expire within the specified number of days.
     */
    public List<RefillAlert> getExpiringMedications(String userId, int daysAhead) {
        String sql = "SELECT m.id, m.name, um.full_name, m.end_date, " +
                     "DATEDIFF(m.end_date, CURDATE()) as days_remaining, " +
                     "m.remaining_quantity " +
                     "FROM medication m " +
                     "JOIN user_member um ON um.id = m.member_id " +
                     "WHERE um.user_id = ? " +
                     "  AND m.end_date IS NOT NULL " +
                     "  AND m.end_date >= CURDATE() " +
                     "  AND m.end_date <= DATE_ADD(CURDATE(), INTERVAL ? DAY) " +
                     "ORDER BY m.end_date ASC";
        
        List<RefillAlert> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, userId);
            ps.setInt(2, daysAhead);
            
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    RefillAlert alert = map(rs);
                    alert.setAlertType("EXPIRING");
                    out.add(alert);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("RefillAlertDAO.getExpiringMedications failed", e);
        }
        return out;
    }

    /**
     * Gets medications for a given user that have a critically low stock count (<= 5).
     */
    public List<RefillAlert> getLowStockMedications(String userId) {
        // Assume <= 5 is low stock limit for this alert
        String sql = "SELECT m.id, m.name, um.full_name, m.end_date, " +
                     "DATEDIFF(m.end_date, CURDATE()) as days_remaining, " +
                     "m.remaining_quantity " +
                     "FROM medication m " +
                     "JOIN user_member um ON um.id = m.member_id " +
                     "WHERE um.user_id = ? " +
                     "  AND m.remaining_quantity IS NOT NULL " +
                     "  AND m.remaining_quantity <= 5 " +
                     "  AND m.remaining_quantity > 0 " + // 0 is empty, covered elsewhere or here
                     "  AND (m.end_date IS NULL OR m.end_date >= CURDATE()) " +
                     "ORDER BY m.remaining_quantity ASC";
        
        List<RefillAlert> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    RefillAlert alert = map(rs);
                    alert.setAlertType("LOW_STOCK");
                    out.add(alert);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("RefillAlertDAO.getLowStockMedications failed", e);
        }
        return out;
    }

    private RefillAlert map(ResultSet rs) throws SQLException {
        RefillAlert alert = new RefillAlert();
        alert.setMedicationId(rs.getLong("id"));
        alert.setMedicationName(rs.getString("name"));
        alert.setMemberName(rs.getString("full_name"));
        
        java.sql.Date d = rs.getDate("end_date");
        if (d != null) alert.setEndDate(d.toLocalDate());
        
        int daysRem = rs.getInt("days_remaining");
        if (!rs.wasNull()) alert.setDaysRemaining(daysRem);
        
        int remQ = rs.getInt("remaining_quantity");
        if (!rs.wasNull()) alert.setRemainingQuantity(remQ);
        
        return alert;
    }
}
