package com.mediscan.util;

import com.mediscan.model.Medication;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Utility class for calculating medication costs.
 * 
 * Supports different time periods (daily, weekly, monthly, yearly)
 * and multiple currencies.
 */
public class MedicationCostUtil {

	private final String currencySymbol;

	public MedicationCostUtil() {
		this("₹"); // Default to Indian Rupee
	}

	public MedicationCostUtil(String currencySymbol) {
		this.currencySymbol = currencySymbol;
	}

	/**
	 * Calculates daily cost for a medication.
	 * 
	 * @param medication The medication
	 * @param doseTimesPerDay Number of times per day this medication is taken
	 * @return Daily cost
	 */
	public Double calculateDailyCost(Medication medication, int doseTimesPerDay) {
		if (medication.getPricePerUnit() == null || medication.getPricePerUnit() <= 0) {
			return 0.0;
		}
		return medication.getPricePerUnit() * doseTimesPerDay;
	}

	/**
	 * Calculates cost for a time period.
	 * 
	 * @param medication The medication
	 * @param doseTimesPerDay Number of times per day
	 * @param startDate Start of period
	 * @param endDate End of period
	 * @return Total cost for the period
	 */
	public Double calculateCostForPeriod(Medication medication, int doseTimesPerDay, 
	                                      LocalDate startDate, LocalDate endDate) {
		Double dailyCost = calculateDailyCost(medication, doseTimesPerDay);
		if (dailyCost == 0) return 0.0;
		
		// Calculate number of days in the period
		long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
		return dailyCost * days;
	}

	/**
	 * Calculates monthly cost for a medication.
	 * 
	 * @param medication The medication
	 * @param doseTimesPerDay Number of times per day
	 * @return Monthly cost (30 days)
	 */
	public Double calculateMonthlyCost(Medication medication, int doseTimesPerDay) {
		Double dailyCost = calculateDailyCost(medication, doseTimesPerDay);
		if (dailyCost == 0) return 0.0;
		return dailyCost * 30;
	}

	/**
	 * Calculates weekly cost for a medication.
	 * 
	 * @param medication The medication
	 * @param doseTimesPerDay Number of times per day
	 * @return Weekly cost (7 days)
	 */
	public Double calculateWeeklyCost(Medication medication, int doseTimesPerDay) {
		Double dailyCost = calculateDailyCost(medication, doseTimesPerDay);
		if (dailyCost == 0) return 0.0;
		return dailyCost * 7;
	}

	/**
	 * Formats a cost value with currency symbol.
	 * 
	 * @param cost The cost value
	 * @return Formatted string (e.g., "₹1,500.50")
	 */
	public String formatCost(Double cost) {
		if (cost == null || cost == 0) return currencySymbol + "0";
		
		// Format with commas for thousands
		String formatted = String.format("%,.2f", cost);
		return currencySymbol + formatted;
	}

	/**
	 * Formats cost with abbreviated time period.
	 */
	public String formatCostWithPeriod(Double cost, String period) {
		return formatCost(cost) + "/" + period;
	}

	/**
	 * Calculates total cost for all medications in a list.
	 * 
	 * @param medications List of medications
	 * @param doseTimesMap Map of medication ID -> number of times per day
	 * @param periodDays Number of days for cost calculation
	 * @return Total cost
	 */
	public Double calculateTotalCostForPeriod(List<Medication> medications, 
	                                           java.util.Map<Long, Integer> doseTimesMap, 
	                                           long periodDays) {
		double total = 0.0;
		
		for (Medication med : medications) {
			int doseTimes = doseTimesMap.getOrDefault(med.getId(), 1);
			Double dailyCost = calculateDailyCost(med, doseTimes);
			total += dailyCost * periodDays;
		}
		
		return total;
	}

	/**
	 * Creates a cost breakdown summary.
	 * 
	 * @param medications List of medications
	 * @param doseTimesMap Map of medication ID -> number of times per day
	 * @param periodDays Number of days
	 * @return HTML-formatted breakdown
	 */
	public String generateCostBreakdown(List<Medication> medications, 
	                                     java.util.Map<Long, Integer> doseTimesMap, 
	                                     long periodDays) {
		StringBuilder sb = new StringBuilder("<html><body style='margin: 0;'>");
		
		double total = 0.0;
		
		for (Medication med : medications) {
			int doseTimes = doseTimesMap.getOrDefault(med.getId(), 1);
			Double cost = calculateCostForPeriod(med, doseTimes, LocalDate.now(), 
			                                     LocalDate.now().plusDays(periodDays));
			
			if (cost > 0) {
				sb.append("<p style='margin: 4px 0;'>");
				sb.append("<b>").append(med.getName()).append(":</b> ");
				sb.append(formatCost(cost));
				sb.append("</p>");
				total += cost;
			}
		}
		
		sb.append("<hr style='margin: 8px 0; border: 0; border-top: 1px solid #ddd;'/>");
		sb.append("<p style='margin: 4px 0;'><b>Total: ").append(formatCost(total)).append("</b></p>");
		sb.append("</body></html>");
		
		return sb.toString();
	}
}
