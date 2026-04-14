
package com.mediscan.view;

import javax.swing.*;
import java.awt.*;

public class RemindersPanel extends JPanel {
    public RemindersPanel() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        add(new JLabel("Reminders – Placeholder (build me later)",
            SwingConstants.CENTER), BorderLayout.CENTER);
    }
}
