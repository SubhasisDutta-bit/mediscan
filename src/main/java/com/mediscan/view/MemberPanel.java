package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;

import com.mediscan.AppState;
import com.mediscan.dao.MemberAvatarDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.AppEvent;
import com.mediscan.model.EventBus;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;
import com.mediscan.model.Relationship;

public class MemberPanel extends JPanel {
	private static final long serialVersionUID = 1934111640443838524L;
	private final MemberDAO dao = new MemberDAO();
	private final MemberTableModel model = new MemberTableModel();
	private final JTable table = new JTable(model);
	private final JButton btnAdd = new JButton("Add");
	private final JButton btnEdit = new JButton("Edit");
	private final JButton btnDelete = new JButton("Delete");
	private final MemberAvatarDAO avatarDao = new MemberAvatarDAO();
	private final Map<Long, ImageIcon> avatarCache = new HashMap<>();

	public MemberPanel(Principal principal) {
		setLayout(new BorderLayout(8, 8));
		JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
		top.add(new JLabel("Members"));
		top.add(btnAdd);
		top.add(btnEdit);
		top.add(btnDelete);
		add(top, BorderLayout.NORTH);

		table.setRowHeight(40);
		table.getColumnModel().getColumn(0).setMinWidth(48);
		table.getColumnModel().getColumn(0).setMaxWidth(48);
		table.getColumnModel().getColumn(0).setPreferredWidth(48);
		table.setFillsViewportHeight(true);
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		add(new JScrollPane(table), BorderLayout.CENTER);

		btnAdd.addActionListener(_ -> onAdd());
		btnEdit.addActionListener(_ -> onEdit());
		btnDelete.addActionListener(_ -> onDelete());
		loadAvatarAction();
		// Listen to current user changes in AppState
		AppState.get().onCurrentUserChange(e -> {
			Principal newUser = (Principal) e.getNewValue();
			if (newUser != null) {
				newUser.addPropertyChangeListener("avatarBytes",
						evt -> SwingUtilities.invokeLater(this::refreshSelfAvatar));
				newUser.addPropertyChangeListener("fullName",
						evt -> SwingUtilities.invokeLater(() -> refreshSelfName((String) evt.getNewValue())));
			}
		});

		reload();
	}

	private void loadAvatarAction() {
		JPopupMenu popup = new JPopupMenu();
		JMenuItem miChange = new JMenuItem("Change Avatar…");
		JMenuItem miRemove = new JMenuItem("Remove Avatar");
		popup.add(miChange);
		popup.add(miRemove);

		// Enable/disable based on selection and relationship
		table.addMouseListener(new java.awt.event.MouseAdapter() {
			private void showPopup(MouseEvent e) {
				if (!e.isPopupTrigger())
					return;
				int row = table.rowAtPoint(e.getPoint());
				if (row < 0)
					return;
				table.setRowSelectionInterval(row, row);
				Member m = model.getAt(row);

				boolean isSelf = (m.getRelationship() == Relationship.SELF);
				miChange.setEnabled(!isSelf);
				miRemove.setEnabled(!isSelf);

				popup.show(table, e.getX(), e.getY());
			}

			@Override
			public void mousePressed(MouseEvent e) {
				showPopup(e);
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				showPopup(e);
			}
		});

		// Change avatar
		miChange.addActionListener(e -> {
			int row = table.getSelectedRow();
			if (row < 0)
				return;
			Member m = model.getAt(row);
			if (m.getRelationship() == Relationship.SELF)
				return; // managed by profile

			JFileChooser fc = new JFileChooser();
			fc.setFileFilter(new FileNameExtensionFilter("Images (PNG, JPG)", "png", "jpg", "jpeg"));
			if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
				try (var conn = com.mediscan.db.DBConnection.getInstance().getConnection()) {
					BufferedImage img = ImageIO.read(fc.getSelectedFile());
					BufferedImage scaled = scaleToMax(img, 256);
					ByteArrayOutputStream bos = new ByteArrayOutputStream();
					// keep PNG for consistency
					ImageIO.write(scaled, "png", bos);
					byte[] bytes = bos.toByteArray();

					avatarDao.upsert(conn, m.getId(), "image/png", bytes, scaled.getWidth(), scaled.getHeight(), null);

					// refresh cache + table cell
					avatarCache.remove(m.getId());
					model.fireTableCellUpdated(row, 0);
				} catch (Exception ex) {
					JOptionPane.showMessageDialog(this, "Failed to set avatar: " + ex.getMessage(), "Error",
							JOptionPane.ERROR_MESSAGE);
				}
			}
		});

