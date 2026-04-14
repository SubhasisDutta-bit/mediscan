package com.mediscan;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

import com.mediscan.dao.MemberDAO;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;

public final class AppState {
	private static final AppState I = new AppState();

	public static AppState get() {
		return I;
	}

	private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);
	private Member selectedMember;
	private Principal currentUser;

	public Member getSelectedMember() {
		return selectedMember;
	}

	public void setSelectedMember(Member m) {
		Member old = this.selectedMember;
		this.selectedMember = m;
		pcs.firePropertyChange("selectedMember", old, m);
	}

	public void onSelectedMemberChange(PropertyChangeListener l) {
		pcs.addPropertyChangeListener("selectedMember", l);
	}

	public Principal getCurrentUser() {
		return currentUser;
	}

	public void setCurrentUser(Principal principal) {
		Principal old = this.currentUser;
		this.currentUser = principal;
		pcs.firePropertyChange("currentUser", old, principal);
	}

	public void onCurrentUserChange(PropertyChangeListener l) {
		pcs.addPropertyChangeListener("currentUser", l);
	}

	/**
	 * Gets the current user's SELF member record. This represents the logged-in
	 * user as a member, allowing them to manage their own health data.
	 */
	public Member getCurrentUserSelfMember() {
		Principal currentUser = getCurrentUser();
		if (currentUser == null) {
			return null;
		}

		MemberDAO memberDAO = new MemberDAO();
		return memberDAO.ensureSelfMemberExists(currentUser.getUserId());
	}
}
