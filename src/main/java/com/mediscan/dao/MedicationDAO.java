package com.mediscan.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.Medication;

public class MedicationDAO {
	public List<Medication> listByMember(long memberId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return listByMember(c, memberId);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationDAO.listByMember failed", e);
		}
	}

	public long insert(Medication m) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return insert(c, m);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationDAO.insert failed", e);
		}
	}

	public int update(Medication m) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return update(c, m);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationDAO.update failed", e);
		}
	}

	/* ---------- Transaction-friendly (caller supplies Connection) ---------- */

	public List<Medication> listByMember(Connection conn, long memberId) throws SQLException {
		boolean hasPrice = tableHasColumn(conn, "medication", "price_per_unit");
		String sql = "SELECT id, member_id, name, strength, form, route, dose, instructions, "
				+ "       is_prn, start_date, end_date, health_issue_id, total_quantity, remaining_quantity, day_mask, "
				+ "       DATEDIFF(end_date, CURRENT_DATE) as days_remaining, "
				+ "       (CURRENT_DATE >= start_date AND (end_date IS NULL OR CURRENT_DATE <= end_date)) as is_active_today, "
				+ "       prescription_id "
			+ (hasPrice ? ", price_per_unit " : " ")
			+ "FROM medication WHERE member_id = ? AND (end_date IS NULL OR end_date >= CURRENT_DATE) "
			+ "ORDER BY name ASC, start_date DESC";
		List<Medication> out = new ArrayList<>();
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next())
					out.add(map(rs));
			}
		}

		// If medication table doesn't have price info or some rows are missing price,
		// try to enrich from recent prescription_medicine entries for the same member.
		for (Medication m : out) {
			if (m.getPricePerUnit() == null || m.getPricePerUnit() <= 0) {
				double lastPrice = fetchLastPrescriptionPrice(conn, memberId, m.getName());
				if (lastPrice > 0) m.setPricePerUnit(lastPrice);
			}
		}
		return out;
	}

	/**
	 * Fetch the most recent price_per_unit from prescription_medicine for the given member and medicine name.
	 * Returns -1 if not found.
	 */
	private double fetchLastPrescriptionPrice(Connection conn, long memberId, String medicineName) {
		if (medicineName == null || medicineName.trim().isEmpty()) return -1;
		String sql = "SELECT pm.price_per_unit FROM prescription_medicine pm "
			+ "JOIN prescription p ON p.id = pm.prescription_id "
			+ "WHERE p.member_id = ? AND LOWER(pm.medicine_name) = LOWER(?) AND pm.price_per_unit IS NOT NULL "
			+ "ORDER BY pm.created_at DESC LIMIT 1";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, memberId);
			ps.setString(2, medicineName);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					Object o = rs.getObject(1);
					if (o instanceof Number) return ((Number) o).doubleValue();
				}
			}
		} catch (SQLException e) {
			// ignore - best-effort enrichment
		}
		return -1;
	}

	public long insert(Connection conn, Medication m) throws SQLException {
		boolean hasPrice = tableHasColumn(conn, "medication", "price_per_unit");
		// Always insert core columns first; set price via a subsequent UPDATE if column exists.
		String sql = "INSERT INTO medication(member_id, name, strength, form, route, dose, instructions, "
				+ "                       is_prn, start_date, end_date, health_issue_id, total_quantity, remaining_quantity, day_mask, prescription_id) "
			+ "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
		try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
			// bind without price column
			bind(ps, m, false);
			int affected = ps.executeUpdate();
			if (affected > 0) {
				try (ResultSet rs = ps.getGeneratedKeys()) {
					if (rs.next()) {
						long id = rs.getLong(1);
						// If DB has price column and medication has price, update it separately.
						if (hasPrice && m.getPricePerUnit() != null) {
							try (PreparedStatement ups = conn.prepareStatement("UPDATE medication SET price_per_unit = ? WHERE id = ?")) {
								ups.setDouble(1, m.getPricePerUnit());
								ups.setLong(2, id);
								ups.executeUpdate();
							} catch (SQLException e) {
								// Best-effort: ignore if column missing or UPDATE fails on older schemas
								System.out.println("[MED] Warning: failed to persist price_per_unit for medication id=" + id + " - " + e.getMessage());
							}
						}
						return id;
					}
				}
			}
			return -1L;
		}
	}

	public int update(Connection conn, Medication m) throws SQLException {
		boolean hasPrice = tableHasColumn(conn, "medication", "price_per_unit");
		String sql = "UPDATE medication SET " + " name=?, strength=?, form=?, route=?, dose=?, instructions=?, "
				+ " is_prn=?, start_date=?, end_date=?, health_issue_id=?, total_quantity=?, remaining_quantity=?, day_mask=?, prescription_id=? "
				+ (hasPrice ? ", price_per_unit=?" : "")
				+ ", updated_at = now() WHERE id=? AND member_id=?";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			int i = 1;
			ps.setString(i++, m.getName());
			ps.setString(i++, m.getStrength());
			ps.setString(i++, m.getForm());
			ps.setString(i++, m.getRoute());
			ps.setString(i++, m.getDose());
			ps.setString(i++, m.getInstructions());
			ps.setBoolean(i++, m.isPrn());
			if (m.getStartDate() != null)
				ps.setDate(i++, Date.valueOf(m.getStartDate()));
			else
				ps.setNull(i++, Types.DATE);
			if (m.getEndDate() != null)
				ps.setDate(i++, Date.valueOf(m.getEndDate()));
			else
				ps.setNull(i++, Types.DATE);
			if (m.getHealthIssueId() != null)
				ps.setLong(i++, m.getHealthIssueId());
			else
				ps.setNull(i++, Types.BIGINT);
			
			if (m.getTotalQuantity() != null)
				ps.setInt(i++, m.getTotalQuantity());
			else
				ps.setNull(i++, Types.INTEGER);
				
			if (m.getRemainingQuantity() != null)
				ps.setInt(i++, m.getRemainingQuantity());
			else
				ps.setNull(i++, Types.INTEGER);
				
			ps.setString(i++, m.getDayMask() != null ? m.getDayMask() : "1111111");

			if (m.getPrescriptionId() != null)
				ps.setLong(i++, m.getPrescriptionId());
			else
				ps.setNull(i++, Types.BIGINT);

			if (hasPrice) {
				if (m.getPricePerUnit() != null)
					ps.setDouble(i++, m.getPricePerUnit());
				else
					ps.setNull(i++, Types.DECIMAL);
			}
			ps.setLong(i++, m.getId());
			ps.setLong(i, m.getMemberId());
			return ps.executeUpdate();
		}
	}

	/* ---------- Helpers ---------- */

	private void bind(PreparedStatement ps, Medication m, boolean hasPrice) throws SQLException {
		int i = 1;
		ps.setLong(i++, m.getMemberId());
		ps.setString(i++, m.getName());
		ps.setString(i++, m.getStrength());
		ps.setString(i++, m.getForm());
		ps.setString(i++, m.getRoute());
		ps.setString(i++, m.getDose());
		ps.setString(i++, m.getInstructions());
		ps.setBoolean(i++, m.isPrn());
		if (m.getStartDate() != null)
			ps.setDate(i++, Date.valueOf(m.getStartDate()));
		else
			ps.setNull(i++, Types.DATE);
		if (m.getEndDate() != null)
			ps.setDate(i++, Date.valueOf(m.getEndDate()));
		else
			ps.setNull(i++, Types.DATE);
		if (m.getHealthIssueId() != null)
			ps.setLong(i++, m.getHealthIssueId());
		else
			ps.setNull(i++, Types.BIGINT);
			
		if (m.getTotalQuantity() != null)
			ps.setInt(i++, m.getTotalQuantity());
		else
			ps.setNull(i++, Types.INTEGER);
			
		if (m.getRemainingQuantity() != null)
			ps.setInt(i++, m.getRemainingQuantity());
		else
			ps.setNull(i++, Types.INTEGER);
			
		ps.setString(i++, m.getDayMask() != null ? m.getDayMask() : "1111111");
			
		if (m.getPrescriptionId() != null)
			ps.setLong(i++, m.getPrescriptionId());
		else
			ps.setNull(i++, Types.BIGINT);
			
		if (hasPrice) {
			if (m.getPricePerUnit() != null)
				ps.setDouble(i++, m.getPricePerUnit());
			else
				ps.setNull(i++, Types.DECIMAL);
		}
	}

	private Medication map(ResultSet rs) throws SQLException {
		Medication m = new Medication();
		m.setId(rs.getLong("id"));
		m.setMemberId(rs.getLong("member_id"));
		m.setName(rs.getString("name"));
		m.setStrength(rs.getString("strength"));
		m.setForm(rs.getString("form"));
		m.setRoute(rs.getString("route"));
		m.setDose(rs.getString("dose"));
		m.setInstructions(rs.getString("instructions"));
		m.setPrn(rs.getBoolean("is_prn"));

		Date sd = rs.getDate("start_date");
		m.setStartDate(sd != null ? sd.toLocalDate() : null);
		Date ed = rs.getDate("end_date");
		m.setEndDate(ed != null ? ed.toLocalDate() : null);

		Object hi = rs.getObject("health_issue_id");
		m.setHealthIssueId(hi != null ? ((Number) hi).longValue() : null);

		// Handle price_per_unit (may be missing from older schemas)
		try {
			Object price = rs.getObject("price_per_unit");
			m.setPricePerUnit(price != null ? ((Number) price).doubleValue() : null);
		} catch (SQLException e) {
			// Column not present; leave as null
			m.setPricePerUnit(null);
		}

		// Handle missing schema columns dynamically
		try {
			m.setTotalQuantity(rs.getInt("total_quantity"));
			if (rs.wasNull()) m.setTotalQuantity(null);
			
			m.setRemainingQuantity(rs.getInt("remaining_quantity"));
			if (rs.wasNull()) m.setRemainingQuantity(null);
			
			m.setDayMask(rs.getString("day_mask"));
			
			m.setDaysRemaining(rs.getInt("days_remaining"));
			if (rs.wasNull()) m.setDaysRemaining(null);
			
			m.setIsActiveToday(rs.getBoolean("is_active_today"));
			if (rs.wasNull()) m.setIsActiveToday(null);
			
			long pid = rs.getLong("prescription_id");
			if (!rs.wasNull()) m.setPrescriptionId(pid);
		} catch (SQLException ignore) {}

		return m;
	}

	private boolean tableHasColumn(Connection conn, String tableName, String columnName) {
		try {
			java.sql.DatabaseMetaData md = conn.getMetaData();
			String catalog = null;
			try { catalog = conn.getCatalog(); } catch (Throwable ignore) {}
			String schema = null;
			try { schema = conn.getSchema(); } catch (Throwable ignore) {}
			// Try uppercase (DBConnection uses uppercase when ensuring schema)
			java.sql.ResultSet cols = md.getColumns(catalog, schema, tableName.toUpperCase(), columnName.toUpperCase());
			boolean exists = cols.next();
			cols.close();
			if (exists) return true;
			// Try as provided (original case) as fallback
			cols = md.getColumns(catalog, schema, tableName, columnName);
			exists = cols.next();
			cols.close();
			return exists;
		} catch (SQLException e) {
			return false;
		}
	}

	public int deleteByPrescriptionId(long prescriptionId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return deleteByPrescriptionId(c, prescriptionId);
		} catch (SQLException e) {
			throw new RuntimeException("MedicationDAO.deleteByPrescriptionId failed", e);
		}
	}

	public int deleteByPrescriptionId(Connection conn, long prescriptionId) throws SQLException {
		// fetch IDs first
		List<Long> medIds = new ArrayList<>();
		try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM medication WHERE prescription_id = ?")) {
			ps.setLong(1, prescriptionId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) medIds.add(rs.getLong(1));
			}
		}
		if (medIds.isEmpty()) return 0;
		// safely cascade delete dose times entirely to prevent constraint exceptions or orphaned records
		try {
			try (PreparedStatement ps = conn.prepareStatement("DELETE FROM medication_dose_time WHERE medication_id = ?")) {
				for (Long mid : medIds) { ps.setLong(1, mid); ps.executeUpdate(); }
			}
		} catch (SQLException ignore) {} // tolerate if table doesn't exist
		// also clear out logs if any were taken
		try {
			try (PreparedStatement ps2 = conn.prepareStatement("DELETE FROM medication_intake_log WHERE medication_id = ?")) {
				for (Long mid : medIds) { ps2.setLong(1, mid); ps2.executeUpdate(); }
			}
		} catch (SQLException ignore) {}
		
		String sql = "DELETE FROM medication WHERE prescription_id = ?";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, prescriptionId);
			return ps.executeUpdate();
		}
	}
}