		// Remove avatar
		miRemove.addActionListener(e -> {
			int row = table.getSelectedRow();
			if (row < 0)
				return;
			Member m = model.getAt(row);
			if (m.getRelationship() == Relationship.SELF)
				return; // managed by profile
			int confirm = JOptionPane.showConfirmDialog(this, "Remove avatar for " + m.getFullName() + "?", "Confirm",
					JOptionPane.OK_CANCEL_OPTION);
			if (confirm == JOptionPane.OK_OPTION) {
				try (var conn = com.mediscan.db.DBConnection.getInstance().getConnection()) {
					avatarDao.delete(conn, m.getId());
					avatarCache.remove(m.getId());
					model.fireTableCellUpdated(row, 0);
				} catch (Exception ex) {
					JOptionPane.showMessageDialog(this, "Failed to remove avatar: " + ex.getMessage(), "Error",
							JOptionPane.ERROR_MESSAGE);
				}
			}
		});
	}

	private void refreshSelfName(String newFullName) {
		int idx = -1;
		for (int i = 0; i < model.getRowCount(); i++) {
			var m = model.getAt(i);
			if (m.getRelationship() == Relationship.SELF) {
				m.setFullName(newFullName);
				idx = i;
				break;
			}
		}
		if (idx >= 0)
			model.fireTableCellUpdated(idx, 1);
	}

	public void reload() {
		// Load members in background
		SwingWorker<List<Member>, Void> worker = new SwingWorker<List<Member>, Void>() {
			@Override
			protected List<Member> doInBackground() throws Exception {
				if (isCancelled())
					return new ArrayList<>();

				List<Member> members = dao.listActiveMemByUserId(getCurrentUserId());

				// Ensure SELF member exists and is first in the list
				Member selfMember = AppState.get().getCurrentUserSelfMember();
				if (selfMember != null) {
					// Check if SELF member is already in the list
					boolean selfMemberExists = members.stream().anyMatch(m -> m.getRelationship() == Relationship.SELF);

					if (!selfMemberExists) {
						// Add SELF member at the beginning
						members.add(0, selfMember);
					}
				}

				return members;
			}

			@Override
			protected void done() {
				if (isCancelled())
					return;

				try {
					List<Member> members = get();
					avatarCache.clear();
					model.setRows(members);
				} catch (Exception e) {
					System.err.println("Error loading members: " + e.getMessage());
					e.printStackTrace();
					model.setRows(new ArrayList<>());
				}
			}
		};

		worker.execute();
	}

	private void onAdd() {
		AddEditMemberDialog dlg = new AddEditMemberDialog(SwingUtilities.getWindowAncestor(this), null);
		dlg.setVisible(true);
		if (dlg.getResult() == AddEditMemberDialog.Result.SAVED) {
			Member member = dlg.getMember();
			member.setUserId(getCurrentUserId());
			dao.insert(member);

			// Save avatar if provided
			byte[] avatarBytes = dlg.getAvatarBytes();
			if (avatarBytes != null) {
				Long memberId = member.getId();
				if (memberId == null) {
					// If ID not set, we need to get it from the inserted member
					// This should not happen as insert should set the ID, but check anyway
					System.err.println("Member ID not set after insert, cannot save avatar");
				} else {
					try (var conn = com.mediscan.db.DBConnection.getInstance().getConnection()) {
						java.awt.image.BufferedImage img = javax.imageio.ImageIO
								.read(new java.io.ByteArrayInputStream(avatarBytes));
						if (img != null) {
							avatarDao.upsert(conn, memberId, "image/png", avatarBytes, img.getWidth(), img.getHeight(),
									null);
							avatarCache.remove(memberId); // Clear cache
						}
					} catch (Exception ex) {
						// Log but don't block member creation
						System.err.println("Failed to save avatar: " + ex.getMessage());
					}
				}
			}

			reload();
			onMemberSavedOrStatusChanged();
		}
	}

	private void onEdit() {
		int row = table.getSelectedRow();
		if (row < 0) {
			JOptionPane.showMessageDialog(this, "Select a row to edit.");
			return;
		}
		Member m = model.getAt(row);
		AddEditMemberDialog dlg = new AddEditMemberDialog(SwingUtilities.getWindowAncestor(this), m);
		dlg.setVisible(true);
		if (dlg.getResult() == AddEditMemberDialog.Result.SAVED) {
			Member member = dlg.getMember();
			member.setUserId(getCurrentUserId());
			dao.update(member);

			// Save or remove avatar if changed
			byte[] avatarBytes = dlg.getAvatarBytes();
			try (var conn = com.mediscan.db.DBConnection.getInstance().getConnection()) {
				if (avatarBytes == null) {
					// Remove avatar if null was explicitly set
					avatarDao.delete(conn, member.getId());
					avatarCache.remove(member.getId());
				} else {
					// Update avatar
					java.awt.image.BufferedImage img = javax.imageio.ImageIO
							.read(new java.io.ByteArrayInputStream(avatarBytes));
					if (img != null) {
						avatarDao.upsert(conn, member.getId(), "image/png", avatarBytes, img.getWidth(),
								img.getHeight(), null);
						avatarCache.remove(member.getId()); // Clear cache to reload
					}
				}
			} catch (Exception ex) {
				// Log but don't block member update
				System.err.println("Failed to save avatar: " + ex.getMessage());
			}

			reload();
			onMemberSavedOrStatusChanged();
		}
	}

	private void onDelete() {
		int row = table.getSelectedRow();
		if (row < 0) {
			JOptionPane.showMessageDialog(this, "Select a member to delete.");
			return;
		}

		Member member = model.getAt(row);
		String memberName = (member.getFullName() != null && !member.getFullName().isBlank()) ? member.getFullName()
				: "Member #" + member.getId();

		// Confirm deletion
		int result = JOptionPane.showConfirmDialog(this,
				"Are you sure you want to delete " + memberName + "?\n\n" + "This will permanently delete:\n"
						+ "• Member profile\n" + "• All BMI records\n" + "• All health issues\n"
						+ "• All medications and schedules\n" + "• All intake logs\n\n"
						+ "This action cannot be undone!",
				"Confirm Deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

		if (result == JOptionPane.YES_OPTION) {
			try {
				// Delete member (cascade will handle related records)
				dao.delete(member.getId());

				// Clear avatar cache
				avatarCache.remove(member.getId());

				// Reload the table
				reload();

				JOptionPane.showMessageDialog(this, memberName + " has been deleted successfully.", "Deletion Complete",
						JOptionPane.INFORMATION_MESSAGE);

				// Notify other components
				onMemberSavedOrStatusChanged();

			} catch (Exception e) {
				JOptionPane.showMessageDialog(this, "Error deleting member: " + e.getMessage(), "Deletion Error",
						JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	// ===== Table Model =====
	class MemberTableModel extends AbstractTableModel {
		static final long serialVersionUID = 5737855857613994718L;
		private final String[] cols = { "Avatar", "Name", "Relationship", "DOB", "Sex", "Phone", "Primary", "Active" };
		private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
		private List<Member> rows = new ArrayList<>();

		public void setRows(List<Member> list) {
			this.rows = list;
			fireTableDataChanged();
		}

		public Member getAt(int r) {
			return rows.get(r);
		}

		@Override
		public int getRowCount() {
			return rows.size();
		}

		@Override
		public int getColumnCount() {
			return cols.length;
		}

		@Override
		public String getColumnName(int c) {
			return cols[c];
		}

		@Override
		public Object getValueAt(int r, int c) {
			Member m = rows.get(r);
			return switch (c) {
			case 0 -> loadAvatarIcon(m, 32);
			case 1 -> m.getFullName();
			case 2 -> (m.getRelationship() != null ? m.getRelationship().name() : "");
			case 3 -> (m.getDateOfBirth() != null ? m.getDateOfBirth().format(fmt) : "");
			case 4 -> m.getSex();
			case 5 -> m.getPhone();
			case 6 -> m.isPrimary();
			case 7 -> m.isActive();
			default -> "";
			};
		}

		@Override
		public Class<?> getColumnClass(int c) {
			return switch (c) {
			case 0 -> Icon.class;
			case 6, 7 -> Boolean.class;
			default -> String.class;
			};
		}
	}

	private Icon loadAvatarIcon(Member m, int size) {
		// cache
		ImageIcon cached = avatarCache.get(m.getId());
		if (cached != null)
			return cached;

		try {
			if (m.getRelationship() == Relationship.SELF) {
				Principal currentUser = getCurrentUser();
				if (currentUser != null) {
					byte[] bytes = currentUser.getAvatarBytes();
					if (bytes != null && bytes.length > 0) {
						try {
							var bi = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
							if (bi != null) {
								var scaled = scaleToMax(bi, size);
								javax.swing.ImageIcon icon = new javax.swing.ImageIcon(scaled);
								avatarCache.put(m.getId(), icon);
								return icon;
							}
						} catch (Exception ignore) {
						}
					}
				}
			} else {
				var opt = avatarDao.findByMemberId(m.getId());
				if (opt.isPresent()) {
					byte[] bytes = opt.get().getAvatarBytes();
					BufferedImage bi = ImageIO.read(new ByteArrayInputStream(bytes));
					if (bi != null) {
						BufferedImage scaled = scaleToMax(bi, size);
						ImageIcon icon = new ImageIcon(scaled);
						avatarCache.put(m.getId(), icon);
						return icon;
					}
				}
			}
		} catch (Exception ignore) {
		}

		// Fallback: simple empty placeholder (you can draw initials if you want)
		BufferedImage ph = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = ph.createGraphics();
		g.setColor(new Color(0xE0E0E0));
		g.fillOval(0, 0, size, size);
		g.dispose();
		ImageIcon icon = new ImageIcon(ph);
		avatarCache.put(m.getId(), icon);
		return icon;
	}

	public void refreshSelfAvatar() {
		int idx = -1;
		for (int i = 0; i < model.getRowCount(); i++) {
			Member row = model.getAt(i);
			if (row.getRelationship() == Relationship.SELF) {
				avatarCache.remove(row.getId());
				idx = i;
				break;
			}
		}
		if (idx >= 0) {
			model.fireTableCellUpdated(idx, 0);
		}
	}

	private static BufferedImage scaleToMax(BufferedImage src, int max) {
		int w = src.getWidth(), h = src.getHeight();
		double f = 1.0 * max / Math.max(w, h);
		if (f >= 1.0)
			return src; // already small
		int nw = Math.max(1, (int) Math.round(w * f));
		int nh = Math.max(1, (int) Math.round(h * f));
		BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(src, 0, 0, nw, nh, null);
		g.dispose();
		return out;
	}

	private void onMemberSavedOrStatusChanged() {
		SwingUtilities.invokeLater(() -> EventBus.post(AppEvent.MEMBERS_UPDATED, /* optional payload */ null));
	}

	// Helper methods to get current user info from AppState
	private Principal getCurrentUser() {
		return AppState.get().getCurrentUser();
	}

	private String getCurrentUserId() {
		Principal currentUser = getCurrentUser();
		return currentUser != null ? currentUser.getUserId() : null;
	}

}
