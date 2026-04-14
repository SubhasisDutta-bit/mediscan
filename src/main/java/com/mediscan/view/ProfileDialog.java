
package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.io.File;
import java.nio.file.Files;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextField;

import com.mediscan.dao.AddressDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.dao.UserProfileDAO;
import com.mediscan.model.Address;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;
import com.mediscan.model.UserProfile;
import com.mediscan.util.ImageUtil;

public class ProfileDialog extends JDialog {

	private static final long serialVersionUID = 1L;
	private final String userId;
	private final java.util.function.Consumer<String> onSavedName;

	private final JTextField txtFirst = new JTextField(20);
	private final JTextField txtLast = new JTextField(20);
	private final JTextField txtPreferred = new JTextField(20);

	private final JTextField txtStreet1 = new JTextField(22);
	private final JTextField txtStreet2 = new JTextField(22);
	private final JTextField txtCity = new JTextField(16);
	private final JTextField txtState = new JTextField(16);
	private final JTextField txtCountry = new JTextField(16);
	private final JTextField txtPincode = new JTextField(10);

	private final JLabel preview = new JLabel();
	private byte[] avatarBytes = null;
	private final Principal principal;

	private Long currentAddressId = null;

	public ProfileDialog(Frame owner, String userId, java.util.function.Consumer<String> onSavedName,
			Principal principal) {
		super(owner, "Edit Profile", true);
		this.userId = userId;
		this.onSavedName = onSavedName;
		this.principal=principal;

		setSize(560, 620);
		setLocationRelativeTo(owner);
		setLayout(new BorderLayout(8, 8));

		JPanel form = new JPanel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(6, 6, 6, 6);
		c.anchor = GridBagConstraints.WEST;
		int r = 0;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("First Name:"), c);
		c.gridx = 1;
		form.add(txtFirst, c);
		r++;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("Last Name:"), c);
		c.gridx = 1;
		form.add(txtLast, c);
		r++;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("Preferred Name:"), c);
		c.gridx = 1;
		form.add(txtPreferred, c);
		r++;

		JButton btnChooseAvatar = new JButton("Choose Avatar…");
		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("Avatar:"), c);
		c.gridx = 1;
		form.add(btnChooseAvatar, c);
		r++;

		preview.setPreferredSize(new Dimension(96, 96));
		c.gridx = 1;
		c.gridy = r;
		form.add(preview, c);
		r++;

		c.gridx = 0;
		c.gridy = r;
		c.gridwidth = 2;
		form.add(new JSeparator(), c);
		r++;
		c.gridwidth = 1;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("Street 1:"), c);
		c.gridx = 1;
		form.add(txtStreet1, c);
		r++;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("Street 2:"), c);
		c.gridx = 1;
		form.add(txtStreet2, c);
		r++;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("City:"), c);
		c.gridx = 1;
		form.add(txtCity, c);
		r++;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("State:"), c);
		c.gridx = 1;
		form.add(txtState, c);
		r++;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("Country:"), c);
		c.gridx = 1;
		form.add(txtCountry, c);
		r++;

		c.gridx = 0;
		c.gridy = r;
		form.add(new JLabel("Pincode:"), c);
		c.gridx = 1;
		form.add(txtPincode, c);
		r++;

		add(form, BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		JButton btnSave = new JButton("Save");
		JButton btnCancel = new JButton("Cancel");
		actions.add(btnSave);
		actions.add(btnCancel);
		add(actions, BorderLayout.SOUTH);

		btnCancel.addActionListener(_ -> dispose());
		btnChooseAvatar.addActionListener(_ -> chooseAvatar());
		btnSave.addActionListener(e -> {
			if (!validateRequiredFields())
				return;
			saveAll();

		});

		loadFromDb();
	}

	private void chooseAvatar() {
		JFileChooser fc = new JFileChooser();
		if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			File f = fc.getSelectedFile();
			try {
				byte[] raw = Files.readAllBytes(f.toPath());
				avatarBytes = ImageUtil.resizeToPng(raw, 160);
				Image scaled = new ImageIcon(avatarBytes).getImage().getScaledInstance(96, 96, Image.SCALE_SMOOTH);
				preview.setIcon(new ImageIcon(scaled));
			} catch (Exception ex) {
				JOptionPane.showMessageDialog(this, "Invalid image: " + ex.getMessage(), "Error",
						JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	private void loadFromDb() {
		try {
			UserProfileDAO upDao = new UserProfileDAO();
			AddressDAO aDao = new AddressDAO();

			UserProfile p = upDao.getProfile(userId);
			if (p != null) {
				txtFirst.setText(p.getFirstName() != null ? p.getFirstName() : "");
				txtLast.setText(p.getLastName() != null ? p.getLastName() : "");
				txtPreferred.setText(p.getPreferredName() != null ? p.getPreferredName() : "");
				currentAddressId = p.getCurrentAddressId();

				byte[] bytes = p.getAvatarImage();
				if (bytes != null && bytes.length > 0) {
					Image scaled = new ImageIcon(bytes).getImage().getScaledInstance(96, 96, Image.SCALE_SMOOTH);
					preview.setIcon(new ImageIcon(scaled));
				}
			}
			if (currentAddressId != null) {
				Address a = aDao.getById(currentAddressId);
				if (a != null) {
					txtStreet1.setText(a.getStreet1());
					txtStreet2.setText(a.getStreet2());
					txtCity.setText(a.getCity());
					txtState.setText(a.getState());
					txtCountry.setText(a.getCountry());
					txtPincode.setText(a.getPincode());
				}
			}
		} catch (Exception ex) {
			ex.printStackTrace();
			JOptionPane.showMessageDialog(this, "Load failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
		}
	}

	private void saveAll() {
		String first = txtFirst.getText().trim();
		String last = txtLast.getText().trim();
		String pref = txtPreferred.getText().trim();

		Address a = new Address();
		a.setStreet1(txtStreet1.getText().trim());
		a.setStreet2(txtStreet2.getText().trim());
		a.setCity(txtCity.getText().trim());
		a.setState(txtState.getText().trim());
		a.setCountry(txtCountry.getText().trim().isEmpty() ? "India" : txtCountry.getText().trim());
		a.setPincode(txtPincode.getText().trim());

		try {
			UserProfileDAO upDao = new UserProfileDAO();
			AddressDAO aDao = new AddressDAO();

			upDao.updateNames(userId, first, last, pref);

			MemberDAO memberDAO = new MemberDAO();
			Member selfMember = memberDAO.getSelfMember(userId);
			if (selfMember != null) {
				String fullName = first + " " + last;
				if (!fullName.equals(selfMember.getFullName())) {
					selfMember.setFullName(fullName);
					memberDAO.update(selfMember);
					principal.setFullName(fullName);
				}
			}

			if (avatarBytes != null) {
				upDao.updateAvatar(userId, avatarBytes, "image/png");
				principal.setAvatarBytes(avatarBytes);
			}

			boolean hasAddress = !(a.getStreet1().isEmpty() && a.getCity().isEmpty() && a.getState().isEmpty()
					&& a.getPincode().isEmpty() && a.getStreet2().isEmpty() && a.getCountry().isEmpty());

			if (hasAddress) {
				if (currentAddressId == null) {
					long newId = aDao.insert(a);
					upDao.setCurrentAddress(userId, newId);
					currentAddressId = newId;
				} else {
					a.setAddressId(currentAddressId);
					aDao.update(a);
				}
			}

			if (onSavedName != null) {
				String disp = pref.isEmpty() ? (first + " " + last).trim() : pref;
				onSavedName.accept(disp);
			}
			dispose();
		} catch (Exception ex) {
			ex.printStackTrace();
			JOptionPane.showMessageDialog(this, "Save failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
		}
	}

	private boolean validateRequiredFields() {
		String fn = txtFirst.getText() == null ? "" : txtFirst.getText().trim();
		String ln = txtLast.getText() == null ? "" : txtLast.getText().trim();

		if (fn.isEmpty()) {
			JOptionPane.showMessageDialog(this, "First name is required.", "Missing Field",
					JOptionPane.WARNING_MESSAGE);
			txtFirst.requestFocusInWindow();
			return false;
		}
		if (ln.isEmpty()) {
			JOptionPane.showMessageDialog(this, "Last name is required.", "Missing Field", JOptionPane.WARNING_MESSAGE);
			txtLast.requestFocusInWindow();
			return false;
		}
		return true;
	}
}
