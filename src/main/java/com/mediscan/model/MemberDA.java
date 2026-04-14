package com.mediscan.model;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;

public class MemberDA {
	public List<Member> listActiveOrdered() {
		final String sql = "SELECT id, full_name, relationship, date_of_birth, sex, phone, notes, "
				+ "       is_active, is_primary " + "FROM member " + "WHERE is_active = TRUE "
				+ "ORDER BY is_primary DESC, full_name ASC";
		List<Member> out = new ArrayList<>();
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {

			while (rs.next())
				out.add(map(rs));
		} catch (SQLException e) {
			throw new RuntimeException("MemberDAO.listActiveOrdered failed", e);
		}
		return out;
	}

	    public long insert(Member m) {
		final String sql = "INSERT INTO member (full_name, relationship, date_of_birth, sex, phone, notes, is_active, is_primary) "
			+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
		try (Connection c = DBConnection.getInstance().getConnection();
			PreparedStatement ps = c.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {

			ps.setString(1, m.getFullName());
			ps.setString(2, (m.getRelationship() != null ? m.getRelationship().name() : Relationship.OTHER.name()));
			if (m.getDateOfBirth() != null)
				ps.setDate(3, Date.valueOf(m.getDateOfBirth()));
			else
				ps.setNull(3, Types.DATE);
			ps.setString(4, m.getSex());
			ps.setString(5, m.getPhone());
			ps.setString(6, m.getNotes());
			ps.setBoolean(7, m.isActive()); // BOOLEAN
			ps.setBoolean(8, m.isPrimary()); // BOOLEAN

			int affected = ps.executeUpdate();
			if (affected > 0) {
				try (ResultSet rs = ps.getGeneratedKeys()) {
					if (rs.next()) return rs.getLong(1);
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("MemberDAO.insert failed", e);
		}
		return -1L;
	}

	// Optional: simple update for edits (kept tiny; expand later as needed)
	public int update(Member m) {
		final String sql = "UPDATE member SET "
				+ "  full_name = ?, relationship = ?, date_of_birth = ?, sex = ?, phone = ?, notes = ?, "
				+ "  is_active = ?, is_primary = ?, updated_at = now() " + "WHERE id = ?";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {

			ps.setString(1, m.getFullName());
			ps.setString(2, (m.getRelationship() != null ? m.getRelationship().name() : Relationship.OTHER.name()));
			if (m.getDateOfBirth() != null)
				ps.setDate(3, Date.valueOf(m.getDateOfBirth()));
			else
				ps.setNull(3, Types.DATE);
			ps.setString(4, m.getSex());
			ps.setString(5, m.getPhone());
			ps.setString(6, m.getNotes());
			ps.setBoolean(7, m.isActive());
			ps.setBoolean(8, m.isPrimary());
			ps.setLong(9, m.getId());

			return ps.executeUpdate();
		} catch (SQLException e) {
			throw new RuntimeException("MemberDAO.update failed", e);
		}
	}

	private Member map(ResultSet rs) throws SQLException {
		Member m = new Member();
		m.setId(rs.getLong("id"));
		m.setFullName(rs.getString("full_name"));
		m.setRelationship(Relationship.fromString(rs.getString("relationship")));

		Date dob = rs.getDate("date_of_birth"); // DATE → LocalDate
		m.setDateOfBirth(dob != null ? dob.toLocalDate() : null);

		m.setSex(rs.getString("sex"));
		m.setPhone(rs.getString("phone"));
		m.setNotes(rs.getString("notes"));
		m.setActive(rs.getBoolean("is_active")); // BOOLEAN
		m.setPrimary(rs.getBoolean("is_primary")); // BOOLEAN
		return m;
	}
}
