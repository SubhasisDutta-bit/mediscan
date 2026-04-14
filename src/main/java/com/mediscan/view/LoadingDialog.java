package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

public class LoadingDialog extends JDialog {

	public LoadingDialog(Frame parent) {
		super(parent, "Loading", false);
		setUndecorated(true);
		
		JPanel pnl = new JPanel(new BorderLayout(15, 15));
		pnl.setBackground(AppTheme.getCardBackground());
		pnl.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 25));

		JLabel label = new JLabel("Loading MediScan...", SwingConstants.CENTER);
		label.setFont(AppTheme.getSubHeaderFont());
		label.setForeground(AppTheme.PRIMARY);

		JProgressBar bar = new JProgressBar();
		bar.setIndeterminate(true);
		bar.setPreferredSize(new Dimension(200, 4));

		pnl.add(label, BorderLayout.NORTH);
		pnl.add(bar, BorderLayout.CENTER);

		add(pnl);
		pack();
		setShape(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 12, 12));
		setLocationRelativeTo(parent);
		setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
	}
}