package com.mediscan.view;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.mediscan.AppState;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.Member;
import com.mediscan.model.Relationship;

public class MemberSelectorPanel extends JPanel {

	private static final long serialVersionUID = -2998600156684773250L;
	private final JComboBox<Member> combo = new JComboBox<>();
	private final MemberDAO dao = new MemberDAO();
	private Consumer<Member> onChange;

	public MemberSelectorPanel() {
		setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        setOpaque(false);
		add(combo);
		combo.setPreferredSize(new Dimension(260, 36));
        combo.putClientProperty("JComboBox.padding", new java.awt.Insets(4, 10, 4, 10));
        combo.putClientProperty("JComponent.roundRect", true);
        
		refresh();
		combo.addActionListener(e -> {
			if (onChange != null)
				onChange.accept(getSelected());
		});
	}

	public void refresh() {
		// Get members for current user
		String currentUserId = AppState.get().getCurrentUser() != null ? 
			AppState.get().getCurrentUser().getUserId() : null;
		
		List<Member> members;
		if (currentUserId != null) {
			members = dao.listActiveMemByUserId(currentUserId);
		} else {
			members = dao.listActiveOrdered();
		}
		
		combo.removeAllItems();
		
		// Ensure SELF member exists and is first in the list
		if (currentUserId != null) {
			Member selfMember = AppState.get().getCurrentUserSelfMember();
			if (selfMember != null) {
				// Check if SELF member is already in the list
				boolean selfMemberExists = members.stream()
					.anyMatch(m -> m.getRelationship() == Relationship.SELF);
				
				if (!selfMemberExists) {
					// Add SELF member at the beginning
					members.add(0, selfMember);
				}
			}
		}
		
		for (Member m : members) {
			combo.addItem(m);
		}
		
		if (combo.getItemCount() > 0) {
			// Select SELF member by default if available
			if (currentUserId != null) {
				Member selfMemberToSelect = AppState.get().getCurrentUserSelfMember();
				if (selfMemberToSelect != null) {
					for (int i = 0; i < combo.getItemCount(); i++) {
						Member member = combo.getItemAt(i);
						if (member.getRelationship() == Relationship.SELF) {
							combo.setSelectedIndex(i);
							return;
						}
					}
				}
			}
			combo.setSelectedIndex(0);
		}
	}

	public void setOnChange(Consumer<Member> handler) {
		this.onChange = handler;
	}

	public Member getSelected() {
		return (Member) combo.getSelectedItem();
	}
}
