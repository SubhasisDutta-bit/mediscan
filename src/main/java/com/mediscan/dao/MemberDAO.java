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
import com.mediscan.model.Member;
import com.mediscan.model.Relationship;

public class MemberDAO {
	public List<Member> listActiveOrdered() {
		final String sql = "SELECT id,user_id, full_name, relationship, date_of_birth, sex, phone, notes, "
				+ "       is_active, is_primary " + "FROM user_member " + "WHERE is_active = TRUE "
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

	public List<Member> listActiveMemByUserId(String userId) {
		final String sql = "SELECT id,user_id, full_name, relationship, date_of_birth, sex, phone, notes, "
				+ "       is_active, is_primary " + "FROM user_member " + "WHERE is_active = TRUE and " + "user_id = ? "
				+ "ORDER BY is_primary DESC, full_name ASC";
		java.util.LinkedHashMap<Long, Member> unique = new java.util.LinkedHashMap<>();
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					Object idObj = rs.getObject("id");
					Long id = idObj != null ? ((Number) idObj).longValue() : null;
					Member m = map(rs);
					if (id == null) {
						// fallback: use hash of name to dedupe unnamed rows
						long key = -((long) (m.getFullName() != null ? m.getFullName().hashCode() : m.hashCode()));
						if (!unique.containsKey(key)) unique.put(key, m);
					} else {
						if (!unique.containsKey(id)) unique.put(id, m);
					}
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("MemberDAO.listActiveMemByUserId failed", e);
		}
		return new ArrayList<>(unique.values());
	}

	    public long insert(Member m) {
		final String sql = "INSERT INTO user_member (user_id,full_name, relationship, date_of_birth, sex, phone, notes, is_active, is_primary) "
			+ "VALUES (?,?, ?, ?, ?, ?, ?, ?, ?)";
		try (Connection c = DBConnection.getInstance().getConnection();
			PreparedStatement ps = c.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
			ps.setString(1, m.getUserId());
			ps.setString(2, m.getFullName());
			ps.setString(3, (m.getRelationship() != null ? m.getRelationship().name() : Relationship.OTHER.name()));
			if (m.getDateOfBirth() != null)
				ps.setDate(4, Date.valueOf(m.getDateOfBirth()));
			else
				ps.setNull(4, Types.DATE);
			ps.setString(5, m.getSex());
			ps.setString(6, m.getPhone());
			ps.setString(7, m.getNotes());
			ps.setBoolean(8, m.isActive());
			ps.setBoolean(9, m.isPrimary());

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

	public long insert(Connection c, Member m) {
		final String sql = "INSERT INTO user_member (user_id,full_name, relationship, date_of_birth, sex, phone, notes, is_active, is_primary) "
				+ "VALUES (?,?, ?, ?, ?, ?, ?, ?, ?)";
		try (PreparedStatement ps = c.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
			ps.setString(1, m.getUserId());
			ps.setString(2, m.getFullName());
			ps.setString(3, (m.getRelationship() != null ? m.getRelationship().name() : Relationship.OTHER.name()));
			if (m.getDateOfBirth() != null)
				ps.setDate(4, Date.valueOf(m.getDateOfBirth()));
			else
				ps.setNull(4, Types.DATE);
			ps.setString(5, m.getSex());
			ps.setString(6, m.getPhone());
			ps.setString(7, m.getNotes());
			ps.setBoolean(8, m.isActive());
			ps.setBoolean(9, m.isPrimary());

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
		final String sql = "UPDATE user_member SET "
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
		m.setUserId(rs.getString("user_id"));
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

	public Member getSelfMember(String userId) {
		final String sql = "SELECT id,user_id, full_name, relationship, date_of_birth, sex, phone, notes, "
				+ "is_active, is_primary " + "FROM user_member " + "WHERE relationship = ? AND user_id = ?";

		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, Relationship.SELF.name());
			ps.setString(2, userId);
			
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next())
					return map(rs);
			}
		} catch (SQLException e) {
			throw new RuntimeException("MemberDAO.getSelfMember failed", e);
		}
		return null;
	}

	/**
	 * Ensures that a SELF member exists for the given user. If it doesn't exist, creates one.
	 * This is useful for existing users who might not have a SELF member record.
	 */
	public Member ensureSelfMemberExists(String userId) {
		Member selfMember = getSelfMember(userId);
		if (selfMember == null) {
			// Try to create SELF member transactionally; if concurrent insert occurs, re-query.
			try (Connection c = DBConnection.getInstance().getConnection()) {
				boolean origAuto = c.getAutoCommit();
				try {
					c.setAutoCommit(false);
					com.mediscan.dao.UserProfileDAO profileDAO = new com.mediscan.dao.UserProfileDAO();
					com.mediscan.model.UserProfile profile = profileDAO.getProfile(userId);
					if (profile != null) {
						Member newSelfMember = new Member();
						newSelfMember.setUserId(userId);
						newSelfMember.setFullName((profile.getFirstName() != null ? profile.getFirstName() : "") + " " + (profile.getLastName() != null ? profile.getLastName() : ""));
						newSelfMember.setRelationship(Relationship.SELF);
						newSelfMember.setActive(true);
						newSelfMember.setPrimary(true);

						try {
							long memberId = insert(c, newSelfMember);
							c.commit();
							newSelfMember.setId(memberId);
							return newSelfMember;
						} catch (SQLException sqlEx) {
							try { c.rollback(); } catch (SQLException ignore) {}
							// Duplicate key inserted by another thread/process? Re-query and return existing
							if ("23505".equals(sqlEx.getSQLState())) {
								Member existing = getSelfMember(userId);
								if (existing != null) return existing;
							}
							throw sqlEx;
						}
					}
				} finally {
					try { c.setAutoCommit(origAuto); } catch (SQLException ignore) {}
				}
			} catch (Exception e) {
				throw new RuntimeException("Failed to create SELF member for user: " + userId, e);
			}
		}
		return selfMember;
	}

	public Member findById(Long id) throws SQLException {
		final String sql = "SELECT id, user_id, full_name, relationship, date_of_birth, sex, phone, notes, "
				+ "       is_active, is_primary " + "FROM user_member " + "WHERE id = ?";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setLong(1, id);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next())
					return map(rs);
			}
		}
		return null;
	}

	public boolean delete(Long id) throws SQLException {
		final String sql = "DELETE FROM user_member WHERE id = ?";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setLong(1, id);
			return ps.executeUpdate() > 0;
		}
	}

}
