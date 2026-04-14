package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.Border;

import com.mediscan.dao.MedicationDAO;
import com.mediscan.model.Medication;
import com.mediscan.util.DrugSafetyUtil;
import com.mediscan.util.DrugSafetyUtil.DrugWarning;

/**
 * Card displaying drug safety warnings and interactions for active medications.
 */
public class DrugSafetySummaryCard extends JPanel {
	
	private final MedicationDAO medDao = new MedicationDAO();
	private final long memberId;
	
	public DrugSafetySummaryCard(long memberId) {
		this.memberId = memberId;
		buildUI();
		reload();
	}
	
	private SwingWorker<Void, Void> currentLoader;
	
	public void reload() {
		// Cancel any existing loader
		if (currentLoader != null && !currentLoader.isDone()) {
			currentLoader.cancel(true);
		}
		
		currentLoader = new SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() throws Exception {
				if (isCancelled()) return null;
				
				List<Medication> meds = medDao.listByMember(memberId);
				
				// Filter to active medications only
				java.util.List<String> activeMedNames = new java.util.ArrayList<>();
				java.time.LocalDate today = java.time.LocalDate.now();
				
				for (Medication m : meds) {
					if (isCancelled()) return null;
					
					if (m.getStartDate() != null && !m.getStartDate().isAfter(today)) {
						if (m.getEndDate() == null || m.getEndDate().isAfter(today) || m.getEndDate().equals(today)) {
							activeMedNames.add(m.getName());
						}
					}
				}
				
				// Check for safety issues (this may be slow, so run in background)
				List<DrugWarning> warnings = DrugSafetyUtil.checkMedications(activeMedNames);
				
				// Store results for UI update
				warningData = warnings;
				return null;
			}
			
			@Override
			protected void done() {
				if (isCancelled()) return;
				
				try {
					get(); // Check for exceptions
					
					// Update UI on EDT
					if (warningData != null) {
						updateContent(warningData);
					}
				} catch (Exception e) {
					System.err.println("Error reloading drug safety data: " + e.getMessage());
				}
			}
		};
		
		currentLoader.execute();
	}
	
	private java.util.List<DrugWarning> warningData;
	
	private JTextField searchField;
	private JPanel contentPanel;
	
	private void buildUI() {
		setLayout(new BorderLayout());
		setPreferredSize(new Dimension(400, 300));
		
		Border border = BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(1, 1, 1, 1, new Color(230, 230, 230)),
			BorderFactory.createEmptyBorder(12, 12, 12, 12));
		setBorder(BorderFactory.createTitledBorder(border, "Drug Safety Warnings"));
		
		putClientProperty("JComponent.roundRect", true);
		putClientProperty("FlatLaf.style", "arc:16;");
		
		// Search panel at the top
		JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
		searchPanel.setOpaque(false);
		searchPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
		
		searchField = new JTextField(15);
		searchField.setToolTipText("Enter drug name to search for safety warnings");
		searchField.setPreferredSize(new Dimension(150, 25));
		
		JButton searchButton = new JButton("Search");
		searchButton.setPreferredSize(new Dimension(80, 25));
		searchButton.addActionListener(e -> performSearch());
		
		// Allow Enter key to trigger search
		searchField.addActionListener(e -> performSearch());
		
		searchPanel.add(new JLabel("Search:"));
		searchPanel.add(searchField);
		searchPanel.add(searchButton);
		
		add(searchPanel, BorderLayout.NORTH);
		
		// Content panel for warnings
		contentPanel = new JPanel(new BorderLayout());
		contentPanel.setOpaque(false);
		add(contentPanel, BorderLayout.CENTER);
	}
	
	/**
	 * Performs drug safety search using DrugBank API.
	 * Opens an independent JFrame with search results.
	 */
	private void performSearch() {
		String drugName = searchField.getText().trim();
		if (drugName.isEmpty()) {
			JOptionPane.showMessageDialog(
				this,
				"Please enter a drug name to search.",
				"No Drug Name",
				JOptionPane.INFORMATION_MESSAGE
			);
			return;
		}
		
		// Open Drug Safety Search Frame (isolated, independent)
		SwingUtilities.invokeLater(() -> {
			DrugSafetySearchFrame frame = new DrugSafetySearchFrame(drugName);
			frame.setVisible(true);
		});
	}
	
	private void updateContent(List<DrugWarning> warnings) {
		// Clear only the content panel, not the entire card (preserves search bar)
		contentPanel.removeAll();
		
		if (warnings.isEmpty()) {
			JLabel noIssuesLbl = new JLabel("<html><center><b>No safety issues detected</b><br>" +
				"<small>All medications are safe to use together</small></center></html>",
				SwingConstants.CENTER);
			noIssuesLbl.setForeground(new Color(27, 94, 32));
			contentPanel.add(noIssuesLbl, BorderLayout.CENTER);
		} else {
			JLabel warningsLbl = new JLabel(DrugSafetyUtil.formatWarningsAsHTML(warnings));
			warningsLbl.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
			contentPanel.add(warningsLbl, BorderLayout.CENTER);
			
			// Set background color based on severity
			boolean hasErrors = false;
			for (DrugWarning w : warnings) {
				if (w.getSeverity() == DrugWarning.Severity.ERROR) {
					hasErrors = true;
					break;
				}
			}
			
			Color bgColor = hasErrors ? new Color(255, 235, 238) : new Color(255, 249, 196);
			setBackground(bgColor);
		}
		
		revalidate();
		repaint();
	}
}


