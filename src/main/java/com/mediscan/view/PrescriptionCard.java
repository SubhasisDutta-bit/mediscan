package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.model.Prescription;

public class PrescriptionCard extends JPanel {
    private final Prescription prescription;
    private final int medicineCount;
    
    public interface ViewHandler {
        void onView(Prescription p);
    }

    public interface DeleteHandler {
        void onDelete(Prescription p);
    }

    public interface EditHandler {
        void onEdit(Prescription p);
    }

    public PrescriptionCard(Prescription prescription, int medicineCount,
                            ViewHandler viewHandler, DeleteHandler deleteHandler, EditHandler editHandler) {
        this.prescription = prescription;
        this.medicineCount = medicineCount;
        
        setLayout(new BorderLayout(10, 10));
        setBackground(AppTheme.getCardBackground());
        putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppTheme.getBorderColor()),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));
        
        // --- Header (Doctor & Date) ---
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        
        // Doctor Name
        String docName = prescription.getDoctorName();
        if (docName == null || docName.isEmpty()) docName = "Unknown Doctor";
        JLabel title = new JLabel("Dr. " + docName);
        title.setFont(AppTheme.getHeaderFont());
        title.setForeground(AppTheme.PRIMARY);
        header.add(title, BorderLayout.CENTER);
        
        // Date Badge
        DateTimeFormatter df = DateTimeFormatter.ofPattern("MMM d, yyyy");
        String dateStr = prescription.getPrescriptionDate() != null ? 
            prescription.getPrescriptionDate().format(df) : "No date";
        JLabel dateBadge = new JLabel(dateStr);
        dateBadge.setFont(AppTheme.getSubHeaderFont().deriveFont(11f));
        dateBadge.setForeground(AppTheme.getSecondaryTextColor());
        header.add(dateBadge, BorderLayout.EAST);
        
        add(header, BorderLayout.NORTH);
        
        // --- Body (Details Grid) ---
        JPanel body = new JPanel(new GridLayout(0, 1, 5, 5));
        body.setOpaque(false);
        
        String clinic = prescription.getClinicHospital();
        if (clinic != null && !clinic.isEmpty()) {
            body.add(createDetailLabel("Clinic/Hospital: ", clinic));
        }
        
        String diagnosis = prescription.getDiagnosis();
        if (diagnosis != null && !diagnosis.isEmpty()) {
            body.add(createDetailLabel("Diagnosis: ", diagnosis));
        }
        
        body.add(createDetailLabel("Medicines: ", String.valueOf(medicineCount)));
        
        add(body, BorderLayout.CENTER);
        
        // --- Footer (View, Edit, Delete Buttons) ---
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        footer.setOpaque(false);
        
        JButton btnView = new JButton("View");
        btnView.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 4,12,4,12;");
        btnView.addActionListener(e -> {
            if (viewHandler != null) viewHandler.onView(prescription);
        });
        footer.add(btnView);

        JButton btnEdit = new JButton("Re-scan");
        btnEdit.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 4,10,4,10;");
        btnEdit.setBackground(new Color(33, 150, 243));
        btnEdit.setForeground(Color.WHITE);
        btnEdit.addActionListener(e -> {
            if (editHandler != null) editHandler.onEdit(prescription);
        });
        footer.add(btnEdit);

        JButton btnDelete = new JButton("Delete");
        btnDelete.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 4,10,4,10;");
        btnDelete.setBackground(new Color(211, 47, 47));
        btnDelete.setForeground(Color.WHITE);
        btnDelete.addActionListener(e -> {
            if (deleteHandler != null) deleteHandler.onDelete(prescription);
        });
        footer.add(btnDelete);
        
        add(footer, BorderLayout.SOUTH);
    }

    // Backward compatibility: old 3-arg constructor
    public PrescriptionCard(Prescription prescription, int medicineCount, ViewHandler viewHandler) {
        this(prescription, medicineCount, viewHandler, null, null);
    }
    
    private JLabel createDetailLabel(String labelText, String valueText) {
        JLabel lbl = new JLabel("<html><span style='color:" + toHex(AppTheme.getSecondaryTextColor()) + 
            "'>" + labelText + "</span> <b>" + valueText + "</b></html>");
        lbl.setFont(AppTheme.getSubHeaderFont().deriveFont(Font.PLAIN, 13f));
        lbl.setForeground(AppTheme.getTextColor());
        return lbl;
    }
    
    private String toHex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }
}
