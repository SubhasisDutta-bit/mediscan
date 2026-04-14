
package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.sql.Types;

import com.mediscan.db.DBConnection;
import com.mediscan.model.UserProfile;

public class UserProfileDAO {

	public void insert(String userId, String first, String last) throws Exception {
		String sql = "INSERT INTO user_profile (user_id, first_name, last_name, created_at, updated_at) VALUES (?,?,?,?,?)";
		Timestamp now = new Timestamp(System.currentTimeMillis());
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			ps.setString(2, first);
			ps.setString(3, last);
			ps.setTimestamp(4, now);
			ps.setTimestamp(5, now);
			ps.executeUpdate();
		}
	}

	public void insert(Connection c, String userId, String first, String last) throws Exception {
		String sql = "INSERT INTO user_profile (user_id, first_name, last_name, created_at, updated_at) VALUES (?,?,?,?,?)";
		Timestamp now = new Timestamp(System.currentTimeMillis());
		try (PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			ps.setString(2, first);
			ps.setString(3, last);
			ps.setTimestamp(4, now);
			ps.setTimestamp(5, now);
			ps.executeUpdate();
		}
	}

	public UserProfile getProfile(String userId) throws Exception {
		// Query only core columns first to avoid SQL errors on older schemas
		String sql = "SELECT user_id, first_name, last_name, preferred_name FROM user_profile WHERE LOWER(user_id)=LOWER(?)";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			try (ResultSet rs = ps.executeQuery()) {
				if (!rs.next()) return null;
				UserProfile p = new UserProfile();
				p.setUserId(rs.getString("user_id"));
				p.setFirstName(rs.getString("first_name"));
				p.setLastName(rs.getString("last_name"));
				p.setPreferredName(rs.getString("preferred_name"));

				// Check for optional columns using metadata before selecting them
				boolean hasCurrentAddress = false;
				boolean hasAvatar = false;
				try (ResultSet cols = c.getMetaData().getColumns(null, null, "user_profile", "current_address_id")) {
					hasCurrentAddress = cols.next();
				}
				try (ResultSet cols = c.getMetaData().getColumns(null, null, "user_profile", "avatar_image")) {
					hasAvatar = cols.next();
				}

				if (hasCurrentAddress || hasAvatar) {
					String extraSql = "SELECT " + (hasCurrentAddress ? "current_address_id" : "NULL") + ", " + (hasAvatar ? "avatar_image" : "NULL") + " FROM user_profile WHERE LOWER(user_id)=LOWER(?)";
					try (PreparedStatement ps2 = c.prepareStatement(extraSql)) {
						ps2.setString(1, userId);
						try (ResultSet rs2 = ps2.executeQuery()) {
							if (rs2.next()) {
								if (hasCurrentAddress) {
									long aid = rs2.getLong(1);
									p.setCurrentAddressId(rs2.wasNull() ? null : aid);
								} else {
									p.setCurrentAddressId(null);
								}
								if (hasAvatar) {
									p.setAvatarImage(rs2.getBytes(2));
								} else {
									p.setAvatarImage(null);
								}
							}
						}
					}
				} else {
					p.setCurrentAddressId(null);
					p.setAvatarImage(null);
				}

				return p;
			}
		}
	}

	public byte[] findAvatarBytesByUserId(String userId) throws Exception {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			// Check if avatar_image column exists
			boolean hasAvatar = false;
			try (ResultSet cols = c.getMetaData().getColumns(null, null, "user_profile", "avatar_image")) {
				hasAvatar = cols.next();
			}
			if (!hasAvatar) return null;
			String sql = "SELECT avatar_image FROM user_profile WHERE LOWER(user_id)=LOWER(?)";
			try (PreparedStatement ps = c.prepareStatement(sql)) {
				ps.setString(1, userId);
				try (ResultSet rs = ps.executeQuery()) {
					if (!rs.next()) return null;
					return rs.getBytes("avatar_image");
				}
			}
		}
	}

	public String getDisplayName(String userId) throws Exception {
		// Use DB-agnostic concatenation: COALESCE(NULLIF(TRIM(preferred_name), ''), TRIM(CONCAT(first_name, ' ', last_name)))
		String sql = "SELECT COALESCE(NULLIF(TRIM(preferred_name), ''), TRIM(CONCAT(first_name, ' ', last_name))) AS display_name FROM user_profile WHERE LOWER(user_id)=LOWER(?)";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? rs.getString("display_name") : null;
			}
		}
	}

	public byte[] getAvatar(String userId) throws Exception {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			boolean hasAvatar = false;
			try (ResultSet cols = c.getMetaData().getColumns(null, null, "user_profile", "avatar_image")) {
				hasAvatar = cols.next();
			}
			if (!hasAvatar) return null;
			String sql = "SELECT avatar_image FROM user_profile WHERE LOWER(user_id)=LOWER(?)";
			try (PreparedStatement ps = c.prepareStatement(sql)) {
				ps.setString(1, userId);
				try (ResultSet rs = ps.executeQuery()) {
					return rs.next() ? rs.getBytes("avatar_image") : null;
				}
			}
		}
	}

	public void updateAvatar(String userId, byte[] bytes, String mime) throws Exception {
		String sql = "UPDATE user_profile SET avatar_image=?, avatar_mime=?, avatar_size=?, updated_at=NOW() WHERE LOWER(user_id)=LOWER(?)";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setBytes(1, bytes);
			ps.setString(2, mime);
			ps.setInt(3, bytes != null ? bytes.length : 0);
			ps.setString(4, userId);
			ps.executeUpdate();
		}
	}

	public void updateNames(String userId, String first, String last, String preferred) throws Exception {
		String sql = "UPDATE user_profile SET first_name=?, last_name=?, preferred_name=?, updated_at=NOW() WHERE LOWER(user_id)=LOWER(?)";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, first);
			ps.setString(2, last);
			ps.setString(3, preferred);
			ps.setString(4, userId);
			ps.executeUpdate();
		}
	}

	public void setCurrentAddress(String userId, Long addressId) throws Exception {
		String sql = "UPDATE user_profile SET current_address_id=?, updated_at=NOW() WHERE LOWER(user_id)=LOWER(?)";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			if (addressId == null)
				ps.setNull(1, Types.BIGINT);
			else
				ps.setLong(1, addressId);
			ps.setString(2, userId);
			ps.executeUpdate();
		}
	}
}
