package com.mediscan.view;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.mediscan.model.PrescriptionMedicine;

/**
 * Demo application for Prescription Scanning System
 * 
 * This demonstrates the complete workflow:
 * 1. Upload handwritten prescription image
 * 2. OCR extracts text from image
 * 3. Auto-fills form fields with extracted data
 * 4. User reviews and edits if needed
 * 5. Generates formatted report (Word/PDF/HTML/Text)
 */
public class PrescriptionScanningDemo {
    
    public static void main(String[] args) {
        // Set system look and feel
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        // Create and show the demo dialog
        SwingUtilities.invokeLater(() -> {
            // Demo uses null memberId - will use SELF member as fallback
            PrescriptionScanningDialog dialog = new PrescriptionScanningDialog(null, null);
            dialog.setVisible(true);
            
            // Show results when dialog closes
            if (dialog.getPrescription() != null) {
                showResults(dialog);
            }
        });
    }
    
    private static void showResults(PrescriptionScanningDialog dialog) {
        StringBuilder results = new StringBuilder();
        results.append("PRESCRIPTION SCANNING DEMO RESULTS\n");
        results.append("==================================\n\n");
        
        results.append("Doctor: ").append(dialog.getPrescription().getDoctorName()).append("\n");
        results.append("Clinic: ").append(dialog.getPrescription().getClinicHospital()).append("\n");
        results.append("Diagnosis: ").append(dialog.getPrescription().getDiagnosis()).append("\n");
        results.append("Medicines: ").append(dialog.getMedicines().size()).append("\n\n");
        
        results.append("EXTRACTED TEXT:\n");
        results.append("---------------\n");
        results.append(dialog.getExtractedText()).append("\n\n");
        
        results.append("MEDICINES LIST:\n");
        results.append("---------------\n");
        for (int i = 0; i < dialog.getMedicines().size(); i++) {
            PrescriptionMedicine med = dialog.getMedicines().get(i);
            results.append(String.format("%d. %s - %s (%s)\n", 
                i + 1, med.getMedicineName(), med.getDose(), med.getFrequency()));
        }
        
        // Show results in a dialog
        JTextArea textArea = new JTextArea(results.toString());
        textArea.setEditable(false);
        textArea.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 12));
        
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setPreferredSize(new java.awt.Dimension(600, 400));
        
        JOptionPane.showMessageDialog(null, scrollPane, "Demo Results", JOptionPane.INFORMATION_MESSAGE);
    }
}

