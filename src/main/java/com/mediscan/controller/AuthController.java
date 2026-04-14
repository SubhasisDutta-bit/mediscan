package com.mediscan.controller;

import java.sql.Connection;
import java.sql.SQLException;

import com.mediscan.AppState;
import com.mediscan.dao.AuditLogDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.dao.UserAccountDAO;
import com.mediscan.dao.UserProfileDAO;
import com.mediscan.db.DBConnection;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;
import com.mediscan.model.Relationship;
import com.mediscan.model.UserAccount;
import com.mediscan.model.UserProfile;
import com.mediscan.util.PasswordUtil;

public class AuthController {
	private final UserAccountDAO userAccountDAO = new UserAccountDAO();
	private final UserProfileDAO userProfileDAO = new UserProfileDAO();
	private final MemberDAO memberDAO = new MemberDAO();

	private final AuditLogDAO auditLogDAO = new AuditLogDAO();

	public Principal login(String userId, String password) throws Exception {
		System.out.println("[AUTH] Attempting login for userId='" + userId + "'");
		UserAccount ua = userAccountDAO.findById(userId);
		if (ua == null || !ua.isActive()) {
			System.out.println("[AUTH] Login failed: user not found or inactive for '" + userId + "'");
			auditLogDAO.insert(userId, "LOGIN_FAILED", "user_account", null, "Invalid user or inactive");
			return null;
		}
		if (!PasswordUtil.verify(password, ua.getPasswordHash())) {
			System.out.println("[AUTH] Login failed: password mismatch for '" + userId + "'");
			auditLogDAO.insert(userId, "LOGIN_FAILED", "user_account", null, "Invalid password");
			return null;
		}
		userAccountDAO.updateLastLogin(userId);
		auditLogDAO.insert(userId, "LOGIN_SUCCESS", "user_account", null, "User logged in successfully");

		UserProfile profile = null;
		try {
			profile = userProfileDAO.getProfile(userId);
		} catch (Exception e) {
			System.out.println("[AUTH] Warning: failed to load profile for '" + userId + "': " + e.getMessage());
		}
		String displayName = null;
		String fullName = null;
		byte[] avatar = null;
		if (profile != null) {
			displayName = profile.getPreferredName();
			String fn = profile.getFirstName() != null ? profile.getFirstName() : "";
			String ln = profile.getLastName() != null ? profile.getLastName() : "";
			fullName = (fn + " " + ln).trim();
			avatar = profile.getAvatarImage();
		} else {
			displayName = userId;
			fullName = userId;
			avatar = null;
		}
		Principal principal = new Principal(userId, displayName != null && !displayName.isBlank() ? displayName : userId,
				ua.getRole());
		principal.setFullName(fullName);
		principal.setAvatarBytes(avatar);
		
		// Ensure SELF member exists for this user (for existing users who might not have one)
		memberDAO.ensureSelfMemberExists(userId);
		
		// Store current user globally in AppState
		AppState.get().setCurrentUser(principal);
		
		return principal;
	}

	public boolean register(String userId, String firstName, String lastName, String rawPassword) throws Exception {

		try (Connection conn = DBConnection.getInstance().getConnection()) {
			conn.setAutoCommit(false);

			try {

				if (userAccountDAO.exists(conn, userId)) {
					conn.rollback();
					return false;
				}

				String hash = PasswordUtil.hash(rawPassword);
				userAccountDAO.insert(conn, userId, hash, "USER");
				userProfileDAO.insert(conn, userId, firstName.trim(), lastName.trim());

				Member self = new Member();
				self.setFullName(firstName.trim() + " " + lastName.trim());
				self.setUserId(userId);
				self.setRelationship(Relationship.SELF);
				self.setActive(true);
				self.setPrimary(true);

				memberDAO.insert(conn, self);
				conn.commit();
				
				auditLogDAO.insert(userId, "REGISTER", "user_account", null, "User registered successfully");
				return true;

			} catch (SQLException sqlEx) {

				try {
					conn.rollback();
				} catch (SQLException ignore) {
				}
				if ("23505".equals(sqlEx.getSQLState())) {
					System.out.println("[AUTH] Register failed: duplicate user '" + userId + "'");
					return false;
				}
				throw sqlEx;
			} catch (Exception ex) {
				try {
					conn.rollback();
				} catch (SQLException ignore) {
				}
				System.out.println("[AUTH] Register error for user '" + userId + "': " + ex.getMessage());
				throw ex;
			} finally {
				try {
					conn.setAutoCommit(true);
				} catch (SQLException ignore) {
				}
			}
		}
	}

}
