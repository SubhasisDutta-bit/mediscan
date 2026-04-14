package com.mediscan.view;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.dao.PrescriptionMedicineDAO;
import com.mediscan.model.Prescription;
import com.mediscan.model.PrescriptionMedicine;

public class PrescriptionDetailDialog extends JDialog {
    private final Prescription prescription;
    private final PrescriptionMedicineDAO pmDao = new PrescriptionMedicineDAO();
    private List<PrescriptionMedicine> medicines = new ArrayList<>();

    private final JTable table = new JTable(new MedsModel());

    // Add Medicine Input Fields
    private final JTextField txtMedicineName = new JTextField(15);
    private final JTextField txtDose = new JTextField(10);
    private final JTextField txtFrequency = new JTextField(10);
    private final JTextField txtDurationDays = new JTextField(5);
    private final JTextField txtStrength = new JTextField(10);
    private final JTextField txtForm = new JTextField(10);
    private final JTextField txtRoute = new JTextField(10);

    public PrescriptionDetailDialog(Window owner, Prescription prescription) {
        super(owner, "Prescription Details", ModalityType.APPLICATION_MODAL);
        this.prescription = prescription;

        getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_BACKGROUND, AppTheme.getPanelBackground());
        getContentPane().setBackground(AppTheme.getPanelBackground());

        buildUI();
        loadMedicines();

