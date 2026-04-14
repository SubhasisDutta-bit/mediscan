package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.MedicationDoseTime;

public class MedicationDoseTimeDAO {
	public List<MedicationDoseTime> listByMedication(long medicationId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return listByMedication(c, medicationId);
		} catch (SQLException e) {
			throw new RuntimeException("listByMedication failed", e);
		}
	}

	public List<LocalTime> listTimes(long medicationId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return listTimes(c, medicationId);
		} catch (SQLException e) {
			throw new RuntimeException("listTimes failed", e);
		}
	}

	public long insert(long medicationId, LocalTime time) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return insert(c, medicationId, time);
		} catch (SQLException e) {
			throw new RuntimeException("insert failed", e);
		}
	}

	public int delete(long medicationId, LocalTime time) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return delete(c, medicationId, time);
		} catch (SQLException e) {
			throw new RuntimeException("delete failed", e);
		}
	}

	public int deleteAll(long medicationId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return deleteAll(c, medicationId);
		} catch (SQLException e) {
			throw new RuntimeException("deleteAll failed", e);
		}
	}

	/**
	 * Replace all times for a medication atomically. NOTE: Caller should manage
	 * transaction if combining with other writes.
	 */
	public int replaceAll(long medicationId, List<LocalTime> times) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			c.setAutoCommit(false);
			try {
				int n = replaceAll(c, medicationId, times);
				c.commit();
				return n;
			} catch (SQLException ex) {
				c.rollback();
				throw new RuntimeException("replaceAll failed", ex);
			} finally {
				c.setAutoCommit(true);
			}
		} catch (SQLException e) {
			throw new RuntimeException("replaceAll failed", e);
		}
	}

	/* ===== Transaction-friendly (caller supplies Connection) ===== */

	public List<MedicationDoseTime> listByMedication(Connection conn, long medicationId) throws SQLException {
		String sql = """
				SELECT id, medication_id, time_of_day, created_at, updated_at
				FROM medication_dose_time
				WHERE medication_id = ?
				ORDER BY time_of_day ASC
				""";
		List<MedicationDoseTime> out = new ArrayList<>();
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, medicationId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next())
					out.add(map(rs));
			}
		}
		return out;
	}

	public List<LocalTime> listTimes(Connection conn, long medicationId) throws SQLException {
		String sql = "SELECT time_of_day FROM medication_dose_time WHERE medication_id = ? ORDER BY time_of_day ASC";
		List<LocalTime> out = new ArrayList<>();
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, medicationId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					Time t = rs.getTime(1);
					out.add(t != null ? t.toLocalTime() : null);
				}
			}
		}
		return out;
	}

	public long insert(Connection conn, long medicationId, LocalTime time) throws SQLException {
		String sql = "INSERT INTO medication_dose_time (medication_id, time_of_day) VALUES (?, ?)";
		try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
			ps.setLong(1, medicationId);
			ps.setTime(2, Time.valueOf(time));
			int affected = ps.executeUpdate();
			if (affected > 0) {
				try (ResultSet rs = ps.getGeneratedKeys()) {
					return rs.next() ? rs.getLong(1) : -1L;
				}
			}
			return -1L;
		}
	}

	/**
	 * Upsert semantics (insert if missing, ignore if duplicate). Returns 1 when
	 * inserted; 0 if it already existed.
	 */
	public int upsert(Connection conn, long medicationId, LocalTime time) throws SQLException {
		// Use MERGE for H2 / PostgreSQL compatibility, fallback to INSERT IGNORE for
		// MySQL
		String sql;
		try {
			// Try H2/PostgreSQL MERGE first
			sql = "MERGE INTO medication_dose_time (medication_id, time_of_day) VALUES (?, ?)";
		} catch (Exception e) {
			// Fallback to MySQL INSERT IGNORE
			sql = "INSERT IGNORE INTO medication_dose_time (medication_id, time_of_day) VALUES (?, ?)";
		}
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, medicationId);
			ps.setTime(2, Time.valueOf(time));
			return ps.executeUpdate();
		} catch (Exception e) {
			// If MERGE fails, try individual handling: attempt INSERT, catch duplicate,
			// ignore
			String insertSql = "INSERT INTO medication_dose_time (medication_id, time_of_day) VALUES (?, ?)";
			try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
				ps.setLong(1, medicationId);
				ps.setTime(2, Time.valueOf(time));
				return ps.executeUpdate();
			} catch (SQLException ex) {
				if (ex.getMessage() != null && (ex.getMessage().contains("unique constraint")
						|| ex.getMessage().contains("UNIQUE constraint failed"))) {
					// Duplicate key, which is expected - return 0
					return 0;
				}
				throw ex;
			}
		}
	}

	public int delete(Connection conn, long medicationId, LocalTime time) throws SQLException {
		String sql = "DELETE FROM medication_dose_time WHERE medication_id = ? AND time_of_day = ?";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, medicationId);
			ps.setTime(2, Time.valueOf(time));
			return ps.executeUpdate();
		}
	}

	public int deleteAll(Connection conn, long medicationId) throws SQLException {
		String sql = "DELETE FROM medication_dose_time WHERE medication_id = ?";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, medicationId);
			return ps.executeUpdate();
		}
	}

	/**
	 * Replace all times for a medication, keeping only the provided list. Returns
	 * number of rows affected (deleted + inserted).
	 */
	public int replaceAll(Connection conn, long medicationId, List<LocalTime> times) throws SQLException {
		int affected = 0;

		// 1) Delete times not in the new list
		String deleteSql = """
				DELETE FROM medication_dose_time
				WHERE medication_id = ?
				  AND (time_of_day) NOT IN (%s)
				""";
		if (times == null || times.isEmpty()) {
			affected += deleteAll(conn, medicationId);
			return affected;
		}
		// Build placeholders (?, ?, ?)
		String placeholders = String.join(",", java.util.Collections.nCopies(times.size(), "?"));
		try (PreparedStatement ps = conn.prepareStatement(String.format(deleteSql, placeholders))) {
			int i = 1;
			ps.setLong(i++, medicationId);
			for (LocalTime t : times)
				ps.setTime(i++, Time.valueOf(t));
			affected += ps.executeUpdate();
		}

		// 2) Insert missing times (ON CONFLICT ignore)
		for (LocalTime t : times) {
			affected += upsert(conn, medicationId, t);
		}

		return affected;
	}

	/* ===== Mapper ===== */

	private MedicationDoseTime map(ResultSet rs) throws SQLException {
		MedicationDoseTime mdt = new MedicationDoseTime();
		mdt.setId(rs.getLong("id"));
		mdt.setMedicationId(rs.getLong("medication_id"));
		Time t = rs.getTime("time_of_day");
		mdt.setTimeOfDay(t != null ? t.toLocalTime() : null);

		Timestamp c = rs.getTimestamp("created_at");
		if (c != null)
			mdt.setCreatedAt(c.toInstant());
		Timestamp u = rs.getTimestamp("updated_at");
		if (u != null)
			mdt.setUpdatedAt(u.toInstant());
		return mdt;
	}
}
