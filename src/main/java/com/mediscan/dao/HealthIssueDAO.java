package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.HealthIssue;

public class HealthIssueDAO {
	public List<HealthIssue> listByMember(long memberId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return listByMember(c, memberId);
		} catch (SQLException e) {
			throw new RuntimeException("HealthIssueDAO.listByMember failed", e);
		}
	}

	public HealthIssue findById(long id) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return findById(c, id);
		} catch (SQLException e) {
			throw new RuntimeException("HealthIssueDAO.findById failed", e);
		}
	}

	public long insert(HealthIssue hi) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return insert(c, hi);
		} catch (SQLException e) {
			throw new RuntimeException("HealthIssueDAO.insert failed", e);
		}
	}

	public int update(HealthIssue hi) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return update(c, hi);
		} catch (SQLException e) {
			throw new RuntimeException("HealthIssueDAO.update failed", e);
		}
	}

	/**
	 * Insert or update health issue using ON CONFLICT upsert Performs an upsert on
	 * health_issue table. On conflict (id), updates the notes field (stored in
	 * description column).
	 * 
	 * Note: Current table structure uses member_id, not prescription_id. The
	 * description field is used to store notes.
	 * 
	 * @param hi The health issue to insert or update
	 * @return The ID of the health issue
	 */
	public long insertOrUpdate(HealthIssue hi) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return insertOrUpdate(c, hi);
		} catch (SQLException e) {
			throw new RuntimeException("HealthIssueDAO.insertOrUpdate failed", e);
		}
	}

	/**
	 * Insert or update health issue with transaction using ON CONFLICT upsert Uses
	 * PostgreSQL ON CONFLICT syntax to perform upsert operation. On conflict (id),
	 * updates the description field (notes).
	 * 
	 * @param conn The database connection
	 * @param hi   The health issue to insert or update
	 * @return The ID of the health issue
	 * @throws SQLException If a database error occurs
	 */
	public long insertOrUpdate(Connection conn, HealthIssue hi) throws SQLException {
		// Ensure member_id is set (required field)
		if (hi.getMemberId() == null || hi.getMemberId() <= 0) {
			throw new SQLException("HealthIssue member_id is required");
		}

		// Ensure occurred_at is set (required field)
		if (hi.getOccurredAt() == null) {
			hi.setOccurredAt(java.time.Instant.now());
		}

		// For MySQL, implement upsert by attempting update when ID is provided, else
		// insert.
		if (hi.getId() != null && hi.getId() > 0) {
			String upd = "UPDATE health_issue SET name=?, description=?, occurred_at=?, resolved_at=?, status=?, severity=?, prescription_id=?, updated_at = now() WHERE id=?";
			try (PreparedStatement ps = conn.prepareStatement(upd)) {
				ps.setString(1, hi.getName());
				ps.setString(2, hi.getDescription());
				ps.setTimestamp(3, hi.getOccurredAt() != null ? Timestamp.from(hi.getOccurredAt()) : null);
				if (hi.getResolvedAt() != null)
					ps.setTimestamp(4, Timestamp.from(hi.getResolvedAt()));
				else
					ps.setNull(4, Types.TIMESTAMP);
				ps.setString(5, hi.getStatus() != null ? hi.getStatus() : "ACTIVE");
				ps.setString(6, hi.getSeverity() != null ? hi.getSeverity() : "MODERATE");
				if (hi.getPrescriptionId() != null)
					ps.setLong(7, hi.getPrescriptionId());
				else
					ps.setNull(7, Types.BIGINT);
				ps.setLong(8, hi.getId());
				int updated = ps.executeUpdate();
				if (updated > 0)
					return hi.getId();
				// fall through to insert
			}
		}

		String ins = "INSERT INTO health_issue(member_id, name, description, occurred_at, resolved_at, status, severity, prescription_id) VALUES (?,?,?,?,?,?,?,?)";
		try (PreparedStatement ps = conn.prepareStatement(ins, java.sql.Statement.RETURN_GENERATED_KEYS)) {
			ps.setLong(1, hi.getMemberId());
			ps.setString(2, hi.getName());
			ps.setString(3, hi.getDescription());
			ps.setTimestamp(4, hi.getOccurredAt() != null ? Timestamp.from(hi.getOccurredAt()) : null);
			if (hi.getResolvedAt() != null)
				ps.setTimestamp(5, Timestamp.from(hi.getResolvedAt()));
			else
				ps.setNull(5, Types.TIMESTAMP);
			ps.setString(6, hi.getStatus() != null ? hi.getStatus() : "ACTIVE");
			ps.setString(7, hi.getSeverity() != null ? hi.getSeverity() : "MODERATE");
			if (hi.getPrescriptionId() != null)
				ps.setLong(8, hi.getPrescriptionId());
			else
				ps.setNull(8, Types.BIGINT);
			int affected = ps.executeUpdate();
			if (affected > 0) {
				try (ResultSet rs = ps.getGeneratedKeys()) {
					if (rs.next()) {
						long id = rs.getLong(1);
						hi.setId(id);
						return id;
					}
				}
			}
			throw new SQLException("INSERT failed: no ID returned");
		}
	}

	/* ---------- Transaction-friendly (caller supplies Connection) ---------- */

	public List<HealthIssue> listByMember(Connection conn, long memberId) throws SQLException {
		String sql = "SELECT id, member_id, name, description, occurred_at, resolved_at, status, severity, prescription_id, "
				+ "DATEDIFF('day', occurred_at, COALESCE(resolved_at, CAST(NOW() AS DATE))) AS duration_days "
				+ "FROM health_issue WHERE member_id = ? ORDER BY occurred_at DESC, id DESC";
		List<HealthIssue> out = new ArrayList<>();
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next())
					out.add(map(rs));
			}
		}
		return out;
	}

	public HealthIssue findById(Connection conn, long id) throws SQLException {
		String sql = "SELECT id, member_id, name, description, occurred_at, resolved_at, status, severity, prescription_id, "
				+ "DATEDIFF('day', occurred_at, COALESCE(resolved_at, CAST(NOW() AS DATE))) AS duration_days "
				+ "FROM health_issue WHERE id = ?";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, id);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? map(rs) : null;
			}
		}
	}

	public long insert(Connection conn, HealthIssue hi) throws SQLException {
		String sql = "INSERT INTO health_issue(member_id, name, description, occurred_at, resolved_at, status, severity, prescription_id) VALUES (?,?,?,?,?,?,?,?)";
		try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
			ps.setLong(1, hi.getMemberId());
			ps.setString(2, hi.getName());
			ps.setString(3, hi.getDescription());
			ps.setTimestamp(4, hi.getOccurredAt() != null ? Timestamp.from(hi.getOccurredAt()) : null);
			if (hi.getResolvedAt() != null)
				ps.setTimestamp(5, Timestamp.from(hi.getResolvedAt()));
			else
				ps.setNull(5, Types.TIMESTAMP);

			ps.setString(6, hi.getStatus() != null ? hi.getStatus() : "ACTIVE");
			ps.setString(7, hi.getSeverity() != null ? hi.getSeverity() : "MODERATE");
			if (hi.getPrescriptionId() != null)
				ps.setLong(8, hi.getPrescriptionId());
			else
				ps.setNull(8, Types.BIGINT);

			int affected = ps.executeUpdate();
			if (affected > 0) {
				try (ResultSet rs = ps.getGeneratedKeys()) {
					return rs.next() ? rs.getLong(1) : -1L;
				}
			}
			return -1L;
		}
	}

	public int update(Connection conn, HealthIssue hi) throws SQLException {
		String sql = "UPDATE health_issue SET name=?, description=?, occurred_at=?, resolved_at=?, status=?, severity=?, prescription_id=?, updated_at = now() "
				+ "WHERE id=? AND member_id=?";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, hi.getName());
			ps.setString(2, hi.getDescription());
			ps.setTimestamp(3, hi.getOccurredAt() != null ? Timestamp.from(hi.getOccurredAt()) : null);
			if (hi.getResolvedAt() != null)
				ps.setTimestamp(4, Timestamp.from(hi.getResolvedAt()));
			else
				ps.setNull(4, Types.TIMESTAMP);
			ps.setString(5, hi.getStatus() != null ? hi.getStatus() : "ACTIVE");
			ps.setString(6, hi.getSeverity() != null ? hi.getSeverity() : "MODERATE");
			if (hi.getPrescriptionId() != null)
				ps.setLong(7, hi.getPrescriptionId());
			else
				ps.setNull(7, Types.BIGINT);
			ps.setLong(8, hi.getId());
			ps.setLong(9, hi.getMemberId());
			return ps.executeUpdate();
		}
	}

	/* ---------- Mapper ---------- */

	private HealthIssue map(ResultSet rs) throws SQLException {
		HealthIssue hi = new HealthIssue();
		hi.setId(rs.getLong("id"));
		hi.setMemberId(rs.getLong("member_id"));
		hi.setName(rs.getString("name"));
		hi.setDescription(rs.getString("description"));

		Timestamp occ = rs.getTimestamp("occurred_at");
		hi.setOccurredAt(occ != null ? occ.toInstant() : null);

		Timestamp res = rs.getTimestamp("resolved_at");
		hi.setResolvedAt(res != null ? res.toInstant() : null);

		try {
			String status = rs.getString("status");
			if (status != null)
				hi.setStatus(status);

			String severity = rs.getString("severity");
			if (severity != null)
				hi.setSeverity(severity);

			hi.setDurationDays(rs.getInt("duration_days"));
			if (rs.wasNull())
				hi.setDurationDays(null);

			try {
				long pid = rs.getLong("prescription_id");
				if (!rs.wasNull())
					hi.setPrescriptionId(pid);
			} catch (SQLException ignore) {
			}
		} catch (SQLException ignore) {
		}

		return hi;
	}

	public java.util.List<com.mediscan.model.HealthIssue> listByMemberBetween(long memberId, java.time.Instant from,
			java.time.Instant to) {
		String sql = """
				SELECT id, member_id, name, description, occurred_at, created_at, updated_at, resolved_at, status, severity, prescription_id,
				DATEDIFF(COALESCE(resolved_at, CURRENT_DATE), occurred_at) AS duration_days
				FROM health_issue
				WHERE member_id = ?
				AND occurred_at >= ? AND occurred_at < ?
				ORDER BY occurred_at ASC
				""";
		try (var c = com.mediscan.db.DBConnection.getInstance().getConnection(); var ps = c.prepareStatement(sql)) {
			ps.setLong(1, memberId);
			ps.setTimestamp(2, java.sql.Timestamp.from(from));
			ps.setTimestamp(3, java.sql.Timestamp.from(to));
			try (var rs = ps.executeQuery()) {
				java.util.List<com.mediscan.model.HealthIssue> out = new java.util.ArrayList<>();
				while (rs.next())
					out.add(map(rs));
				return out;
			}
		} catch (java.sql.SQLException e) {
			throw new RuntimeException("HealthIssueDAO.listByMemberBetween failed", e);
		}
	}

	public java.util.List<com.mediscan.model.HealthIssue> listByUserBetween(String userId, java.time.Instant from,
			java.time.Instant to) {
		String sql = """
				SELECT hi.id, hi.member_id, hi.name, hi.description, hi.occurred_at, hi.created_at, hi.updated_at, hi.resolved_at, hi.status, hi.severity, hi.prescription_id,
				DATEDIFF(COALESCE(hi.resolved_at, CURRENT_DATE), hi.occurred_at) AS duration_days
				FROM health_issue hi
				JOIN user_member m ON m.id = hi.member_id
				WHERE m.user_id = ?
				AND hi.occurred_at >= ? AND hi.occurred_at < ?
				ORDER BY hi.occurred_at ASC
				""";
		try (var c = com.mediscan.db.DBConnection.getInstance().getConnection(); var ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			ps.setTimestamp(2, java.sql.Timestamp.from(from));
			ps.setTimestamp(3, java.sql.Timestamp.from(to));
			try (var rs = ps.executeQuery()) {
				java.util.List<com.mediscan.model.HealthIssue> out = new java.util.ArrayList<>();
				while (rs.next())
					out.add(map(rs));
				return out;
			}
		} catch (java.sql.SQLException e) {
			throw new RuntimeException("HealthIssueDAO.listByUserBetween failed", e);
		}
	}

	public int deleteByPrescriptionId(long prescriptionId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return deleteByPrescriptionId(c, prescriptionId);
		} catch (SQLException e) {
			throw new RuntimeException("HealthIssueDAO.deleteByPrescriptionId failed", e);
		}
	}

	public int deleteByPrescriptionId(Connection conn, long prescriptionId) throws SQLException {
		String sql = "DELETE FROM health_issue WHERE prescription_id = ?";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, prescriptionId);
			return ps.executeUpdate();
		}
	}
}
