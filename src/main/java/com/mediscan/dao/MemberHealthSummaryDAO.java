package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.MemberHealthSummary;

public class MemberHealthSummaryDAO {

    /**
     * Retrieves health summaries for all active members belonging to a user.
     * Uses the member_health_summary VIEW for efficient aggregation.
     */
    public List<MemberHealthSummary> getSummariesByUser(String userId) {
        String sql = "SELECT member_id, user_id, full_name, relationship, avatar_color, " +
                     "active_medication_count, open_health_issues, latest_bmi, latest_bmi_category, " +
                     "expiring_count, doses_this_month, prescription_count " +
                     "FROM member_health_summary WHERE user_id = ? ORDER BY full_name";
        
        List<MemberHealthSummary> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("MemberHealthSummaryDAO.getSummariesByUser failed", e);
        }
        return out;
    }

    /**
     * Retrieves health summary for a specific member.
     */
    public MemberHealthSummary getSummaryByMember(long memberId) {
        String sql = "SELECT member_id, user_id, full_name, relationship, avatar_color, " +
                     "active_medication_count, open_health_issues, latest_bmi, latest_bmi_category, " +
                     "expiring_count, doses_this_month, prescription_count " +
                     "FROM member_health_summary WHERE member_id = ?";
        
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setLong(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("MemberHealthSummaryDAO.getSummaryByMember failed", e);
        }
        return null;
    }

    private MemberHealthSummary map(ResultSet rs) throws SQLException {
        MemberHealthSummary s = new MemberHealthSummary();
        s.setMemberId(rs.getLong("member_id"));
        s.setUserId(rs.getString("user_id"));
        s.setFullName(rs.getString("full_name"));
        s.setRelationship(rs.getString("relationship"));
        s.setAvatarColor(rs.getString("avatar_color"));
        s.setActiveMedicationCount(rs.getInt("active_medication_count"));
        s.setOpenHealthIssues(rs.getInt("open_health_issues"));
        
        double bmi = rs.getDouble("latest_bmi");
        if (!rs.wasNull()) {
            s.setLatestBmi(bmi);
        }
        s.setLatestBmiCategory(rs.getString("latest_bmi_category"));
        
        s.setExpiringCount(rs.getInt("expiring_count"));
        s.setDosesThisMonth(rs.getInt("doses_this_month"));
        s.setPrescriptionCount(rs.getInt("prescription_count"));
        return s;
    }
}
