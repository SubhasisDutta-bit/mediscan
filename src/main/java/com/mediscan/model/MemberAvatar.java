package com.mediscan.model;

public class MemberAvatar {
	private long memberId;
	private String mimeType;
	private byte[] avatarBytes;
	private int widthPx;
	private int heightPx;
	private String checksumSha1;
	private java.time.Instant updatedAt;

	public long getMemberId() {
		return memberId;
	}

	public void setMemberId(long memberId) {
		this.memberId = memberId;
	}

	public String getMimeType() {
		return mimeType;
	}

	public void setMimeType(String mimeType) {
		this.mimeType = mimeType;
	}

	public byte[] getAvatarBytes() {
		return avatarBytes;
	}

	public void setAvatarBytes(byte[] avatarBytes) {
		this.avatarBytes = avatarBytes;
	}

	public int getWidthPx() {
		return widthPx;
	}

	public void setWidthPx(int widthPx) {
		this.widthPx = widthPx;
	}

	public int getHeightPx() {
		return heightPx;
	}

	public void setHeightPx(int heightPx) {
		this.heightPx = heightPx;
	}

	public String getChecksumSha1() {
		return checksumSha1;
	}

	public void setChecksumSha1(String checksumSha1) {
		this.checksumSha1 = checksumSha1;
	}

	public java.time.Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(java.time.Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

}
