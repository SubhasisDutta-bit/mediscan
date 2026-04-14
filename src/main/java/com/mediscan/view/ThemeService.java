package com.mediscan.view;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.util.prefs.Preferences;

public final class ThemeService {
    public enum Theme { LIGHT, DARK }

    private static final Preferences PREFS =
            Preferences.userNodeForPackage(ThemeService.class);
    private static final String KEY = "theme"; // "LIGHT" / "DARK"

    private ThemeService() {}

    /** Read saved theme (defaults to LIGHT). */
    public static Theme current() {
        String v = PREFS.get(KEY, "LIGHT");
        try { return Theme.valueOf(v); } catch (Exception e) { return Theme.LIGHT; }
    }

    /** Apply theme immediately and persist it. Safe to call from EDT or not. */
    public static void apply(Theme theme) {
        if (theme == null) theme = Theme.LIGHT;

        // Set Look & Feel
        try {
            switch (theme) {
                case DARK -> FlatDarkLaf.setup();
                default   -> FlatLightLaf.setup();
            }
            // Optional polish
            UIManager.put("Component.arc", 14);
            UIManager.put("Button.arc", 16);
            UIManager.put("TextComponent.arc", 12);
            UIManager.put("Component.focusWidth", 1);

            // Refresh all open windows
            for (java.awt.Window w : java.awt.Window.getWindows()) {
                SwingUtilities.updateComponentTreeUI(w);
            }
        } catch (Exception ignored) {}

        PREFS.put(KEY, theme.name());
    }

    /** Call once at startup (before showing any UI). */
    public static void initAtStartup() {
        // Smooth text (optional)
        System.setProperty("awt.useSystemAAFontSettings","on");
        System.setProperty("swing.aatext","true");
        apply(current());
    }
}
