package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.ComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerDateModel;
import javax.swing.event.ListSelectionEvent;

import com.mediscan.dao.HealthIssueDAO;
import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.db.DBConnection;
import com.mediscan.model.HealthIssue;
import com.mediscan.model.Medication;
import com.mediscan.util.DrugSafetyUtil;
import com.mediscan.util.DrugSafetyUtil.DrugWarning;

public class AddEditMedicationDialog extends JDialog {
	private static final String[] FORM_OPTIONS = { "Tablet", "Capsule", "Syrup", "Suspension", "Injection", "Drops",
			"Inhaler", "Ointment", "Cream", "Gel", "Patch", "Spray", "Suppository", "Other" };
	private static final String[] ROUTE_OPTIONS = { "Oral", "Sublingual", "Buccal", "Topical", "Transdermal",
			"Inhalation", "Ophthalmic", "Otic", "Nasal", "Rectal", "Vaginal", "IV", "IM", "SC", "ID", "Other" };

	public enum Result {
		CANCEL, SAVED
	}

	private Result result = Result.CANCEL;
	private Medication med; // existing or new (id may be null)
	private final long memberId; // target member id

	// ---- Fields ----
	private final JTextField txtName = new JTextField(22);
	private final JTextField txtStrength = new JTextField(12);
	private final JComboBox<String> cbForm = new JComboBox<>(FORM_OPTIONS);
	private final JComboBox<String> cbRoute = new JComboBox<>(ROUTE_OPTIONS);
	private final JTextField txtDose = new JTextField(16);
	private final JTextArea txtInstr = new JTextArea(3, 22);
	private final JCheckBox chkPrn = new JCheckBox("As needed (PRN)");
	private final JTextField txtPrice = new JTextField(12);
	private final JLabel lblWarnings = new JLabel();
	private final JPanel warningsPanel = new JPanel(new BorderLayout());

	private final JSpinner spStart = new JSpinner(new SpinnerDateModel());
	private final JSpinner spEnd = new JSpinner(new SpinnerDateModel());

	// Health Issue link
	private final JComboBox<HealthIssue> cbIssue = new JComboBox<>();
	private final HealthIssueDAO healthIssueDAO = new HealthIssueDAO();

	// ---- Schedule (times per day) ----
	private final DefaultListModel<LocalTime> timesModel = new DefaultListModel<>();
	private final JList<LocalTime> listTimes = new JList<>(timesModel);
	private final JSpinner spTime = new JSpinner(new SpinnerDateModel());
	private final JButton btnAddTime = new JButton("Add time");
	private final JButton btnRemoveTime = new JButton("Remove");
	private final JPanel schedulePanel = new JPanel(new GridBagLayout());
	private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();

	// DAO
	private final MedicationDAO medDao = new MedicationDAO();