        setSize(700, 500);
        setLocationRelativeTo(owner);
    }

    private void buildUI() {
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        mainPanel.setOpaque(false);

        // --- Header (Details) ---
        JPanel header = new JPanel(new GridLayout(0, 2, 10, 10));
        header.setOpaque(false);

        DateTimeFormatter df = DateTimeFormatter.ofPattern("MMM d, yyyy");
        String dateStr = prescription.getPrescriptionDate() != null ? prescription.getPrescriptionDate().format(df)
                : "N/A";

        header.add(createDetailLabel("Doctor:",
                "Dr. " + (prescription.getDoctorName() != null ? prescription.getDoctorName() : "Unknown")));
        header.add(createDetailLabel("Date:", dateStr));
        header.add(createDetailLabel("Clinic/Hospital:",
                prescription.getClinicHospital() != null ? prescription.getClinicHospital() : "-"));
        header.add(createDetailLabel("Diagnosis:",
                prescription.getDiagnosis() != null ? prescription.getDiagnosis() : "-"));

        JPanel headerWrapper = new JPanel(new BorderLayout());
        headerWrapper.setOpaque(false);
        headerWrapper.add(header, BorderLayout.CENTER);

        if (prescription.getNotes() != null && !prescription.getNotes().isEmpty()) {
            JLabel notesLbl = createDetailLabel("Notes:", prescription.getNotes());
            notesLbl.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
            headerWrapper.add(notesLbl, BorderLayout.SOUTH);
        }

        mainPanel.add(headerWrapper, BorderLayout.NORTH);

        // --- Body (Medicines Table) ---
        table.setFillsViewportHeight(true);
        table.setRowHeight(24);
        table.putClientProperty(FlatClientProperties.STYLE, "showHorizontalLines: true; showVerticalLines: true;");
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(AppTheme.getBorderColor()));

        JPanel tablePanel = new JPanel(new BorderLayout(0, 5));
        tablePanel.setOpaque(false);
        JLabel lblMeds = new JLabel("Prescribed Medicines");
        lblMeds.setFont(AppTheme.getHeaderFont());
        tablePanel.add(lblMeds, BorderLayout.NORTH);
        tablePanel.add(scroll, BorderLayout.CENTER);

        mainPanel.add(tablePanel, BorderLayout.CENTER);

        // --- Add Medicine Panel ---
        JPanel addMedPanel = buildAddMedicinePanel();
        mainPanel.add(addMedPanel, BorderLayout.SOUTH);

        getContentPane().add(mainPanel);
    }

    private JPanel buildAddMedicinePanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder("Add Medicine"),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));

        // Input fields grid
        JPanel fieldsPanel = new JPanel(new GridLayout(2, 4, 8, 8));
        fieldsPanel.setOpaque(false);

        fieldsPanel.add(createFieldPanel("Medicine Name:", txtMedicineName));
        fieldsPanel.add(createFieldPanel("Strength:", txtStrength));
        fieldsPanel.add(createFieldPanel("Form:", txtForm));
        fieldsPanel.add(createFieldPanel("Route:", txtRoute));

        fieldsPanel.add(createFieldPanel("Dose:", txtDose));
        fieldsPanel.add(createFieldPanel("Frequency:", txtFrequency));
        fieldsPanel.add(createFieldPanel("Duration (Days):", txtDurationDays));

        panel.add(fieldsPanel, BorderLayout.CENTER);

        // Add Medicine Button
        JButton btnAddMedicine = new JButton("Add Medicine");
        btnAddMedicine.putClientProperty("JButton.buttonType", "roundRect");
        btnAddMedicine.addActionListener(e -> addMedicineToList());

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnPanel.setOpaque(false);
        btnPanel.add(btnAddMedicine);

        panel.add(btnPanel, BorderLayout.SOUTH);

        // Footer buttons (Save/Cancel)
        JPanel footerPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footerPanel.setOpaque(false);

        JButton btnSave = new JButton("Save");
        btnSave.putClientProperty("JButton.buttonType", "roundRect");
        btnSave.addActionListener(e -> savePrescription());

        JButton btnCancel = new JButton("Cancel");
        btnCancel.putClientProperty("JButton.buttonType", "roundRect");
        btnCancel.addActionListener(e -> dispose());

        footerPanel.add(btnSave);
        footerPanel.add(btnCancel);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(panel, BorderLayout.NORTH);
        wrapper.add(footerPanel, BorderLayout.SOUTH);

        return wrapper;
    }

    private JPanel createFieldPanel(String label, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(5, 0));
        p.setOpaque(false);
        JLabel lbl = new JLabel(label);
        lbl.setFont(AppTheme.getSubHeaderFont().deriveFont(Font.PLAIN, 10f));
        p.add(lbl, BorderLayout.NORTH);
        field.setFont(AppTheme.getSubHeaderFont().deriveFont(Font.PLAIN, 11f));
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private void addMedicineToList() {
        String name = txtMedicineName.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter medicine name", "Required Field",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        PrescriptionMedicine pm = new PrescriptionMedicine();
        pm.setPrescriptionId(prescription.getId());
        pm.setMedicineName(name);
        pm.setStrength(txtStrength.getText().trim());
        pm.setForm(txtForm.getText().trim());
        pm.setRoute(txtRoute.getText().trim());
        pm.setDose(txtDose.getText().trim());
        pm.setFrequency(txtFrequency.getText().trim());

        try {
            Integer durationDays = Integer.parseInt(txtDurationDays.getText().trim());
            pm.setDurationDays(durationDays);
        } catch (NumberFormatException ex) {
            pm.setDurationDays(null);
        }

        medicines.add(pm);
        ((MedsModel) table.getModel()).fireTableDataChanged();

        // Clear fields
        txtMedicineName.setText("");
        txtStrength.setText("");
        txtForm.setText("");
        txtRoute.setText("");
        txtDose.setText("");
        txtFrequency.setText("");
        txtDurationDays.setText("");
        txtMedicineName.requestFocus();
    }

    private void savePrescription() {
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                for (PrescriptionMedicine medicine : medicines) {
                    if (medicine.getId() == null) {
                        pmDao.create(medicine);
                    } else {
                        pmDao.update(medicine);
                    }
                }
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(PrescriptionDetailDialog.this, "Prescription saved successfully",
                            "Success", JOptionPane.INFORMATION_MESSAGE);
                    dispose();
                } catch (Exception e) {
                    System.err.println("Error saving prescription: " + e.getMessage());
                    JOptionPane.showMessageDialog(PrescriptionDetailDialog.this, "Error saving: " + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void loadMedicines() {
        if (prescription.getId() == null)
            return;

        SwingWorker<List<PrescriptionMedicine>, Void> worker = new SwingWorker<List<PrescriptionMedicine>, Void>() {
            @Override
            protected List<PrescriptionMedicine> doInBackground() throws Exception {
                return pmDao.listByPrescription(prescription.getId());
            }

            @Override
            protected void done() {
                try {
                    medicines = get();
                    ((MedsModel) table.getModel()).fireTableDataChanged();
                } catch (Exception e) {
                    System.err.println("Error loading prescription medicines: " + e.getMessage());
                }
            }
        };
        worker.execute();
    }

    private JLabel createDetailLabel(String labelText, String valueText) {
        JLabel lbl = new JLabel("<html><span style='color:" + toHex(AppTheme.getSecondaryTextColor()) + "'>" + labelText
                + "</span> <br/><b>" + valueText + "</b></html>");
        lbl.setFont(AppTheme.getSubHeaderFont().deriveFont(Font.PLAIN, 12f));
        lbl.setForeground(AppTheme.getTextColor());
        return lbl;
    }

    private String toHex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    class MedsModel extends AbstractTableModel {
        private final String[] cols = { "Medicine Name", "Strength", "Form", "Route", "Dose", "Duration (Days)" };

        @Override
        public int getRowCount() {
            return medicines.size();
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
            PrescriptionMedicine m = medicines.get(r);
            if (c == 0)
                return m.getMedicineName() != null ? m.getMedicineName() : "";
            if (c == 1)
                return m.getStrength() != null ? m.getStrength() : "";
            if (c == 2)
                return m.getForm() != null ? m.getForm() : "";
            if (c == 3)
                return m.getRoute() != null ? m.getRoute() : "";
            if (c == 4)
                return m.getDose() != null ? m.getDose() : "";
            if (c == 5)
                return m.getDurationDays() != null ? m.getDurationDays() : "N/A";
            return "";
        }
    }
}
