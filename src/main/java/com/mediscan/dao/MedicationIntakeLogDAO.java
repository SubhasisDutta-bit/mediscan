package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.MedicationIntakeLog;

public class MedicationIntakeLogDAO {

	/* ================= Convenience (opens its own connection) ================= */

	public long insert(MedicationIntakeLog log) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return insert(c, log);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationIntakeLogDAO.insert failed", e);
		}
	}

	/** Quick helper to log “now”. */
	public long logNow(long medicationId, String amount, String notes) {
		MedicationIntakeLog m = new MedicationIntakeLog();
		m.setMedicationId(medicationId);
		m.setTakenAt(Instant.now());
		m.setAmount(amount);
		m.setNotes(notes);
		return insert(m);
	}

	public List<MedicationIntakeLog> listByMedicationBetween(long medicationId, Instant from, Instant to) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return listByMedicationBetween(c, medicationId, from, to);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationIntakeLogDAO.listByMedicationBetween failed", e);
		}
	}

	/** All intakes for the given local calendar day (user’s timezone). */
	public List<MedicationIntakeLog> listByMedicationOnDate(long medicationId, LocalDate day, ZoneId zone) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return listByMedicationOnDate(c, medicationId, day, zone);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationIntakeLogDAO.listByMedicationOnDate failed", e);
		}
	}

	/** Has an intake near a scheduled time (± windowMinutes) on a given date. */
	public boolean hasIntakeNearTime(long medicationId, LocalDate day, LocalTime timeOfDay, ZoneId zone,
			int windowMinutes) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return hasIntakeNearTime(c, medicationId, day, timeOfDay, zone, windowMinutes);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationIntakeLogDAO.hasIntakeNearTime failed", e);
		}
	}

	public int deleteById(long id) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return deleteById(c, id);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationIntakeLogDAO.deleteById failed", e);
		}
	}

	/*
	 * ================= Transaction-friendly (caller supplies Connection)
	 * =================
	 */

	public long insert(Connection conn, MedicationIntakeLog log) throws SQLException {
		// Try full insert first; fall back to minimal insert if extended columns missing
		String fullSql = "INSERT INTO medication_intake_log (medication_id, taken_at, amount, notes, status, skipped, skip_reason, logged_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
		String minSql = "INSERT INTO medication_intake_log (medication_id, taken_at, amount, notes) VALUES (?, ?, ?, ?)";
		
		try (PreparedStatement ps = conn.prepareStatement(fullSql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
			ps.setLong(1, log.getMedicationId());
			ps.setTimestamp(2, Timestamp.from(log.getTakenAt() != null ? log.getTakenAt() : Instant.now()));
			if (log.getAmount() != null)
				ps.setString(3, log.getAmount());
			else
				ps.setNull(3, Types.VARCHAR);
			if (log.getNotes() != null)
				ps.setString(4, log.getNotes());
			else
				ps.setNull(4, Types.VARCHAR);
			
			ps.setString(5, log.getStatus() != null ? log.getStatus() : "TAKEN");
			ps.setBoolean(6, log.isSkipped());
			if (log.getSkipReason() != null) ps.setString(7, log.getSkipReason()); else ps.setNull(7, Types.VARCHAR);
			if (log.getLoggedBy() != null) ps.setString(8, log.getLoggedBy()); else ps.setNull(8, Types.VARCHAR);
			
			int affected = ps.executeUpdate();
			long id = -1L;
			if (affected > 0) {
				try (ResultSet rs = ps.getGeneratedKeys()) {
					if (rs.next()) id = rs.getLong(1);
				}
			}
			log.setId(id);
			return id;
		} catch (SQLException extErr) {
			// Extended columns may not exist — fall back to minimal insert
			try (PreparedStatement ps2 = conn.prepareStatement(minSql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
				ps2.setLong(1, log.getMedicationId());
				ps2.setTimestamp(2, Timestamp.from(log.getTakenAt() != null ? log.getTakenAt() : Instant.now()));
				if (log.getAmount() != null)
					ps2.setString(3, log.getAmount());
				else
					ps2.setNull(3, Types.VARCHAR);
				if (log.getNotes() != null)
					ps2.setString(4, log.getNotes());
				else
					ps2.setNull(4, Types.VARCHAR);
				
				int affected = ps2.executeUpdate();
				long id = -1L;
				if (affected > 0) {
					try (ResultSet rs = ps2.getGeneratedKeys()) {
						if (rs.next()) id = rs.getLong(1);
					}
				}
				log.setId(id);
				return id;
			}
		}
	}

	public List<MedicationIntakeLog> listByMedicationBetween(Connection conn, long medicationId, Instant from,
			Instant to) throws SQLException {
		String sql = """
				SELECT id, medication_id, taken_at, amount, notes, status, skipped, skip_reason, logged_by
				FROM medication_intake_log
				WHERE medication_id = ?
				  AND taken_at >= ? AND taken_at < ?
				ORDER BY taken_at DESC
				""";
		List<MedicationIntakeLog> out = new ArrayList<>();
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, medicationId);
			ps.setTimestamp(2, Timestamp.from(from));
			ps.setTimestamp(3, Timestamp.from(to));
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next())
					out.add(map(rs));
			}
		}
		return out;
	}

	public List<MedicationIntakeLog> listByMedicationOnDate(Connection conn, long medicationId, LocalDate day,
			ZoneId zone) throws SQLException {
		ZonedDateTime startZdt = day.atStartOfDay(zone);
		ZonedDateTime endZdt = startZdt.plusDays(1);
		return listByMedicationBetween(conn, medicationId, startZdt.toInstant(), endZdt.toInstant());
	}

	public boolean hasIntakeNearTime(Connection conn, long medicationId, LocalDate day, LocalTime timeOfDay,
			ZoneId zone, int windowMinutes) throws SQLException {
		ZonedDateTime target = day.atTime(timeOfDay).atZone(zone);
		Instant from = target.minusMinutes(windowMinutes).toInstant();
		Instant to = target.plusMinutes(windowMinutes).toInstant();

		String sql = """
				SELECT 1
				FROM medication_intake_log
				WHERE medication_id = ?
				  AND taken_at >= ? AND taken_at <= ?
				LIMIT 1
				""";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, medicationId);
			ps.setTimestamp(2, Timestamp.from(from));
			ps.setTimestamp(3, Timestamp.from(to));
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next();
			}
		}
	}

	public int deleteById(Connection conn, long id) throws SQLException {
		try (PreparedStatement ps = conn.prepareStatement("DELETE FROM medication_intake_log WHERE id = ?")) {
			ps.setLong(1, id);
			return ps.executeUpdate();
		}
	}

	/* ================= Mapper ================= */

	private MedicationIntakeLog map(ResultSet rs) throws SQLException {
		MedicationIntakeLog m = new MedicationIntakeLog();
		m.setId(rs.getLong("id"));
		m.setMedicationId(rs.getLong("medication_id"));
		Timestamp t = rs.getTimestamp("taken_at");
		m.setTakenAt(t != null ? t.toInstant() : null);
		m.setAmount(rs.getString("amount"));
		m.setNotes(rs.getString("notes"));
		
		try {
			String status = rs.getString("status");
			if (status != null) m.setStatus(status);
			
			m.setSkipped(rs.getBoolean("skipped"));
			m.setSkipReason(rs.getString("skip_reason"));
			m.setLoggedBy(rs.getString("logged_by"));
		} catch (SQLException ignore) {}

		return m;
	}
}