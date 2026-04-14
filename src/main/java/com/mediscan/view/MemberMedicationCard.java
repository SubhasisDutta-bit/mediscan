package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.model.AppEvent;
import com.mediscan.model.EventBus;
import com.mediscan.model.Medication;
import com.mediscan.util.MedicationCostUtil;

/**
 * Card displaying medication details with costs for a selected member
 */
public class MemberMedicationCard extends JPanel {
    private static final long serialVersionUID = 1L;
    
    private final MedicationDAO medDao = new MedicationDAO();
    private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
    private final MedicationCostUtil costUtil = new MedicationCostUtil();
    
    private final JPanel contentPanel;
    private Long currentMemberId;
    
    public MemberMedicationCard() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("💊 Medication Details"));
        setPreferredSize(new Dimension(0, 200));
        
        contentPanel = new JPanel(new BorderLayout());
        contentPanel.setOpaque(false);
        add(contentPanel, BorderLayout.CENTER);
        
        // Listen for medication changes
        EventBus.addListener(AppEvent.MEDICATION_PLAN_SYNCED, e -> reload());
        EventBus.addListener(AppEvent.REFRESH_ALL, e -> reload());
        
        // Initial empty state
        showEmptyState();
    }
    
    public void loadForMember(Long memberId) {
        this.currentMemberId = memberId;
        
        if (memberId == null) {
            showEmptyState();
            return;
        }
        
        try {
            List<Medication> meds = medDao.listByMember(memberId);
            LocalDate today = LocalDate.now();
            
            // Filter active medications
            List<MedicationCostItem> medicationCosts = new ArrayList<>();
            double totalCost = 0.0;
            
            for (Medication med : meds) {
                // Filter active medications
                if (med.getStartDate() != null && med.getStartDate().isAfter(today)) continue;
                if (med.getEndDate() != null && med.getEndDate().isBefore(today)) continue;
                if (med.isPrn()) continue; // Skip PRN medications for cost calculation
                
                if (med.getPricePerUnit() != null && med.getPricePerUnit() > 0) {
                    try {
                        int doseTimes = doseDao.listTimes(med.getId()).size();
                        if (doseTimes == 0) doseTimes = 1;
                        
                        double monthlyCost = costUtil.calculateMonthlyCost(med, doseTimes);
                        if (monthlyCost > 0) {
                            medicationCosts.add(new MedicationCostItem(med.getName(), monthlyCost));
                            totalCost += monthlyCost;
                        }
                    } catch (Exception e) {
                        // Ignore errors for individual medications
                    }
                }
            }
            
            updateContent(medicationCosts, totalCost);
            
        } catch (Exception e) {
            showErrorState(e.getMessage());
        }
    }
    
    private void updateContent(List<MedicationCostItem> medicationCosts, double totalCost) {
        contentPanel.removeAll();
        
        if (medicationCosts.isEmpty()) {
            JLabel noMedsLabel = new JLabel("<html><center>No medicines assigned.</center></html>", 
                SwingConstants.CENTER);
            noMedsLabel.setFont(noMedsLabel.getFont().deriveFont(Font.PLAIN, 14f));
            noMedsLabel.setForeground(new Color(100, 100, 100));
            noMedsLabel.setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 10));
            contentPanel.add(noMedsLabel, BorderLayout.CENTER);
        } else {
            // Build HTML content
            StringBuilder html = new StringBuilder("<html><body style='margin: 0; padding: 12px; font-family: Sans-serif;'>");
            
            // List all medications
            for (MedicationCostItem item : medicationCosts) {
                html.append("<div style='margin: 6px 0; font-size: 14px;'>");
                html.append(escapeHtml(item.name));
                html.append(" — ");
                html.append("<span style='font-weight: bold; color: #1976D2;'>");
                html.append(costUtil.formatCost(item.monthlyCost)).append("/month");
                html.append("</span>");
                html.append("</div>");
            }
            
            // Total
            html.append("<hr style='margin: 12px 0 8px 0; border: 0; border-top: 2px solid #E0E0E0;'/>");
            html.append("<div style='margin: 8px 0; font-size: 16px; font-weight: bold; color: #333;'>");
            html.append("Total medication bill: ");
            html.append("<span style='color: #1976D2;'>");
            html.append(costUtil.formatCost(totalCost)).append("/month");
            html.append("</span>");
            html.append("</div>");
            
            html.append("</body></html>");
            
            JLabel contentLabel = new JLabel(html.toString());
            contentLabel.setVerticalAlignment(SwingConstants.TOP);
            
            JScrollPane scrollPane = new JScrollPane(contentLabel);
            scrollPane.setBorder(null);
            scrollPane.getVerticalScrollBar().setUnitIncrement(16);
            contentPanel.add(scrollPane, BorderLayout.CENTER);
        }
        
        contentPanel.revalidate();
        contentPanel.repaint();
    }
    
    private void showEmptyState() {
        contentPanel.removeAll();
        JLabel emptyLabel = new JLabel("<html><center>Select a member to view medication details.</center></html>",
            SwingConstants.CENTER);
        emptyLabel.setFont(emptyLabel.getFont().deriveFont(Font.PLAIN, 14f));
        emptyLabel.setForeground(new Color(150, 150, 150));
        emptyLabel.setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 10));
        contentPanel.add(emptyLabel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();
    }
    
    private void showErrorState(String error) {
        contentPanel.removeAll();
        JLabel errorLabel = new JLabel("<html><center>Error loading medications:<br>" + 
            escapeHtml(error) + "</center></html>", SwingConstants.CENTER);
        errorLabel.setFont(errorLabel.getFont().deriveFont(Font.PLAIN, 12f));
        errorLabel.setForeground(new Color(200, 0, 0));
        errorLabel.setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 10));
        contentPanel.add(errorLabel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();
    }
    
    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;");
    }
    
    public void reload() {
        loadForMember(currentMemberId);
    }
    
    private static class MedicationCostItem {
        final String name;
        final double monthlyCost;
        
        MedicationCostItem(String name, double monthlyCost) {
            this.name = name;
            this.monthlyCost = monthlyCost;
        }
    }
}

