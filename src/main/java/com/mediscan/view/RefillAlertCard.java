package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import com.mediscan.dao.RefillAlertDAO;
import com.mediscan.model.RefillAlert;
import com.formdev.flatlaf.FlatClientProperties;

public class RefillAlertCard extends JPanel {
    private final RefillAlertDAO alertDao = new RefillAlertDAO();
    private final String userId;
    private final JPanel listPanel;

    public RefillAlertCard(String userId) {
        this.userId = userId;
        setLayout(new BorderLayout(10, 10));
        setBackground(AppTheme.getCardBackground());
        putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppTheme.getBorderColor()),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));

        JLabel title = new JLabel("Refill Alerts");
        title.setFont(AppTheme.getHeaderFont());
        title.setForeground(AppTheme.DANGER);
        add(title, BorderLayout.NORTH);

        listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setOpaque(false);
        
        JScrollPane scroll = new JScrollPane(listPanel);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        add(scroll, BorderLayout.CENTER);
    }

    public void reload() {
        listPanel.removeAll();
        // Show alerts for meds expiring within 14 days OR having low stock
        List<RefillAlert> alerts = alertDao.getExpiringMedications(userId, 14);
        List<RefillAlert> lowStock = alertDao.getLowStockMedications(userId);
        
        // Merge without duplicates based on Med ID
        for (RefillAlert stockAlert : lowStock) {
            boolean exists = alerts.stream().anyMatch(a -> a.getMedicationId() == stockAlert.getMedicationId());
            if (!exists) alerts.add(stockAlert);
        }
        
        if (alerts.isEmpty()) {
            listPanel.add(new EmptyStatePanel(null, "", "No refill alerts at this time"));
        } else {
            for (RefillAlert alert : alerts) {
                JPanel item = new JPanel(new BorderLayout());
                item.setOpaque(false);
                item.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
                
                JLabel name = new JLabel("<html><b>" + alert.getMedicationName() + "</b> (" + alert.getMemberName() + ")</html>");
                String reason = alert.getAlertType().equals("LOW_STOCK") 
                    ? alert.getRemainingQuantity() + " doses left"
                    : alert.getDaysRemaining() + " days left";
                JLabel days = new JLabel(reason);
                days.setForeground(AppTheme.DANGER);
                
                item.add(name, BorderLayout.CENTER);
                item.add(days, BorderLayout.EAST);
                listPanel.add(item);
                
                // separator
                JPanel sep = new JPanel();
                sep.setBackground(AppTheme.getBorderColor());
                sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
                listPanel.add(sep);
            }
        }
        revalidate();
        repaint();
    }
}
