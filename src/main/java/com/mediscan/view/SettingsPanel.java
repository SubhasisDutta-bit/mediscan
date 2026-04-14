package com.mediscan.view;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.mediscan.view.ThemeService.Theme;

/**
 * Settings panel with a Light/Dark theme toggle.
 * - Applies immediately and persists via ThemeService (Preferences).
 * - Safe constructors: with or without Principal (ignored for now).
 */
public class SettingsPanel extends JPanel {

    private static final long serialVersionUID = 9198229277727795251L;

    private final Object principal;

    // UI
    private final JComboBox<String> cbTheme =
            new JComboBox<>(new String[] { "Light", "Dark" });

    public SettingsPanel() {
        this(null);
    }

    public SettingsPanel(Object principal) {
        this.principal = principal;
        buildUI();
        loadValues();
        wireEvents();
    }

    /* ---------------- UI ---------------- */

    private void buildUI() {
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(16,16,16,16));

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(8,8,8,8);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1.0;

        // Section title
        JLabel lblAppearance = new JLabel("Appearance");
        lblAppearance.setFont(lblAppearance.getFont().deriveFont(Font.BOLD, 14f));
        add(lblAppearance, pos(g, 0, 0, 2));

        // Theme row
        g.weightx = 0;
        add(new JLabel("Theme"), pos(g, 0, 1, 1));
        g.weightx = 1;
        cbTheme.setPreferredSize(new Dimension(220, cbTheme.getPreferredSize().height));
        add(cbTheme, pos(g, 1, 1, 1));

        // Spacer/expander
        GridBagConstraints filler = pos(new GridBagConstraints(), 0, 99, 2);
        filler.weightx = 1; filler.weighty = 1; filler.fill = GridBagConstraints.BOTH;
        add(Box.createGlue(), filler);
    }

    private void loadValues() {
        Theme current = ThemeService.current();
        cbTheme.setSelectedItem(current == Theme.DARK ? "Dark" : "Light");
    }

    private void wireEvents() {
        cbTheme.addActionListener(e -> {
            String sel = String.valueOf(cbTheme.getSelectedItem());
            boolean dark = "Dark".equalsIgnoreCase(sel);
            ThemeService.apply(dark ? Theme.DARK : Theme.LIGHT);
        });
    }

    /* --------------- helpers --------------- */

    private static GridBagConstraints pos(GridBagConstraints base, int x, int y, int w) {
        GridBagConstraints c = (GridBagConstraints) base.clone();
        c.gridx = x; c.gridy = y; c.gridwidth = w;
        return c;
    }
}
