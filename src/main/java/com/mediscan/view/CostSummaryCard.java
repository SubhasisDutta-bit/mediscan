package com.mediscan.view;

import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.model.Medication;
import com.mediscan.util.MedicationCostUtil;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Card displaying medication cost summary and breakdown.
 */
public class CostSummaryCard extends JPanel {
	
	private final MedicationDAO medDao = new MedicationDAO();
	private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
	private final MedicationCostUtil costUtil = new MedicationCostUtil();
	private final long memberId;
	
	public CostSummaryCard(long memberId) {
		this.memberId = memberId;
		buildUI();
		reload();
	}
	
	public void reload() {
		List<Medication> meds = medDao.listByMember(memberId);
		
		// Filter to active medications only
		List<Medication> activeMeds = new java.util.ArrayList<>();
		java.time.LocalDate today = java.time.LocalDate.now();
		
		Map<Long, Integer> doseTimesMap = new HashMap<>();
		
		for (Medication m : meds) {
			if (m.getStartDate() != null && !m.getStartDate().isAfter(today)) {
				if (m.getEndDate() == null || m.getEndDate().isAfter(today) || m.getEndDate().equals(today)) {
					activeMeds.add(m);
					
					// Count dose times per day
					int doseCount = 0;
					if (!m.isPrn()) {
						try {
							doseCount = doseDao.listTimes(m.getId()).size();
						} catch (Exception ignore) {
							doseCount = 0;
						}
					}
					doseTimesMap.put(m.getId(), doseCount);
				}
			}
		}
		
		updateContent(activeMeds, doseTimesMap);
	}
	
	private void buildUI() {
		setLayout(new BorderLayout());
		setPreferredSize(new Dimension(400, 250));
		
		Border border = BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(1, 1, 1, 1, new Color(230, 230, 230)),
			BorderFactory.createEmptyBorder(12, 12, 12, 12));
		setBorder(BorderFactory.createTitledBorder(border, "Medication Costs"));
		
		putClientProperty("JComponent.roundRect", true);
		putClientProperty("FlatLaf.style", "arc:16;");
	}
	
	private void updateContent(List<Medication> activeMeds, Map<Long, Integer> doseTimesMap) {
		removeAll();
		
		if (activeMeds.isEmpty()) {
			JLabel noMedsLbl = new JLabel("<html><center><b>No active medications</b><br>" +
				"<small>Add medications to track costs</small></center></html>",
				SwingConstants.CENTER);
			noMedsLbl.setForeground(new Color(100, 100, 100));
			add(noMedsLbl, BorderLayout.CENTER);
		} else {
			// Calculate totals
			Double monthlyTotal = 0.0;
			int medsWithPrice = 0;
			
			for (Medication med : activeMeds) {
				int doseTimes = doseTimesMap.getOrDefault(med.getId(), 1);
				Double monthlyCost = costUtil.calculateMonthlyCost(med, doseTimes);
				
				if (monthlyCost > 0) {
					medsWithPrice++;
					monthlyTotal += monthlyCost;
				}
			}
			
			if (medsWithPrice == 0) {
				JLabel noPriceLbl = new JLabel("<html><center><b>No pricing information available</b><br>" +
					"<small>Add prices when entering medications</small></center></html>",
					SwingConstants.CENTER);
				noPriceLbl.setForeground(new Color(100, 100, 100));
				add(noPriceLbl, BorderLayout.CENTER);
			} else {
				// Display summary
				StringBuilder content = new StringBuilder("<html><body style='margin: 0;'>");
				
				// Total cost
				content.append("<p style='margin: 4px 0; text-align: center;'>");
				content.append("<b style='font-size: 16pt;'>").append(costUtil.formatCost(monthlyTotal)).append("</b>");
				content.append("<br><small>/ month</small>");
				content.append("</p>");
				
				content.append("<hr style='margin: 8px 0; border: 0; border-top: 1px solid #ddd;'/>");
				
				// Breakdown
				content.append("<p style='margin: 4px 0; font-size: 10pt;'>");
				content.append("<b>This month (").append(activeMeds.size()).append(" medications):</b>");
				content.append("</p>");
				
				// Add per-medication breakdown
				for (Medication med : activeMeds) {
					int doseTimes = doseTimesMap.getOrDefault(med.getId(), 1);
					Double monthlyCost = costUtil.calculateMonthlyCost(med, doseTimes);
					
					if (monthlyCost > 0) {
						content.append("<p style='margin: 2px 0; font-size: 9pt;'>");
						content.append(med.getName()).append(": ").append(costUtil.formatCost(monthlyCost));
						content.append("</p>");
					}
				}
				
				content.append("</body></html>");
				
				JLabel contentLbl = new JLabel(content.toString());
				contentLbl.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
				add(contentLbl, BorderLayout.CENTER);
			}
		}
		
		revalidate();
		repaint();
	}
}


