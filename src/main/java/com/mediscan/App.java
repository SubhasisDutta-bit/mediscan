package com.mediscan;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.mediscan.util.DatabaseMigrationUtil;
import com.mediscan.view.LoginFrame;
import com.mediscan.view.ThemeService;

public class App {
	public static void main(String[] args) {
		// Run database migrations on startup
		DatabaseMigrationUtil.runMigrations();
		
		ThemeService.initAtStartup();
		
		// Global FlatLaf tuning
		UIManager.put("TabbedPane.showTabSeparators", true);
		UIManager.put("TabbedPane.tabSeparatorsFullHeight", true);
		UIManager.put("Button.arc", 10);
		UIManager.put("Component.arc", 10);
		UIManager.put("ProgressBar.arc", 10);
		UIManager.put("TextComponent.arc", 10);
		UIManager.put("ScrollBar.thumbArc", 999);
		UIManager.put("ScrollBar.thumbInsets", new java.awt.Insets(2, 2, 2, 2));

        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
	}
}
