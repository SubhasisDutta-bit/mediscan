package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.RoundRectangle2D;
import java.awt.Window;

public class ToastNotification extends JWindow {
    private static final int DISPLAY_TIME_MS = 3000;
    private static final int ANIMATION_DELAY_MS = 20;
    private static final float FADE_DELTA = 0.05f;

    private float opacity = 0.0f;
    private Timer fadeInTimer;
    private Timer fadeOutTimer;

    public enum Type {
        SUCCESS(AppTheme.SUCCESS),
        ERROR(AppTheme.DANGER),
        INFO(AppTheme.INFO),
        WARNING(AppTheme.WARNING);

        private final Color color;

        Type(Color color) {
            this.color = color;
        }

        public Color getColor() {
            return color;
        }
    }

    private ToastNotification(Window parent, String message, Type type) {
        super(parent);
        
        JPanel pnl = new JPanel(new BorderLayout(10, 10));
        pnl.setBackground(type.getColor());
        pnl.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JLabel lblMsg = new JLabel(message);
        lblMsg.setForeground(Color.WHITE);
        lblMsg.setFont(new Font("SansSerif", Font.BOLD, 14));
        pnl.add(lblMsg, BorderLayout.CENTER);

        add(pnl);
        pack();

        // Position at bottom center of the parent window
        if (parent != null && parent.isVisible()) {
            int x = parent.getX() + (parent.getWidth() - getWidth()) / 2;
            int y = parent.getY() + parent.getHeight() - getHeight() - 50;
            setLocation(x, y);
        } else {
            Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
            setLocation((screen.width - getWidth()) / 2, screen.height - getHeight() - 100);
        }

        setShape(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
        setAlwaysOnTop(true);
        setOpacity(0.0f);

        setupTimers();
    }

    private void setupTimers() {
        fadeInTimer = new Timer(ANIMATION_DELAY_MS, e -> {
            opacity += FADE_DELTA;
            if (opacity >= 1.0f) {
                opacity = 1.0f;
                fadeInTimer.stop();
                Timer displayTimer = new Timer(DISPLAY_TIME_MS, evt -> fadeOutTimer.start());
                displayTimer.setRepeats(false);
                displayTimer.start();
            }
            setOpacity(opacity);
        });

        fadeOutTimer = new Timer(ANIMATION_DELAY_MS, e -> {
            opacity -= FADE_DELTA;
            if (opacity <= 0.0f) {
                opacity = 0.0f;
                fadeOutTimer.stop();
                dispose();
            }
            setOpacity(opacity);
        });
    }

    public void showToast() {
        setVisible(true);
        fadeInTimer.start();
    }

    public static void show(Window parent, String message, Type type) {
        SwingUtilities.invokeLater(() -> {
            ToastNotification toast = new ToastNotification(parent, message, type);
            toast.showToast();
        });
    }
}
