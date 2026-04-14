package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import com.mediscan.dao.AuditLogDAO;
import com.mediscan.model.AuditLogEntry;
import com.formdev.flatlaf.FlatClientProperties;

public class ActivityFeedCard extends JPanel {
    private final AuditLogDAO auditDao = new AuditLogDAO();
    private final String userId;
    private final JPanel listPanel;

    public ActivityFeedCard(String userId) {
        this.userId = userId;
        setLayout(new BorderLayout(10, 10));
        setBackground(AppTheme.getCardBackground());
        putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppTheme.getBorderColor()),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));

        JLabel title = new JLabel("Recent Activity");
        title.setFont(AppTheme.getHeaderFont());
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
        List<AuditLogEntry> logs = auditDao.getRecentLogs(userId, 6);
        
        if (logs.isEmpty()) {
            listPanel.add(new EmptyStatePanel(null, "", "No recent activity found"));
        } else {
            for (AuditLogEntry log : logs) {
                JPanel item = new JPanel(new BorderLayout(5, 5));
                item.setOpaque(false);
                item.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
                
                JLabel action = new JLabel("<html><b>" + log.getAction() + "</b> - " + log.getDescription() + "</html>");
                action.setFont(AppTheme.getSubHeaderFont().deriveFont(12f));
                
                item.add(action, BorderLayout.CENTER);
                listPanel.add(item);
                
                // Default separator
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
