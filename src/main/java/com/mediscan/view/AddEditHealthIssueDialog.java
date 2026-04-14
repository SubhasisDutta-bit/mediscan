package com.mediscan.view;

import java.awt.*;
import java.sql.Connection;
import java.time.Instant;
import java.util.Date;

import javax.swing.*;

import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.dao.HealthIssueDAO;
import com.mediscan.db.DBConnection;
import com.mediscan.model.HealthIssue;

public class AddEditHealthIssueDialog extends JDialog {

    public enum Result {
        CANCEL, SAVED
    }

    private Result result = Result.CANCEL;
    private HealthIssue hi;
    private final long memberId;

    // UI
    private final JTextField txtName = new JTextField(22);
    private final JComboBox<String> cbSeverity = new JComboBox<>(
            new String[] { "MILD", "MODERATE", "SEVERE", "CRITICAL" });
    private final JTextField txtDuration = new JTextField(8);
    private final JTextArea txtDesc = new JTextArea(4, 22);
    private final JSpinner spOccurred = new JSpinner(new SpinnerDateModel());
    private final JCheckBox chkResolved = new JCheckBox("Resolved");
    private final JSpinner spResolved = new JSpinner(new SpinnerDateModel());
    private final JButton btnCancel = new JButton("Cancel");
    private final JButton btnSave = new JButton("Save");

    private final HealthIssueDAO dao = new HealthIssueDAO();

    public AddEditHealthIssueDialog(Window owner, HealthIssue existing, long memberId) {
        super(owner, (existing == null ? "Add Health Issue" : "Edit Health Issue"), ModalityType.APPLICATION_MODAL);
        this.hi = (existing != null ? existing : new HealthIssue());
        this.memberId = memberId;

        getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_BACKGROUND, AppTheme.getPanelBackground());
        getContentPane().setBackground(AppTheme.getPanelBackground());

