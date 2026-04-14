package com.mediscan.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatClientProperties;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

public class AppTheme {
    // Primary brand colors
    public static final Color PRIMARY = new Color(25, 118, 210);
    public static final Color PRIMARY_LIGHT = new Color(66, 165, 245);
    public static final Color PRIMARY_DARK = new Color(21, 101, 192);

    // Semantic colors
    public static final Color SUCCESS = new Color(46, 125, 50);
    public static final Color WARNING = new Color(239, 108, 0);
    public static final Color DANGER = new Color(198, 40, 40);
    public static final Color INFO = new Color(2, 119, 189);
    
    // Gradients & Charts
    public static final Color[] CHART_COLORS = {
        new Color(66, 165, 245), // Blue
        new Color(102, 187, 106), // Green
        new Color(255, 167, 38), // Orange
        new Color(239, 83, 80), // Red
        new Color(171, 71, 188) // Purple
    };

    public static Color getCardBackground() {
        return UIManager.getColor("Panel.background");
    }

    public static Color getPanelBackground() {
        return UIManager.getColor("Panel.background");
    }

    public static Color getBackground() {
        return UIManager.getColor("Panel.background");
    }

    public static Font getStandardFont() {
        Font base = UIManager.getFont("Label.font");
        return base != null ? base : new Font("SansSerif", Font.PLAIN, 12);
    }
    
    public static Font getMonospacedFont() {
        return new Font(Font.MONOSPACED, Font.PLAIN, 13);
    }

    public static Color getTextColor() {
        return UIManager.getColor("Label.foreground");
    }

    public static Color getSecondaryTextColor() {
        return UIManager.getColor("Label.disabledForeground");
    }

    public static Color getBorderColor() {
        return UIManager.getColor("Component.borderColor");
    }
    
    public static Font getHeaderFont() {
        Font base = UIManager.getFont("Label.font");
        return base != null ? base.deriveFont(Font.BOLD, 18f) : new Font("SansSerif", Font.BOLD, 18);
    }
    
    public static Font getSubHeaderFont() {
        Font base = UIManager.getFont("Label.font");
        return base != null ? base.deriveFont(Font.BOLD, 14f) : new Font("SansSerif", Font.BOLD, 14);
    }
    
    public static Font getTitleFont() {
        Font base = UIManager.getFont("Label.font");
        return base != null ? base.deriveFont(Font.BOLD, 24f) : new Font("SansSerif", Font.BOLD, 24);
    }
    
    public static boolean isDarkMode() {
        try {
            Class<?> flatLafClass = Class.forName("com.formdev.flatlaf.FlatLaf");
            java.lang.reflect.Method method = flatLafClass.getMethod("isLafDark");
            Boolean result = (Boolean) method.invoke(null);
            return result != null && result;
        } catch (Exception e) {
            Color bg = UIManager.getColor("Panel.background");
            if (bg == null) return false;
            int y = (int) (0.2126 * bg.getRed() + 0.7152 * bg.getGreen() + 0.0722 * bg.getBlue());
            return y < 128;
        }
    }
    
    public static Color getForegroundColor() {
        return getTextColor();
    }
    
    public static Color getWarningColor() { return WARNING; }
    public static Color getSuccessColor() { return SUCCESS; }
    public static Color getErrorColor() { return DANGER; }
    public static Color getAccentColor() { return PRIMARY; }
    
    public static Color getSuccessBackground() {
        return new Color(SUCCESS.getRed(), SUCCESS.getGreen(), SUCCESS.getBlue(), 30);
    }
    public static Color getErrorBackground() {
        return new Color(DANGER.getRed(), DANGER.getGreen(), DANGER.getBlue(), 30);
    }
    public static Color getWarningBackground() {
        return new Color(WARNING.getRed(), WARNING.getGreen(), WARNING.getBlue(), 30);
    }
    public static Color getInfoBackground() {
        return new Color(INFO.getRed(), INFO.getGreen(), INFO.getBlue(), 30);
    }
    
    public static JButton createIconButton(String text, String tooltip) {
        JButton btn = new JButton(text);
        btn.setToolTipText(tooltip);
        btn.putClientProperty("JButton.buttonType", "roundRect");
        return btn;
    }
    
    public static JPanel createCardPanel(String title) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(getCardBackground());
        p.putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        if (title != null) {
            JLabel lbl = new JLabel(title);
            lbl.setFont(getSubHeaderFont());
            lbl.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            p.add(lbl, BorderLayout.NORTH);
        }
        return p;
    }
    
    public static void styleTextArea(JTextArea area, Color bg, Color fg) {
        area.setBackground(bg);
        area.setForeground(fg);
        area.setOpaque(true);
        area.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        area.putClientProperty(FlatClientProperties.STYLE, "arc: 8;");
    }
}
