package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Standalone Drug Safety panel for navigation. Provides a search field
 * to look up drug safety information via the OpenFDA API.
 */
public class DrugSafetyPanel extends JPanel {

	private final JTextField searchField = new JTextField(25);

	public DrugSafetyPanel() {
		setLayout(new BorderLayout(12, 12));
		setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

		// Header
		JLabel header = new JLabel("💊 Drug Safety Search");
		header.setFont(header.getFont().deriveFont(Font.BOLD, 20f));
		header.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
		add(header, BorderLayout.NORTH);

		// Search card
		JPanel card = new JPanel(new BorderLayout(12, 12));
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(AppTheme.getBorderColor(), 1, true),
			BorderFactory.createEmptyBorder(20, 20, 20, 20)
		));
		card.setBackground(AppTheme.getCardBackground());
		card.putClientProperty("JComponent.roundRect", true);
		card.putClientProperty("FlatLaf.style", "arc:16;");

		JLabel instructions = new JLabel(
			"<html><p style='font-size:12px;'>Enter a drug or medicine name below to look up its safety warnings,"
			+ " contraindications, adverse reactions, and precautions from the FDA database.</p></html>"
		);
		instructions.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
		card.add(instructions, BorderLayout.NORTH);

		// Search bar
		JPanel searchBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		searchBar.setOpaque(false);
		searchField.setPreferredSize(new Dimension(300, 32));
		searchField.putClientProperty("JTextField.placeholderText", "e.g. Paracetamol, Metformin, Aspirin...");
		searchField.addActionListener(e -> performSearch());

		JButton searchBtn = new JButton("Search FDA Database");
		searchBtn.putClientProperty("JButton.buttonType", "roundRect");
		searchBtn.addActionListener(e -> performSearch());

		searchBar.add(new JLabel("Drug Name:"));
		searchBar.add(searchField);
		searchBar.add(searchBtn);
		card.add(searchBar, BorderLayout.CENTER);

		// Info label
		JLabel info = new JLabel(
			"<html><small>Data provided by <b>OpenFDA</b> public API. No authentication required.</small></html>",
			SwingConstants.LEFT
		);
		info.setForeground(AppTheme.getSecondaryTextColor());
		info.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
		card.add(info, BorderLayout.SOUTH);

		add(card, BorderLayout.CENTER);
	}

	private void performSearch() {
		String drugName = searchField.getText().trim();
		if (drugName.isEmpty()) {
			JOptionPane.showMessageDialog(this,
				"Please enter a drug name to search.",
				"No Drug Name", JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		SwingUtilities.invokeLater(() -> {
			DrugSafetySearchFrame frame = new DrugSafetySearchFrame(drugName);
			frame.setVisible(true);
		});
	}
}
