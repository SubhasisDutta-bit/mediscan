package com.mediscan.model;

import java.sql.Timestamp;

public class UserAccount {
    private String userId;
    private String passwordHash;
    private String role;
    private Timestamp lastLoginAt;
    private boolean active = true;

    public String getUserId() { return userId; }
    public void setUserId(String v) { this.userId = v; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String v) { this.passwordHash = v; }
    public String getRole() { return role; }
    public void setRole(String v) { this.role = v; }
    public Timestamp getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(Timestamp v) { this.lastLoginAt = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { this.active = v; }
}
