package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Date;
import java.util.Objects;

import javax.imageio.ImageIO;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.filechooser.FileNameExtensionFilter;

import com.mediscan.dao.MemberAvatarDAO;
import com.mediscan.model.Member;
import com.mediscan.model.Relationship;

public class AddEditMemberDialog extends JDialog {

	private static final long serialVersionUID = -4094564805971507451L;

	public enum Result {
		CANCEL, SAVED
	}

	private Result result = Result.CANCEL;
	private Member member;

	private final JTextField txtName = new JTextField(22);
	private final JComboBox<Relationship> cbRel = new JComboBox<>();
	private final JComboBox<String> cbSex = new JComboBox<>(new String[] { "M", "F", "X", "Unknown" });
	private final JSpinner spDob = new JSpinner(new SpinnerDateModel());
	private final JTextField txtPhone = new JTextField(16);
	private final JCheckBox chkPrimary = new JCheckBox("Primary");
	private final JCheckBox chkActive = new JCheckBox("Active", true);
	private final JTextArea txtNotes = new JTextArea(3, 22);
	private final boolean selfLocked;

	// Avatar components
	private final JLabel lblAvatarPreview = new JLabel();
	private final JButton btnChooseAvatar = new JButton("Choose Avatar…");
	private final JButton btnRemoveAvatar = new JButton("Remove");
	private byte[] avatarBytes = null;
	private final MemberAvatarDAO avatarDao = new MemberAvatarDAO();

	public AddEditMemberDialog(Window owner, Member existing) {
		super(owner, (existing == null ? "Add Member" : "Edit Member"), ModalityType.APPLICATION_MODAL);
		this.member = (existing != null ? cloneMember(existing) : new Member());
		this.selfLocked = (existing != null && existing.getRelationship() == Relationship.SELF);
		if (existing == null) {
			// ADD mode: exclude SELF
			Relationship[] rels = Arrays.stream(Relationship.values()).filter(r -> r != Relationship.SELF)
					.toArray(Relationship[]::new);
			cbRel.setModel(new DefaultComboBoxModel<>(rels));

			cbRel.setSelectedItem(Relationship.SPOUSE);
		} else {

			cbRel.setModel(new DefaultComboBoxModel<>(Relationship.values()));
		}
		buildUI();
		loadExisting();
		applySelfLockIfNeeded();
		pack();
		setLocationRelativeTo(owner);
		chkPrimary.setEnabled(false);
	}

	private void applySelfLockIfNeeded() {
		if (selfLocked) {
			txtName.setEnabled(false);
			cbRel.setEnabled(false);
			chkPrimary.setEnabled(false);
			chkActive.setEnabled(false);
			txtName.setToolTipText("Name is managed by your user profile.");
			cbRel.setToolTipText("Relationship SELF cannot be changed.");
		}
	}

	public Result getResult() {
		return result;
	}

	public Member getMember() {
		return member;
	}

	private void buildUI() {
		JPanel form = new JPanel(new GridBagLayout());
		GridBagConstraints g = new GridBagConstraints();
		g.insets = new Insets(6, 6, 6, 6);
		g.fill = GridBagConstraints.HORIZONTAL;
		g.gridx = 0;
		g.gridy = 0;

		form.add(new JLabel("Full Name *"), g);
		g.gridx = 1;
		form.add(txtName, g);

		g.gridx = 0;
		g.gridy++;
		form.add(new JLabel("Relationship *"), g);
		g.gridx = 1;
		form.add(cbRel, g);

		g.gridx = 0;
		g.gridy++;
		form.add(new JLabel("Sex"), g);
		g.gridx = 1;
		form.add(cbSex, g);

		g.gridx = 0;
		g.gridy++;
		form.add(new JLabel("Date of Birth"), g);
		g.gridx = 1;
		spDob.setEditor(new JSpinner.DateEditor(spDob, "yyyy-MM-dd"));
		form.add(spDob, g);

		g.gridx = 0;
		g.gridy++;
		form.add(new JLabel("Phone"), g);
		g.gridx = 1;
		form.add(txtPhone, g);

		g.gridx = 0;
		g.gridy++;
		form.add(new JLabel("Notes"), g);
		g.gridx = 1;
		JScrollPane sp = new JScrollPane(txtNotes);
		form.add(sp, g);

		// Avatar section
		g.gridx = 0;
		g.gridy++;
		form.add(new JLabel("Avatar:"), g);
		g.gridx = 1;
		JPanel avatarPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		lblAvatarPreview.setPreferredSize(new java.awt.Dimension(64, 64));
		lblAvatarPreview.setBorder(javax.swing.BorderFactory.createEtchedBorder());
		avatarPanel.add(lblAvatarPreview);
		avatarPanel.add(btnChooseAvatar);
		avatarPanel.add(btnRemoveAvatar);
		form.add(avatarPanel, g);

		// Set up avatar button handlers
		btnChooseAvatar.addActionListener(e -> chooseAvatar());
		btnRemoveAvatar.addActionListener(e -> removeAvatar());

		g.gridx = 1;
		g.gridy++;
		JPanel flags = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		flags.add(chkPrimary);
		flags.add(chkActive);
		form.add(flags, g);

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		JButton btnCancel = new JButton("Cancel");
		JButton btnSave = new JButton("Save");
		buttons.add(btnCancel);
		buttons.add(btnSave);

		btnCancel.addActionListener(_ -> {
			result = Result.CANCEL;
			dispose();
		});
		btnSave.addActionListener(_ -> onSave());

		getContentPane().setLayout(new BorderLayout(8, 8));
		getContentPane().add(form, BorderLayout.CENTER);
		getContentPane().add(buttons, BorderLayout.SOUTH);
	}