	public AddEditMedicationDialog(Window owner, Medication existing, long memberId) {
		super(owner, existing == null ? "Add Medication" : "Edit Medication", ModalityType.APPLICATION_MODAL);
		this.med = existing != null ? existing : new Medication();
		this.memberId = memberId;
		getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_BACKGROUND, AppTheme.getPanelBackground());
		getContentPane().setBackground(AppTheme.getPanelBackground());
		buildUI();
		loadHealthIssues(memberId);
		load(); // populate if editing
		pack();
		setLocationRelativeTo(owner);
	}

	public Result getResult() {
		return result;
	}

	/* ============================ UI ============================ */

	private void buildUI() {
		// editors
		spStart.setEditor(new JSpinner.DateEditor(spStart, "yyyy-MM-dd"));
		spEnd.setEditor(new JSpinner.DateEditor(spEnd, "yyyy-MM-dd"));
		spTime.setEditor(new JSpinner.DateEditor(spTime, "HH:mm"));

		txtInstr.setLineWrap(true);
		txtInstr.setWrapStyleWord(true);

		JPanel form = new JPanel(new GridBagLayout());
		GridBagConstraints g = new GridBagConstraints();
		g.insets = new Insets(6, 6, 6, 6);
		g.anchor = GridBagConstraints.WEST;
		g.fill = GridBagConstraints.HORIZONTAL;
		g.weightx = 1.0;

		int y = 0;
		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Drug *"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(txtName, g);
		y++;

		// Listen to name changes for safety checks
		txtName.addCaretListener(new javax.swing.event.CaretListener() {
			@Override
			public void caretUpdate(javax.swing.event.CaretEvent e) {
				checkDrugSafety();
			}
		});

		// Warnings panel
		warningsPanel.setBorder(BorderFactory.createTitledBorder("Safety Warnings"));
		warningsPanel.add(lblWarnings, BorderLayout.CENTER);
		warningsPanel.setVisible(false);
		g.gridx = 0;
		g.gridy = y;
		g.gridwidth = 2;
		g.weightx = 1;
		form.add(warningsPanel, g);
		y++;
		g.gridwidth = 1;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Strength"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(txtStrength, g);
		y++;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Form"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(cbForm, g);
		y++;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Route"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(cbRoute, g);
		y++;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Dose"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(txtDose, g);
		y++;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Health Issue"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(cbIssue, g);
		y++;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Price per unit (₹)"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(txtPrice, g);
		y++;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("PRN"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(chkPrn, g);
		y++;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Start *"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(spStart, g);
		y++;

		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("End"), g);
		g.gridx = 1;
		g.weightx = 1;
		form.add(spEnd, g);
		y++;

		// ---- Schedule subpanel ----
		buildSchedulePanel();
		g.gridx = 0;
		g.gridy = y;
		g.gridwidth = 2;
		form.add(schedulePanel, g);
		y++;
		g.gridwidth = 1;

		// Instructions
		g.gridx = 0;
		g.gridy = y;
		g.weightx = 0;
		form.add(new JLabel("Instructions"), g);
		g.gridx = 1;
		g.weightx = 1;
		JScrollPane instrScroll = new JScrollPane(txtInstr);
		instrScroll.putClientProperty(FlatClientProperties.STYLE, "arc: 8;");
		form.add(instrScroll, g);
		y++;

		// Apply FlatLaf modern input styles
		styleInput(txtName);
		styleInput(txtStrength);
		styleInput(txtDose);
		styleInput(txtPrice);
		styleCombo(cbForm);
		styleCombo(cbRoute);
		styleCombo(cbIssue);
		txtInstr.putClientProperty(FlatClientProperties.STYLE, "arc: 8; margin: 4,4,4,4;");

		// Buttons
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
		buttons.setOpaque(false);
		buttons.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, AppTheme.getBorderColor()));

		JButton btnCancel = new JButton("Cancel");
		JButton btnSave = new JButton("Save");
		btnCancel.putClientProperty("JButton.buttonType", "roundRect");
		btnSave.putClientProperty("JButton.buttonType", "roundRect");
		btnSave.setBackground(AppTheme.PRIMARY);
		btnSave.setForeground(java.awt.Color.WHITE);
		buttons.add(btnCancel);
		buttons.add(btnSave);

		btnCancel.addActionListener(e -> {
			result = Result.CANCEL;
			dispose();
		});
		btnSave.addActionListener(e -> onSave());

		// Disable schedule when PRN
		chkPrn.addActionListener(e -> {
			boolean enable = !chkPrn.isSelected();
			setPanelEnabled(schedulePanel, enable);
			if (!enable)
				timesModel.clear();
		});

		cbForm.addActionListener(new java.awt.event.ActionListener() {
			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				String f = getComboText(cbForm);
				if (getComboText(cbRoute) != null)
					return;
				if (f == null)
					return;
				if ("Tablet".equals(f) || "Capsule".equals(f) || "Syrup".equals(f) || "Suspension".equals(f)) {
					cbRoute.setSelectedItem("Oral");
				} else if ("Inhaler".equals(f)) {
					cbRoute.setSelectedItem("Inhalation");
				} else if ("Ointment".equals(f) || "Cream".equals(f) || "Gel".equals(f) || "Patch".equals(f)
						|| "Spray".equals(f)) {
					cbRoute.setSelectedItem("Topical");
				} else if ("Drops".equals(f)) {
					cbRoute.setSelectedItem("Ophthalmic");
				}
			}
		});

		getContentPane().setLayout(new BorderLayout(8, 8));
		JPanel wrapper = new JPanel(new BorderLayout());
		wrapper.setOpaque(false);
		wrapper.setBorder(BorderFactory.createEmptyBorder(15, 20, 10, 20));
		wrapper.add(form, BorderLayout.CENTER);

		getContentPane().add(wrapper, BorderLayout.CENTER);
		getContentPane().add(buttons, BorderLayout.SOUTH);
	}

	private void styleInput(JComponent c) {
		c.putClientProperty(FlatClientProperties.STYLE, "arc: 8; margin: 4,8,4,8;");
	}

	private void styleCombo(JComboBox<?> cb) {
		cb.putClientProperty(FlatClientProperties.STYLE, "arc: 8; padding: 4,8,4,8;");
	}

	private static void selectOrAdd(JComboBox<String> cb, String value) {
		if (value == null || value.isBlank()) {
			cb.setSelectedIndex(-1);
			return;
		}
		ComboBoxModel<String> m = cb.getModel();
		for (int i = 0; i < m.getSize(); i++) {
			if (value.equalsIgnoreCase(m.getElementAt(i))) {
				cb.setSelectedIndex(i);
				return;
			}
		}
		cb.addItem(value); // keep user’s previous custom value
		cb.setSelectedItem(value);
	}

	private static String getComboText(JComboBox<String> cb) {
		Object v = cb.isEditable() ? cb.getEditor().getItem() : cb.getSelectedItem();
		if (v == null)
			return null;
		String s = v.toString().trim();
		return s.isEmpty() ? null : s;
	}

	private void buildSchedulePanel() {
		listTimes.setVisibleRowCount(5);
		listTimes.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		listTimes.setCellRenderer((list, value, index, isSelected, cellHasFocus) -> {
			JLabel lbl = new JLabel(value != null ? value.toString() : "");
			if (isSelected) {
				lbl.setOpaque(true);
				lbl.setBackground(list.getSelectionBackground());
				lbl.setForeground(list.getSelectionForeground());
			}
			lbl.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
			return lbl;
		});
		btnRemoveTime.setEnabled(false);

		listTimes.addListSelectionListener((ListSelectionEvent e) -> {
			btnRemoveTime.setEnabled(!listTimes.isSelectionEmpty());
		});

		btnAddTime.addActionListener(e -> {
			LocalTime t = dateToLocalTime((java.util.Date) spTime.getValue());
			if (t == null)
				return;
			t = t.withSecond(0).withNano(0);
			for (int i = 0; i < timesModel.getSize(); i++) {
				if (timesModel.get(i).equals(t)) {
					listTimes.setSelectedIndex(i);
					return;
				}
			}
			timesModel.addElement(t);
			sortTimesModel();
			for (int i = 0; i < timesModel.getSize(); i++) {
				if (timesModel.get(i).equals(t)) {
					listTimes.setSelectedIndex(i);
					break;
				}
			}
		});

		btnRemoveTime.addActionListener(e -> {
			int idx = listTimes.getSelectedIndex();
			if (idx >= 0)
				timesModel.remove(idx);
		});

		GridBagConstraints sg = new GridBagConstraints();
		sg.insets = new Insets(4, 4, 4, 4);
		sg.anchor = GridBagConstraints.WEST;
		sg.fill = GridBagConstraints.HORIZONTAL;
		int sy = 0;

		schedulePanel.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createTitledBorder(BorderFactory.createLineBorder(AppTheme.getBorderColor()),
						"Intake times (per day)"),
				BorderFactory.createEmptyBorder(5, 5, 5, 5)));
		schedulePanel.setOpaque(false);

		sg.gridx = 0;
		sg.gridy = sy;
		schedulePanel.add(new JLabel("Time"), sg);
		sg.gridx = 1;
		schedulePanel.add(spTime, sg);
		sg.gridx = 2;
		schedulePanel.add(btnAddTime, sg);
		sy++;

		sg.gridx = 0;
		sg.gridy = sy;
		sg.gridwidth = 2;
		JScrollPane spList = new JScrollPane(listTimes);
		spList.setPreferredSize(new Dimension(160, 100));
		schedulePanel.add(spList, sg);

		sg.gridx = 2;
		sg.gridy = sy;
		sg.gridwidth = 1;
		sg.anchor = GridBagConstraints.NORTHWEST;
		schedulePanel.add(btnRemoveTime, sg);
	}

	/* ============================ LOAD ============================ */

	private void loadHealthIssues(long memberId) {
		cbIssue.removeAllItems();
		cbIssue.addItem(null); // no association
		for (HealthIssue hi : healthIssueDAO.listByMember(memberId)) {
			cbIssue.addItem(hi);
		}
		cbIssue.setSelectedIndex(0);
	}

	private void load() {
		if (med.getId() != null) {
			txtName.setText(nz(med.getName()));
			txtStrength.setText(nz(med.getStrength()));
			selectOrAdd(cbForm, med.getForm());
			selectOrAdd(cbRoute, med.getRoute());
			txtDose.setText(nz(med.getDose()));
			txtInstr.setText(nz(med.getInstructions()));
			chkPrn.setSelected(med.isPrn());

			// Load price
			if (med.getPricePerUnit() != null) {
				txtPrice.setText(String.valueOf(med.getPricePerUnit()));
			}

			if (med.getStartDate() != null)
				spStart.setValue(toDate(med.getStartDate()));
			else
				spStart.setValue(new java.util.Date());
			if (med.getEndDate() != null)
				spEnd.setValue(toDate(med.getEndDate()));
			else
				spEnd.setValue(new java.util.Date());

			// Preselect issue
			if (med.getHealthIssueId() != null) {
				for (int i = 0; i < cbIssue.getItemCount(); i++) {
					HealthIssue hi = cbIssue.getItemAt(i);
					if (hi != null && med.getHealthIssueId().equals(hi.getId())) {
						cbIssue.setSelectedIndex(i);
						break;
					}
				}
			}

			// Load existing times
			timesModel.clear();
			try {
				for (LocalTime t : doseDao.listTimes(med.getId()))
					timesModel.addElement(t);
				sortTimesModel();
			} catch (Exception ignore) {
			}
		} else {
			// new medication defaults
			spStart.setValue(new java.util.Date());
			spEnd.setValue(new java.util.Date());
			chkPrn.setSelected(false);
			timesModel.clear();
			txtPrice.setText("");
		}

		// Enable/disable schedule by PRN
		setPanelEnabled(schedulePanel, !chkPrn.isSelected());

		// Check safety on load
		checkDrugSafety();
	}

	/**
	 * Checks for drug interactions and duplicates when medication name is entered.
	 */
	private void checkDrugSafety() {
		String currentName = txtName.getText().trim();
		if (currentName.isEmpty()) {
			warningsPanel.setVisible(false);
			return;
		}

		// Get all medications for this member
		List<Medication> existingMeds = medDao.listByMember(memberId);
		List<String> allNames = new ArrayList<>();
		allNames.add(currentName);

		// Add existing medication names
		for (Medication m : existingMeds) {
			if (m.getId() == null || !m.getId().equals(med.getId())) {
				allNames.add(m.getName());
			}
		}

		// Check for warnings
		List<DrugWarning> warnings = DrugSafetyUtil.checkMedications(allNames);

		if (warnings.isEmpty()) {
			warningsPanel.setVisible(false);
		} else {
			lblWarnings.setText(DrugSafetyUtil.formatWarningsAsHTML(warnings));
			warningsPanel.setVisible(true);
		}
	}

	/* ============================ SAVE ============================ */

	private void onSave() {
		String name = txtName.getText().trim();
		if (name.isEmpty()) {
			JOptionPane.showMessageDialog(this, "Drug name is required.", "Validation", JOptionPane.WARNING_MESSAGE);
			txtName.requestFocusInWindow();
			return;
		}

		LocalDate start = toLocalDate((java.util.Date) spStart.getValue());
		LocalDate end = toLocalDate((java.util.Date) spEnd.getValue());
		if (start == null) {
			JOptionPane.showMessageDialog(this, "Start date is required.", "Validation", JOptionPane.WARNING_MESSAGE);
			return;
		}
		if (end != null && end.isBefore(start)) {
			JOptionPane.showMessageDialog(this, "End date cannot be before Start date.", "Validation",
					JOptionPane.WARNING_MESSAGE);
			return;
		}

		// UI -> model (except id)
		med.setMemberId(memberId);
		med.setName(name);
		med.setStrength(emptyToNull(txtStrength.getText()));
		med.setForm(getComboText(cbForm));
		med.setRoute(getComboText(cbRoute));
		med.setDose(emptyToNull(txtDose.getText()));
		med.setInstructions(emptyToNull(txtInstr.getText()));
		med.setPrn(chkPrn.isSelected());
		med.setStartDate(start);
		med.setEndDate(end);

		HealthIssue sel = (HealthIssue) cbIssue.getSelectedItem();
		med.setHealthIssueId(sel != null ? sel.getId() : null);

		// Parse price
		String priceText = txtPrice.getText().trim();
		if (priceText.isEmpty()) {
			med.setPricePerUnit(null);
		} else {
			try {
				med.setPricePerUnit(Double.parseDouble(priceText));
			} catch (NumberFormatException ex) {
				JOptionPane.showMessageDialog(this, "Invalid price. Please enter a valid number.", "Validation",
						JOptionPane.WARNING_MESSAGE);
				return;
			}
		}

		// Collect times (empty list if PRN)
		List<LocalTime> times = new ArrayList<>();
		if (!chkPrn.isSelected()) {
			for (int i = 0; i < timesModel.size(); i++)
				times.add(timesModel.get(i));
		}

		// Transaction: save medication then replace times
		try (Connection c = DBConnection.getInstance().getConnection()) {
			c.setAutoCommit(false);
			try {
				if (med.getId() == null) {
					long id = medDao.insert(c, med);
					med.setId(id);
				} else {
					medDao.update(c, med);
				}

				// Replace schedule
				doseDao.replaceAll(c, med.getId(), times);

				c.commit();
				result = Result.SAVED;
				dispose();
			} catch (Exception ex) {
				c.rollback();
				JOptionPane.showMessageDialog(this, "Save failed: " + ex.getMessage(), "Error",
						JOptionPane.ERROR_MESSAGE);
			} finally {
				c.setAutoCommit(true);
			}
		} catch (Exception ex) {
			JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
		}
	}

	/* ============================ Helpers ============================ */

	private static String nz(String s) {
		return s == null ? "" : s;
	}

	private static String emptyToNull(String s) {
		if (s == null)
			return null;
		s = s.trim();
		return s.isEmpty() ? null : s;
	}

	private static java.util.Date toDate(LocalDate ld) {
		return java.util.Date.from(ld.atStartOfDay(ZoneId.systemDefault()).toInstant());
	}

	private static LocalDate toLocalDate(java.util.Date d) {
		return d == null ? null : d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
	}

	private static LocalTime dateToLocalTime(java.util.Date d) {
		if (d == null)
			return null;
		return d.toInstant().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0);
	}

	private void sortTimesModel() {
		List<LocalTime> tmp = new ArrayList<>();
		for (int i = 0; i < timesModel.size(); i++)
			tmp.add(timesModel.get(i));
		Collections.sort(tmp);
		timesModel.clear();
		for (LocalTime t : tmp)
			timesModel.addElement(t);
	}

	private static void setPanelEnabled(JComponent c, boolean enabled) {
		c.setEnabled(enabled);
		for (Component child : c.getComponents()) {
			child.setEnabled(enabled);
			if (child instanceof JComponent) {
				setPanelEnabled((JComponent) child, enabled);
			}
		}
	}
}