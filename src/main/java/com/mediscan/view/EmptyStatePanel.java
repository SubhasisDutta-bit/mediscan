package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import com.formdev.flatlaf.extras.FlatSVGIcon;

public class EmptyStatePanel extends JPanel {

    public EmptyStatePanel(String iconName, String title, String subtitle) {
        setLayout(new GridBagLayout());
        setOpaque(false);

        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setOpaque(false);

        // Icon
        if (iconName != null && !iconName.isEmpty()) {
            try {
                // E.g. "icons/empty_folder.svg"
                FlatSVGIcon icon = new FlatSVGIcon(iconName, 64, 64);
                JLabel iconLabel = new JLabel(icon);
                iconLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
                contentPanel.add(iconLabel);
                contentPanel.add(Box.createVerticalStrut(16));
            } catch (Exception e) {
                // Ignore missing icon
            }
        }

        // Title
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(AppTheme.getHeaderFont());
        titleLabel.setForeground(AppTheme.getTextColor());
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        contentPanel.add(titleLabel);

        // Subtitle
        if (subtitle != null && !subtitle.isEmpty()) {
            contentPanel.add(Box.createVerticalStrut(8));
            JLabel subLabel = new JLabel(subtitle);
            subLabel.setFont(UIManager.getFont("Label.font"));
            subLabel.setForeground(AppTheme.getSecondaryTextColor());
            subLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            contentPanel.add(subLabel);
        }

        add(contentPanel); // Center using GridBagLayout
    }
}
