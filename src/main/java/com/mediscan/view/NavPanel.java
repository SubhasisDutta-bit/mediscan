package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

public class NavPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final Consumer<String> onSelect;
    private final ButtonGroup group = new ButtonGroup();
    
    // Explicitly defining routes here
    private final String[] routes = { 
        "Dashboard", "Prescriptions", "Health Issues",
        "Medication Plan", "Today's Schedule", "Health Profile", 
        "BMI Tracking", "Drug Safety", "Settings", "Members" 
    };

    public NavPanel(Consumer<String> onSelect) {
        this.onSelect = onSelect;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(AppTheme.getCardBackground());
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 0, 1, UIManager.getColor("Component.borderColor")),
            BorderFactory.createEmptyBorder(20, 10, 20, 10)
        ));

        for (String route : routes) {
            JToggleButton btn = createNavButton(route);
            if (route.equals("Dashboard")) {
                btn.setSelected(true);
            }
            group.add(btn);
            add(btn);
            add(Box.createVerticalStrut(4));
        }

        add(Box.createVerticalGlue());
    }

    private JToggleButton createNavButton(String text) {
        JToggleButton btn = new JToggleButton(text);
        btn.setFont(AppTheme.getSubHeaderFont());
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45));
        
        // Use FlatLaf button styles
        btn.putClientProperty("JButton.buttonType", "borderless");
        btn.putClientProperty("JToggleButton.isDropElement", true); // styling trick for selection background
        
        btn.addActionListener(e -> {
            if (onSelect != null) {
                onSelect.accept(text);
            }
        });
        
        return btn;
    }

    public void selectRoute(String item) {
        for (Component c : getComponents()) {
            if (c instanceof JToggleButton btn) {
                if (btn.getText().equals(item)) {
                    btn.setSelected(true);
                    if (onSelect != null) onSelect.accept(item);
                    return;
                }
            }
        }
    }
}
