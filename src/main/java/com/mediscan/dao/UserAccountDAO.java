package com.mediscan.dao;

import com.mediscan.db.DBConnection;
import com.mediscan.model.UserAccount;
import java.sql.*;

public class UserAccountDAO {

	public boolean exists(String userId) throws Exception {
		String sql = "SELECT 1 FROM user_account WHERE LOWER(user_id)=LOWER(?)";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next();
			}
		}
	}

	public boolean exists(Connection c, String userId) throws Exception {
		String sql = "SELECT 1 FROM user_account WHERE LOWER(user_id)=LOWER(?)";
		try (PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next();
			}
		}
	}

	public void insert(Connection c, String userId, String passwordHash, String role) throws Exception {
		String sql = "INSERT INTO user_account (user_id, password_hash, role, created_at, updated_at,is_active) VALUES (?,?,?,?,?,?)";
		Timestamp now = new Timestamp(System.currentTimeMillis());
		try (PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			ps.setString(2, passwordHash);
			ps.setString(3, role);
			ps.setTimestamp(4, now);
			ps.setTimestamp(5, now);
			ps.setBoolean(6, true);
			ps.executeUpdate();
		}
	}

	public void insert(String userId, String passwordHash, String role) throws Exception {
		String sql = "INSERT INTO user_account (user_id, password_hash, role, created_at, updated_at,is_active) VALUES (?,?,?,?,?,?)";
		Timestamp now = new Timestamp(System.currentTimeMillis());
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			ps.setString(2, passwordHash);
			ps.setString(3, role);
			ps.setTimestamp(4, now);
			ps.setTimestamp(5, now);
			ps.setBoolean(6, true);
			ps.executeUpdate();
		}
	}

	public UserAccount findById(String userId) throws Exception {
		String sql = "SELECT user_id, password_hash, role, last_login_at,is_active FROM user_account WHERE LOWER(user_id)=LOWER(?)";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					UserAccount ua = new UserAccount();
					ua.setUserId(rs.getString("user_id"));
					ua.setPasswordHash(rs.getString("password_hash"));
					ua.setRole(rs.getString("role"));
					ua.setLastLoginAt(rs.getTimestamp("last_login_at"));
					ua.setActive(rs.getBoolean("is_active"));
					return ua;
				}
			}
		}
		return null;
	}

	public void updateLastLogin(String userId) throws Exception {
		String sql = "UPDATE user_account SET last_login_at=?, updated_at=? WHERE user_id=?";
		Timestamp now = new Timestamp(System.currentTimeMillis());
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setTimestamp(1, now);
			ps.setTimestamp(2, now);
			ps.setString(3, userId);
			ps.executeUpdate();
		}
	}

	public Timestamp findLastLogin(String userId) throws Exception {
		String sql = "SELECT last_login_at FROM user_account WHERE LOWER(user_id)=LOWER(?)";
		try (Connection c = DBConnection.getInstance().getConnection();
				PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, userId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return rs.getTimestamp("last_login_at");
				}
			}
		}
		return null;
	}
}
