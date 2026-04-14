package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

import com.formdev.flatlaf.FlatClientProperties;

/**
 * A reusable collapsible/expandable panel with a clickable header.
 * Wraps any JComponent and allows the user to slide-hide and slide-show it.
 */
public class CollapsiblePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JPanel header;
    private final JComponent content;
    private final JLabel chevron;
    private boolean expanded = true;

    // Animation
    private Timer animTimer;
    private int targetHeight;
    private int currentAnimHeight;
    private static final int ANIM_STEP = 30;
    private static final int ANIM_DELAY = 12;

    public CollapsiblePanel(String title, JComponent content) {
        this(title, content, true);
    }

    public CollapsiblePanel(String title, JComponent content, boolean startExpanded) {
        super(new BorderLayout());
        this.content = content;
        this.expanded = startExpanded;

        setBackground(AppTheme.getCardBackground());
        putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppTheme.getBorderColor()),
            BorderFactory.createEmptyBorder(0, 0, 0, 0)
        ));

        // --- Header bar ---
        header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(AppTheme.getSubHeaderFont());
        header.add(titleLabel, BorderLayout.CENTER);

        chevron = new JLabel(expanded ? "▼" : "▶");
        chevron.setFont(chevron.getFont().deriveFont(Font.PLAIN, 12f));
        chevron.setForeground(AppTheme.getSecondaryTextColor());
        header.add(chevron, BorderLayout.EAST);

        header.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                toggle();
            }
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                header.setBackground(new Color(0, 0, 0, 15));
                header.setOpaque(true);
                header.repaint();
            }
            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                header.setOpaque(false);
                header.repaint();
            }
        });

        add(header, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);

        if (!startExpanded) {
            content.setVisible(false);
        }
    }

    public void toggle() {
        expanded = !expanded;
        chevron.setText(expanded ? "▼" : "▶");

        if (animTimer != null && animTimer.isRunning()) {
            animTimer.stop();
        }

        if (expanded) {
            // Show content (expand)
            content.setVisible(true);
            revalidate();
            repaint();
        } else {
            // Hide content (collapse)
            content.setVisible(false);
            revalidate();
            repaint();
        }
    }

    public boolean isExpanded() {
        return expanded;
    }

    public void setExpanded(boolean expand) {
        if (expand != expanded) {
            toggle();
        }
    }
}
