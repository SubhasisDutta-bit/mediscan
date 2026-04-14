package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;

import com.mediscan.db.DBConnection;
import com.mediscan.model.MemberAvatar;

public class MemberAvatarDAO {
	public Optional<MemberAvatar> findByMemberId(long memberId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return findByMemberId(c, memberId);
		} catch (SQLException e) {
			throw new RuntimeException("findByMemberId failed", e);
		}
	}

	public Optional<MemberAvatar> findByMemberId(Connection conn, long memberId) throws SQLException {
		final String sql = """
				SELECT member_id, mime_type, avatar_bytes, width_px, height_px, checksum_sha1, updated_at
				FROM member_avatar
				WHERE member_id = ?
				""";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return Optional.of(map(rs));
				}
				return Optional.empty();
			}
		}
	}

	public int delete(long memberId) {
		try (Connection c = DBConnection.getInstance().getConnection()) {
			return delete(c, memberId);
		} catch (SQLException e) {
			throw new RuntimeException("delete failed", e);
		}
	}

	public int delete(Connection conn, long memberId) throws SQLException {
		final String sql = "DELETE FROM member_avatar WHERE member_id = ?";
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, memberId);
			return ps.executeUpdate();
		}
	}

	public void upsert(Connection conn, long memberId, String mime, byte[] bytes, int w, int h, String sha1)
			throws SQLException {
		String sql = "INSERT INTO member_avatar(member_id, mime_type, avatar_bytes, width_px, height_px, checksum_sha1, updated_at) "
			+ "VALUES (?, ?, ?, ?, ?, ?, now()) "
			+ "ON DUPLICATE KEY UPDATE mime_type=VALUES(mime_type), avatar_bytes=VALUES(avatar_bytes), "
			+ "width_px=VALUES(width_px), height_px=VALUES(height_px), checksum_sha1=VALUES(checksum_sha1), updated_at=NOW()";
		try (var ps = conn.prepareStatement(sql)) {
			ps.setLong(1, memberId);
			ps.setString(2, mime);
			ps.setBytes(3, bytes);
			ps.setInt(4, w);
			ps.setInt(5, h);
			ps.setString(6, sha1);
			ps.executeUpdate();
		}
	}

	private MemberAvatar map(ResultSet rs) throws SQLException {
		MemberAvatar a = new MemberAvatar();
		a.setMemberId(rs.getLong("member_id"));
		a.setMimeType(rs.getString("mime_type"));
		a.setAvatarBytes(rs.getBytes("avatar_bytes"));
		a.setWidthPx(rs.getInt("width_px"));
		a.setHeightPx(rs.getInt("height_px"));
		a.setChecksumSha1(rs.getString("checksum_sha1"));
		Timestamp ts = rs.getTimestamp("updated_at");
		a.setUpdatedAt(ts != null ? ts.toInstant() : null);
		return a;
	}

}