        buildUI();
        load();
        pack();
        setLocationRelativeTo(owner);
    }

    public Result getResult() {
        return result;
    }

    private void buildUI() {
        spOccurred.setEditor(new JSpinner.DateEditor(spOccurred, "yyyy-MM-dd HH:mm"));
        spResolved.setEditor(new JSpinner.DateEditor(spResolved, "yyyy-MM-dd HH:mm"));

        txtDesc.setLineWrap(true);
        txtDesc.setWrapStyleWord(true);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 6, 6, 6);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1.0;

        int y = 0;

        g.gridx = 0;
        g.gridy = y;
        g.weightx = 0;
        form.add(new JLabel("Name *"), g);
        g.gridx = 1;
        g.weightx = 1;
        form.add(txtName, g);
        y++;

        g.gridx = 0;
        g.gridy = y;
        g.weightx = 0;
        form.add(new JLabel("Severity"), g);
        g.gridx = 1;
        g.weightx = 1;
        form.add(cbSeverity, g);
        y++;

        g.gridx = 0;
        g.gridy = y;
        g.weightx = 0;
        form.add(new JLabel("Occurred *"), g);
        g.gridx = 1;
        g.weightx = 1;
        form.add(spOccurred, g);
        y++;

        g.gridx = 0;
        g.gridy = y;
        g.weightx = 0;
        form.add(new JLabel("Duration (Days)"), g);
        g.gridx = 1;
        g.weightx = 1;
        form.add(txtDuration, g);
        y++;

        JPanel resolvedRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        resolvedRow.setOpaque(false);
        resolvedRow.add(chkResolved);
        resolvedRow.add(spResolved);

        g.gridx = 0;
        g.gridy = y;
        g.weightx = 0;
        form.add(new JLabel("Status"), g);
        g.gridx = 1;
        g.weightx = 1;
        form.add(resolvedRow, g);
        y++;

        g.gridx = 0;
        g.gridy = y;
        g.weightx = 0;
        form.add(new JLabel("Description"), g);
        g.gridx = 1;
        g.weightx = 1;
        JScrollPane sp = new JScrollPane(txtDesc);
        sp.setPreferredSize(new Dimension(260, 80));
        sp.putClientProperty(FlatClientProperties.STYLE, "arc: 8;");
        form.add(sp, g);
        y++;

        // Style inputs
        styleInput(txtName);
        styleInput(txtDuration);
        cbSeverity.putClientProperty(FlatClientProperties.STYLE, "arc: 8; padding: 4,8,4,8;");
        txtDesc.putClientProperty(FlatClientProperties.STYLE, "arc: 8; margin: 4,4,4,4;");

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttons.setOpaque(false);
        buttons.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, AppTheme.getBorderColor()));

        btnCancel.putClientProperty("JButton.buttonType", "roundRect");
        btnSave.putClientProperty("JButton.buttonType", "roundRect");
        btnSave.setBackground(AppTheme.PRIMARY);
        btnSave.setForeground(Color.WHITE);

        buttons.add(btnCancel);
        buttons.add(btnSave);

        btnCancel.addActionListener(e -> {
            result = Result.CANCEL;
            dispose();
        });
        btnSave.addActionListener(e -> onSave());

        spResolved.setEnabled(false);
        chkResolved.addActionListener(e -> {
            boolean enabled = chkResolved.isSelected();
            spResolved.setEnabled(enabled);
            if (enabled && spResolved.getValue() == null) {
                spResolved.setValue(new Date());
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

    private void load() {
        if (hi.getId() != null) {
            txtName.setText(hi.getName() != null ? hi.getName() : "");
            cbSeverity.setSelectedItem(hi.getSeverity() != null ? hi.getSeverity() : "MODERATE");
            txtDuration.setText(hi.getDurationDays() != null ? String.valueOf(hi.getDurationDays()) : "");
            txtDesc.setText(hi.getDescription());

            if (hi.getOccurredAt() != null) {
                spOccurred.setValue(Date.from(hi.getOccurredAt()));
            } else {
                spOccurred.setValue(new Date());
            }

            if (hi.getResolvedAt() != null) {
                chkResolved.setSelected(true);
                spResolved.setEnabled(true);
                spResolved.setValue(Date.from(hi.getResolvedAt()));
            } else {
                chkResolved.setSelected(false);
                spResolved.setEnabled(false);
                spResolved.setValue(new Date());
            }
        } else {
            Date now = new Date();
            txtName.setText("");
            cbSeverity.setSelectedItem("MODERATE");
            txtDuration.setText("");
            txtDesc.setText("");
            spOccurred.setValue(now);
            chkResolved.setSelected(false);
            spResolved.setEnabled(false);
            spResolved.setValue(now);
        }
    }

    private void onSave() {
        String name = txtName.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Name is required.", "Validation", JOptionPane.WARNING_MESSAGE);
            txtName.requestFocusInWindow();
            return;
        }

        Integer durDays = null;
        String durText = txtDuration.getText().trim();
        if (!durText.isEmpty()) {
            try {
                durDays = Integer.parseInt(durText);
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, "Duration must be a valid number.", "Validation",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        Date occ = (Date) spOccurred.getValue();
        if (occ == null) {
            JOptionPane.showMessageDialog(this, "Occurred time is required.", "Validation",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        hi.setMemberId(memberId);
        hi.setName(name);
        hi.setSeverity((String) cbSeverity.getSelectedItem());
        hi.setDurationDays(durDays);
        hi.setDescription(txtDesc.getText().trim());
        hi.setOccurredAt(toInstant(occ));

        if (chkResolved.isSelected()) {
            hi.setResolvedAt(toInstant((Date) spResolved.getValue()));
            hi.setStatus("RESOLVED");
        } else {
            hi.setResolvedAt(null);
            hi.setStatus("ACTIVE");
        }

        try (Connection c = DBConnection.getInstance().getConnection()) {
            c.setAutoCommit(false);
            try {
                if (hi.getId() == null) {
                    long id = dao.insert(c, hi);
                    hi.setId(id);
                } else {
                    dao.update(c, hi);
                }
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

    private static Instant toInstant(Date d) {
        return d != null ? d.toInstant() : null;
    }
}