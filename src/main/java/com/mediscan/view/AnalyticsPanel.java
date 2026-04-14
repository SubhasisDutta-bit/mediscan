
package com.mediscan.view;

import javax.swing.*;
import java.awt.*;

public class AnalyticsPanel extends JPanel {
    private static final long serialVersionUID = -8134304190255305766L;

	public AnalyticsPanel() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        add(new JLabel("Analytics – Placeholder (build me later)",
            SwingConstants.CENTER), BorderLayout.CENTER);
    }
}
