package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;

public class MedicationStreakDAO {

    /**
     * Calculates the current streak of consecutive days where the user hasn't missed any scheduled meds.
     * Looks backward from today (or yesterday if no meds are logged today yet).
     */
    public int getCurrentStreak(String userId) {
        String sql = "WITH RECURSIVE " +
                     "ActiveDays AS (" +
                     "  SELECT DISTINCT DATE(taken_at) as log_date " +
                     "  FROM medication_intake_log mil " +
                     "  JOIN medication m ON m.id = mil.medication_id " +
                     "  JOIN user_member um ON um.id = m.member_id " +
                     "  WHERE um.user_id = ? " +
                     "    AND (mil.skipped = FALSE OR mil.skipped IS NULL) " +
                     "    AND mil.taken_at IS NOT NULL " +
                     "), " +
                     "TargetDates AS (" +
                     "  SELECT CURDATE() as ddate " +
                     "  UNION ALL " +
                     "  SELECT DATE_SUB(ddate, INTERVAL 1 DAY) FROM TargetDates WHERE ddate > DATE_SUB(CURDATE(), INTERVAL 90 DAY)" +
                     ") " +
                     "SELECT ddate, " +
                     "  CASE WHEN ad.log_date IS NOT NULL THEN 1 ELSE 0 END as taken " +
                     "FROM TargetDates td " +
                     "LEFT JOIN ActiveDays ad ON ad.log_date = td.ddate " +
                     "ORDER BY ddate DESC";
        
        int streak = 0;
        boolean started = false;
        
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate ddate = rs.getDate("ddate").toLocalDate();
                    boolean taken = rs.getInt("taken") > 0;
                    
                    if (ddate.equals(LocalDate.now())) {
                        if (taken) {
                            streak++;
                            started = true;
                        } else {
                            // If today is missed, it might just mean they haven't taken it yet. We allow today to be empty, but start streak yesterday.
                        }
                    } else { // Yesterday and before
                        if (taken) {
                            streak++;
                            started = true;
                        } else if (started) {
                            // If we already started counting and found a missed day, streak is broken
                            break;
                        }
                        // If not started yet, just keep looking back
                    }
                }
            }
        } catch (SQLException e) {
            // Simplified approach for older MySQL / fallback
            return calculateStreakFallback(userId);
        }
        return streak;
    }
    
    /**
     * Fallback for older MySQL versions that don't support CTEs
     */
    private int calculateStreakFallback(String userId) {
        String sql = "SELECT DATE(taken_at) as log_date " +
                     "FROM medication_intake_log mil " +
                     "JOIN medication m ON m.id = mil.medication_id " +
                     "JOIN user_member um ON um.id = m.member_id " +
                     "WHERE um.user_id = ? AND (mil.skipped = FALSE OR mil.skipped IS NULL) " +
                     "GROUP BY DATE(taken_at) " +
                     "ORDER BY DATE(taken_at) DESC LIMIT 90";
                     
        int streak = 0;
        LocalDate expectedDate = null;
        
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate logDate = rs.getDate("log_date").toLocalDate();
                    
                    if (expectedDate == null) {
                        if (logDate.equals(LocalDate.now()) || logDate.equals(LocalDate.now().minusDays(1))) {
                            streak++;
                            expectedDate = logDate.minusDays(1);
                        } else {
                            break; // Gap from today to latest log > 1 day
                        }
                    } else {
                        if (logDate.equals(expectedDate)) {
                            streak++;
                            expectedDate = expectedDate.minusDays(1);
                        } else {
                            break; // Missed a day
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[WARN] MedicationStreakDAO.calculateStreakFallback failed: " + e.getMessage());
        }
        return streak;
    }

    /**
     * Returns a boolean array for the last 7 days representing if all scheduled meds were taken.
     * Index 0 is today, Index 1 is yesterday, ..., Index 6 is 6 days ago.
     */
    public boolean[] getLast7DaysStatus(String userId) {
        boolean[] status = new boolean[7]; // Default is false
        
        String sql = "SELECT DATE(taken_at) as log_date " +
                     "FROM medication_intake_log mil " +
                     "JOIN medication m ON m.id = mil.medication_id " +
                     "JOIN user_member um ON um.id = m.member_id " +
                     "WHERE um.user_id = ? AND (mil.skipped = FALSE OR mil.skipped IS NULL) " +
                     "  AND taken_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY) " +
                     "GROUP BY DATE(taken_at)";
                     
        List<LocalDate> completedDates = new ArrayList<>();
        
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    java.sql.Date logDate = rs.getDate("log_date");
                    if (logDate != null) {
                        completedDates.add(logDate.toLocalDate());
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[WARN] MedicationStreakDAO.getLast7DaysStatus failed: " + e.getMessage());
        }
        
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 7; i++) {
            LocalDate targetDate = today.minusDays(i);
            status[i] = completedDates.contains(targetDate);
        }
        
        return status;
    }
}
