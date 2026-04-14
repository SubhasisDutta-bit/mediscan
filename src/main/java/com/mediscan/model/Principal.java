package com.mediscan.model;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

public class Principal {
	private final String userId;
	private final String displayName;
	private final String role;
	private byte[] avatarBytes;
	private String fullName;
	private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);

	public Principal(String userId, String displayName, String role) {
		this.userId = userId;
		this.displayName = displayName;
		this.role = role;
	}

	public String getUserId() {
		return userId;
	}

	public String getDisplayName() {
		return displayName;
	}

	public String getRole() {
		return role;
	}

	public byte[] getAvatarBytes() {
		return avatarBytes;
	}

	public void setAvatarBytes(byte[] newBytes) {
		byte[] old = this.avatarBytes;
		this.avatarBytes = newBytes;
		pcs.firePropertyChange("avatarBytes", old, newBytes);
	}

	public PropertyChangeSupport getPcs() {
		return pcs;
	}

	public void addPropertyChangeListener(PropertyChangeListener l) {
		pcs.addPropertyChangeListener(l);
	}

	public void addPropertyChangeListener(String prop, PropertyChangeListener l) {
		pcs.addPropertyChangeListener(prop, l);
	}

	public void removePropertyChangeListener(PropertyChangeListener l) {
		pcs.removePropertyChangeListener(l);
	}

	public String getFullName() {
		return fullName;
	}

	public void setFullName(String newFullName) {
		String oldFullName=this.fullName;		
		this.fullName = newFullName;
		pcs.firePropertyChange("fullName", oldFullName, newFullName);
	}

}
