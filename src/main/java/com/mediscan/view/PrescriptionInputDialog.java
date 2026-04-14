package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import com.mediscan.model.Prescription;
import com.mediscan.model.PrescriptionMedicine;
import com.mediscan.util.SimpleOCRUtil;

/**
 * Simple prescription input dialog using OCR text extraction
 * This demonstrates how to use SimpleOCRUtil for prescription parsing
 */
public class PrescriptionInputDialog extends JDialog {
    
    private JTextField doctorField;
    private JTextField clinicField;
    private JTextArea prescriptionTextArea;
    private JTextArea diagnosisArea;
    private JTextArea notesArea;
    
    private Prescription result;
    private List<PrescriptionMedicine> medicines;
    
    public PrescriptionInputDialog(java.awt.Window parent) {
        super(parent, "Add Prescription", ModalityType.APPLICATION_MODAL);
        initialize();
    }
    
    private void initialize() {
        setLayout(new BorderLayout());
        
        // Main form panel
        JPanel formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 5, 5, 5);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        
        int row = 0;
        
        // Doctor name
        g.gridx = 0; g.gridy = row; g.weightx = 0;
        formPanel.add(new JLabel("Doctor Name:"), g);
        g.gridx = 1; g.gridy = row; g.weightx = 1;
        doctorField = new JTextField(20);
        formPanel.add(doctorField, g);
        row++;
        
        // Clinic/Hospital
        g.gridx = 0; g.gridy = row; g.weightx = 0;
        formPanel.add(new JLabel("Clinic/Hospital:"), g);
        g.gridx = 1; g.gridy = row; g.weightx = 1;
        clinicField = new JTextField(20);
        formPanel.add(clinicField, g);
        row++;
        
        // Prescription text (for OCR parsing)
        g.gridx = 0; g.gridy = row; g.weightx = 0;
        formPanel.add(new JLabel("Prescription Text:"), g);
        g.gridx = 1; g.gridy = row; g.weightx = 1; g.weighty = 1;
        prescriptionTextArea = new JTextArea(8, 30);
        prescriptionTextArea.setLineWrap(true);
        prescriptionTextArea.setWrapStyleWord(true);
        formPanel.add(new JScrollPane(prescriptionTextArea), g);
        row++;
        
        // Diagnosis
        g.gridx = 0; g.gridy = row; g.weightx = 0; g.weighty = 0;
        formPanel.add(new JLabel("Diagnosis:"), g);
        g.gridx = 1; g.gridy = row; g.weightx = 1; g.weighty = 1;
        diagnosisArea = new JTextArea(3, 30);
        diagnosisArea.setLineWrap(true);
        diagnosisArea.setWrapStyleWord(true);
        formPanel.add(new JScrollPane(diagnosisArea), g);
        row++;
        
        // Notes
        g.gridx = 0; g.gridy = row; g.weightx = 0; g.weighty = 0;
        formPanel.add(new JLabel("Notes:"), g);
        g.gridx = 1; g.gridy = row; g.weightx = 1; g.weighty = 1;
        notesArea = new JTextArea(3, 30);
        notesArea.setLineWrap(true);
        notesArea.setWrapStyleWord(true);
        formPanel.add(new JScrollPane(notesArea), g);
        
        add(formPanel, BorderLayout.CENTER);
        
        // Buttons panel
        JPanel buttonPanel = new JPanel();
        JButton parseButton = new JButton("Parse Text");
        JButton saveButton = new JButton("Save");
        JButton cancelButton = new JButton("Cancel");
        
        parseButton.addActionListener(e -> parsePrescriptionText());
        saveButton.addActionListener(e -> savePrescription());
        cancelButton.addActionListener(e -> dispose());
        
        buttonPanel.add(parseButton);
        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);
        
        add(buttonPanel, BorderLayout.SOUTH);
        
        pack();
        setLocationRelativeTo(getParent());
    }
    
    private void parsePrescriptionText() {
        String text = prescriptionTextArea.getText().trim();
        if (text.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter prescription text to parse.");
            return;
        }
        
        try {
            // Extract doctor name
            String doctor = SimpleOCRUtil.extractDoctorName(text);
            if (doctor != null && !doctor.isEmpty()) {
                doctorField.setText(doctor);
            }
            
            // Extract diagnosis
            String diagnosis = SimpleOCRUtil.extractDiagnosis(text);
            if (diagnosis != null && !diagnosis.isEmpty()) {
                diagnosisArea.setText(diagnosis);
            }
            
            // Extract medicines
            SimpleOCRUtil.ExtractedMedicineInfo[] extractedMeds = 
                SimpleOCRUtil.extractMedicines(text);
            
            if (extractedMeds.length > 0) {
                StringBuilder medicineList = new StringBuilder();
                medicineList.append("Extracted Medicines:\n");
                for (SimpleOCRUtil.ExtractedMedicineInfo med : extractedMeds) {
                    medicineList.append("- ").append(med.medicineName);
                    if (med.dose != null && !med.dose.isEmpty()) {
                        medicineList.append(" ").append(med.dose);
                    }
                    if (med.frequency != null && !med.frequency.isEmpty()) {
                        medicineList.append(" (").append(med.frequency).append(")");
                    }
                    medicineList.append("\n");
                }
                
                JOptionPane.showMessageDialog(this, 
                    medicineList.toString(), 
                    "Parsed Medicines", 
                    JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, 
                    "No medicines found in the text. Please check the format.", 
                    "No Medicines Found", 
                    JOptionPane.WARNING_MESSAGE);
            }
            
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, 
                "Error parsing prescription text: " + e.getMessage(), 
                "Parse Error", 
                JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void savePrescription() {
        String doctor = doctorField.getText().trim();
        if (doctor.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Doctor name is required.");
            return;
        }
        
        // Create prescription object
        result = new Prescription();
        result.setDoctorName(doctor);
        result.setClinicHospital(clinicField.getText().trim());
        result.setDiagnosis(diagnosisArea.getText().trim());
        result.setNotes(notesArea.getText().trim());
        result.setPrescriptionDate(java.time.LocalDate.now());
        
        // For now, just show success
        JOptionPane.showMessageDialog(this, 
            "Prescription saved successfully!\n" +
            "Doctor: " + doctor + "\n" +
            "Clinic: " + result.getClinicHospital() + "\n" +
            "Diagnosis: " + result.getDiagnosis(),
            "Success", 
            JOptionPane.INFORMATION_MESSAGE);
        
        dispose();
    }
    
    public Prescription getResult() {
        return result;
    }
    
    public List<PrescriptionMedicine> getMedicines() {
        return medicines;
    }
    
    /**
     * Test method to demonstrate the dialog
     */
    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(() -> {
            PrescriptionInputDialog dialog = new PrescriptionInputDialog(null);
            dialog.setVisible(true);
            
            Prescription result = dialog.getResult();
            if (result != null) {
                System.out.println("Prescription created: " + result.getDoctorName());
            }
        });
    }
}

