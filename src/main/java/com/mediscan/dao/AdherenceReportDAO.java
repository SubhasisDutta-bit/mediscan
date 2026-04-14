package com.mediscan.dao;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.AdherenceRow;

public class AdherenceReportDAO {

    /**
     * Calls the get_adherence_report stored procedure for a specific user.
     * 
     * @param userId The ID of the authenticated user
     * @param startDate The start date of the reporting period
     * @param endDate The end date of the reporting period
     * @return List of adherence rows showing stats per medication
     */
    public List<AdherenceRow> getAdherenceReport(String userId, LocalDate startDate, LocalDate endDate) {
        String sql = "{CALL get_adherence_report(?, ?, ?)}";
        
        List<AdherenceRow> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             CallableStatement cs = c.prepareCall(sql)) {
            
            cs.setString(1, userId);
            cs.setDate(2, Date.valueOf(startDate));
            cs.setDate(3, Date.valueOf(endDate));
            
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    out.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("AdherenceReportDAO.getAdherenceReport failed", e);
        }
        return out;
    }

    private AdherenceRow map(ResultSet rs) throws SQLException {
        AdherenceRow row = new AdherenceRow();
        row.setMemberName(rs.getString("member_name"));
        row.setMedicationName(rs.getString("medication_name"));
        row.setStrength(rs.getString("strength"));
        row.setScheduledDoses(rs.getInt("scheduled_doses"));
        row.setTakenDoses(rs.getInt("taken_doses"));
        row.setSkippedDoses(rs.getInt("skipped_doses"));
        row.setAdherencePct(rs.getDouble("adherence_pct"));
        row.setStatusLabel(rs.getString("status_label"));
        return row;
    }
}
