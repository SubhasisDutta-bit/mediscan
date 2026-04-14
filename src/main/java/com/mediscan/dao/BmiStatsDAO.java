package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.BmiStats;

public class BmiStatsDAO {

    public List<BmiStats> getStatsByUser(String userId) {
        String sql = "SELECT bs.member_id, um.full_name, bs.total_readings, bs.min_bmi, bs.max_bmi, " +
                     "bs.avg_bmi, bs.latest_bmi, bs.latest_bmi_category, bs.latest_weight_kg, bs.bmi_change " +
                     "FROM member_bmi_stats bs " +
                     "JOIN user_member um ON um.id = bs.member_id " +
                     "WHERE um.user_id = ? AND um.is_active = TRUE " +
                     "ORDER BY um.full_name";
        List<BmiStats> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("BmiStatsDAO.getStatsByUser failed", e);
        }
        return out;
    }

    public BmiStats getStatsByMember(long memberId) {
        String sql = "SELECT bs.member_id, um.full_name, bs.total_readings, bs.min_bmi, bs.max_bmi, " +
                     "bs.avg_bmi, bs.latest_bmi, bs.latest_bmi_category, bs.latest_weight_kg, bs.bmi_change " +
                     "FROM member_bmi_stats bs " +
                     "JOIN user_member um ON um.id = bs.member_id " +
                     "WHERE bs.member_id = ?";
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            throw new RuntimeException("BmiStatsDAO.getStatsByMember failed", e);
        }
        return null;
    }

    private BmiStats map(ResultSet rs) throws SQLException {
        BmiStats s = new BmiStats();
        s.setMemberId(rs.getLong("member_id"));
        s.setFullName(rs.getString("full_name"));
        s.setTotalReadings(rs.getInt("total_readings"));
        double minBmi = rs.getDouble("min_bmi");
        if (!rs.wasNull()) s.setMinBmi(minBmi);
        double maxBmi = rs.getDouble("max_bmi");
        if (!rs.wasNull()) s.setMaxBmi(maxBmi);
        double avgBmi = rs.getDouble("avg_bmi");
        if (!rs.wasNull()) s.setAvgBmi(avgBmi);
        double latestBmi = rs.getDouble("latest_bmi");
        if (!rs.wasNull()) s.setLatestBmi(latestBmi);
        s.setLatestBmiCategory(rs.getString("latest_bmi_category"));
        double weight = rs.getDouble("latest_weight_kg");
        if (!rs.wasNull()) s.setLatestWeightKg(weight);
        double change = rs.getDouble("bmi_change");
        if (!rs.wasNull()) s.setBmiChange(change);
        return s;
    }
}
