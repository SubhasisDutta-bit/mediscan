package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import com.formdev.flatlaf.FlatClientProperties;

public class StatCard extends JPanel {
    private final JLabel lblValue;
    private final JLabel lblTitle;
    private final JLabel lblIcon;

    public StatCard(String title, String initialValue, Icon icon, Color color) {
        setLayout(new BorderLayout(10, 10));
        setBackground(AppTheme.getCardBackground());
        putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 4, 1, 1, color),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));

        lblTitle = new JLabel(title);
        lblTitle.setFont(AppTheme.getSubHeaderFont());
        lblTitle.setForeground(AppTheme.getSecondaryTextColor());

        lblValue = new JLabel(initialValue);
        lblValue.setFont(AppTheme.getTitleFont().deriveFont(28f));
        lblValue.setForeground(AppTheme.getTextColor());

        lblIcon = new JLabel();
        if (icon != null) {
            lblIcon.setIcon(icon);
        } else {
            lblIcon.setText("●");
            lblIcon.setForeground(color);
            lblIcon.setFont(new Font("SansSerif", Font.PLAIN, 24));
        }

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(lblTitle, BorderLayout.WEST);
        top.add(lblIcon, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(lblValue, BorderLayout.CENTER);
    }

    public void setValue(String val) {
        lblValue.setText(val);
    }
}