	private void loadExisting() {
		if (member.getId() != null)
			setTitle("Edit Member");
		txtName.setText(nullToEmpty(member.getFullName()));
		cbRel.setSelectedItem(member.getRelationship() != null ? member.getRelationship() : Relationship.OTHER);
		cbSex.setSelectedItem(member.getSex() != null ? member.getSex() : "Unknown");
		if (member.getDateOfBirth() != null) {
			Date d = Date.from(member.getDateOfBirth().atStartOfDay(ZoneId.systemDefault()).toInstant());
			spDob.setValue(d);
		} else {
			spDob.setValue(new Date()); // default to today; user can change
		}
		txtPhone.setText(nullToEmpty(member.getPhone()));
		txtNotes.setText(nullToEmpty(member.getNotes()));
		chkPrimary.setSelected(member.isPrimary());
		chkActive.setSelected(member.isActive());

		// Load existing avatar if editing
		if (member.getId() != null) {
			try {
				var opt = avatarDao.findByMemberId(member.getId());
				if (opt.isPresent()) {
					byte[] bytes = opt.get().getAvatarBytes();
					if (bytes != null && bytes.length > 0) {
						BufferedImage img = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
						if (img != null) {
							Image scaled = img.getScaledInstance(64, 64, Image.SCALE_SMOOTH);
							lblAvatarPreview.setIcon(new ImageIcon(scaled));
							avatarBytes = bytes; // Keep existing avatar
						}
					}
				}
			} catch (Exception e) {
				// Ignore - no avatar or error loading
			}
		}

		if (lblAvatarPreview.getIcon() == null) {
			// Show placeholder
			lblAvatarPreview.setText("No Avatar");
		}
	}

	private void chooseAvatar() {
		JFileChooser fc = new JFileChooser();
		fc.setFileFilter(new FileNameExtensionFilter("Images (PNG, JPG)", "png", "jpg", "jpeg"));
		if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			try {
				BufferedImage img = ImageIO.read(fc.getSelectedFile());
				if (img != null) {
					// Scale to max 256x256
					int maxSize = 256;
					int w = img.getWidth();
					int h = img.getHeight();
					if (w > maxSize || h > maxSize) {
						double scale = Math.min((double) maxSize / w, (double) maxSize / h);
						w = (int) (w * scale);
						h = (int) (h * scale);
						Image scaledImg = img.getScaledInstance(w, h, Image.SCALE_SMOOTH);
						img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
						img.getGraphics().drawImage(scaledImg, 0, 0, null);
					}

					// Update preview
					Image previewImg = img.getScaledInstance(64, 64, Image.SCALE_SMOOTH);
					lblAvatarPreview.setIcon(new ImageIcon(previewImg));
					lblAvatarPreview.setText("");

					// Convert to bytes (PNG format)
					ByteArrayOutputStream bos = new ByteArrayOutputStream();
					ImageIO.write(img, "png", bos);
					avatarBytes = bos.toByteArray();
				}
			} catch (Exception ex) {
				JOptionPane.showMessageDialog(this, "Failed to load image: " + ex.getMessage(), "Error",
						JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	private void removeAvatar() {
		avatarBytes = null;
		lblAvatarPreview.setIcon(null);
		lblAvatarPreview.setText("No Avatar");
	}

	private void onSave() {
		// Minimal validation
		String name = txtName.getText().trim();
		if (name.isEmpty()) {
			JOptionPane.showMessageDialog(this, "Full Name is required.");
			return;
		}
		Relationship rel = (Relationship) Objects.requireNonNull(cbRel.getSelectedItem(), "Relationship required");

		member.setFullName(name);
		member.setRelationship(rel);
		member.setSex((String) cbSex.getSelectedItem());

		// DOB: allow empty; only set if user actually changed from default and wants it
		Date raw = (Date) spDob.getValue();
		LocalDate picked = raw.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
		// If you want to allow "no DOB", uncomment below to clear if today's date
		// equals default and text not touched:
		// member.setDateOfBirth(null);
		member.setDateOfBirth(picked);

		member.setPhone(txtPhone.getText().trim());
		member.setNotes(txtNotes.getText().trim());
		member.setPrimary(chkPrimary.isSelected());
		member.setActive(chkActive.isSelected());

		// Save avatar if changed (will be handled after member is saved)
		result = Result.SAVED;
		dispose();
	}

	public byte[] getAvatarBytes() {
		return avatarBytes;
	}

	private static String nullToEmpty(String s) {
		return s == null ? "" : s;
	}

	private static Member cloneMember(Member src) {
		Member m = new Member();
		m.setId(src.getId());
		m.setFullName(src.getFullName());
		m.setRelationship(src.getRelationship());
		m.setDateOfBirth(src.getDateOfBirth());
		m.setSex(src.getSex());
		m.setPhone(src.getPhone());
		m.setNotes(src.getNotes());
		m.setPrimary(src.isPrimary());
		m.setActive(src.isActive());
		return m;
	}
}
