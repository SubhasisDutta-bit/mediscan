package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.model.Medication;

public class MedicationCard extends JPanel {
    private final Medication medication;
    private final String issueName;
    private final String timesSummary;
    private final String monthlyCost;
    
    public interface EditHandler {
        void onEdit(Medication med);
    }

    public MedicationCard(Medication medication, String issueName, String timesSummary, String monthlyCost, EditHandler editHandler) {
        this.medication = medication;
        this.issueName = issueName;
        this.timesSummary = timesSummary;
        this.monthlyCost = monthlyCost;
        
        setLayout(new BorderLayout(10, 10));
        setBackground(AppTheme.getCardBackground());
        putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppTheme.getBorderColor()),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));
        
        // --- Header (Name & Edit Button) ---
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        
        // Name & Strength
        String titleStr = medication.getName() != null ? medication.getName() : "Unknown";
        if (medication.getStrength() != null && !medication.getStrength().trim().isEmpty()) {
            titleStr += " " + medication.getStrength();
        }
        JLabel title = new JLabel(titleStr);
        title.setFont(AppTheme.getHeaderFont());
        title.setForeground(AppTheme.PRIMARY);
        
        // PRN Badge
        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        titlePanel.setOpaque(false);
        titlePanel.add(title);
        if (medication.isPrn()) {
            JLabel prnBadge = new JLabel(" PRN ");
            prnBadge.setFont(AppTheme.getSubHeaderFont().deriveFont(10f));
            prnBadge.setOpaque(true);
            prnBadge.setBackground(AppTheme.WARNING);
            prnBadge.setForeground(Color.WHITE);
            prnBadge.putClientProperty(FlatClientProperties.STYLE, "arc: 10;");
            titlePanel.add(prnBadge);
        }
        
        header.add(titlePanel, BorderLayout.CENTER);
        
        // Edit Button
        JButton btnEdit = new JButton("Edit");
        btnEdit.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 2,8,2,8;");
        btnEdit.addActionListener(e -> {
            if (editHandler != null) editHandler.onEdit(medication);
        });
        header.add(btnEdit, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        
        // --- Body (Details Grid) ---
        JPanel body = new JPanel(new GridLayout(0, 2, 10, 8));
        body.setOpaque(false);
        
        addDetailRow(body, "Form/Route:", formatRoute(medication));
        addDetailRow(body, "Dose:", medication.getDose());
        addDetailRow(body, "Schedule:", medication.isPrn() ? "As needed" : timesSummary);
        addDetailRow(body, "For Issue:", issueName != null && !issueName.isEmpty() ? issueName : "N/A");
        
        DateTimeFormatter df = DateTimeFormatter.ofPattern("MMM d, yyyy");
        String start = medication.getStartDate() != null ? medication.getStartDate().format(df) : "";
        String end = medication.getEndDate() != null ? medication.getEndDate().format(df) : "Ongoing";
        addDetailRow(body, "Duration:", start + " - " + end);
        addDetailRow(body, "Monthly Cost:", monthlyCost != null && !monthlyCost.isEmpty() ? monthlyCost : "N/A");
        
        add(body, BorderLayout.CENTER);
        
        // --- Instructions ---
        if (medication.getInstructions() != null && !medication.getInstructions().trim().isEmpty()) {
            JLabel instrLabel = new JLabel("<html><i>Note: " + medication.getInstructions() + "</i></html>");
            instrLabel.setForeground(AppTheme.getSecondaryTextColor());
            instrLabel.setFont(AppTheme.getSubHeaderFont().deriveFont(Font.PLAIN, 12f));
            add(instrLabel, BorderLayout.SOUTH);
        }
    }
    
    private void addDetailRow(JPanel parent, String label, String value) {
        JLabel lbl = new JLabel(label);
        lbl.setForeground(AppTheme.getSecondaryTextColor());
        lbl.setFont(AppTheme.getSubHeaderFont().deriveFont(Font.PLAIN, 12f));
        
        JLabel val = new JLabel(value != null && !value.trim().isEmpty() ? value : "-");
        val.setForeground(AppTheme.getTextColor());
        val.setFont(AppTheme.getSubHeaderFont().deriveFont(Font.PLAIN, 13f));
        
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        row.setOpaque(false);
        row.add(lbl);
        row.add(val);
        parent.add(row);
    }
    
    private String formatRoute(Medication m) {
        String f = m.getForm() != null ? m.getForm() : "";
        String r = m.getRoute() != null ? m.getRoute() : "";
        if (!f.isEmpty() && !r.isEmpty()) return f + " (" + r + ")";
        if (!f.isEmpty()) return f;
        if (!r.isEmpty()) return r;
        return "-";
    }
}
