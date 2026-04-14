package com.mediscan.util;

import java.util.*;

import com.mediscan.dao.DrugInteractionDAO;

/**
 * Utility class for drug safety checks including:
 * - Dangerous drug interaction detection
 * - Duplicate medication detection
 * 
 * This uses a hardcoded list of known dangerous interactions.
 * TODO: In the future, integrate with a drug interaction API or downloadable database.
 */
public class DrugSafetyUtil {

	/**
	 * Represents a drug interaction warning
	 */
	public static class DrugWarning {
		private final String message;
		private final Severity severity;

		public DrugWarning(String message, Severity severity) {
			this.message = message;
			this.severity = severity;
		}

		public String getMessage() {
			return message;
		}

		public Severity getSeverity() {
			return severity;
		}

		public enum Severity {
			ERROR,    // Critical - should block
			WARNING,  // Cautionary
			INFO      // Informational
		}
	}

    // Obsolete hardcoded map removed. Drug interaction logic is now driven by DrugInteractionDAO.

	/**
	 * Normalizes drug names for comparison (case-insensitive, trimmed)
	 * 
	 * @param drugName The drug name to normalize
	 * @return Normalized drug name
	 */
	public static String normalizeDrugName(String drugName) {
		if (drugName == null) return "";
		return drugName.trim().toLowerCase();
	}

    private static final DrugInteractionDAO interactionDAO = new DrugInteractionDAO();

    /**
     * Checks a list of medications for dangerous interactions.
     * 
     * @param medicationNames List of medication names to check
     * @return List of drug warnings (interactions and duplicates)
     */
    public static List<DrugWarning> checkMedications(List<String> medicationNames) {
        List<DrugWarning> warnings = new ArrayList<>();
        
        if (medicationNames == null || medicationNames.isEmpty()) {
            return warnings;
        }

        // Normalize all drug names
        List<String> normalized = medicationNames.stream()
            .map(DrugSafetyUtil::normalizeDrugName)
            .filter(s -> !s.isEmpty())
            .toList();

        // Check for duplicates
        Map<String, Integer> counts = new HashMap<>();
        for (String drug : normalized) {
            counts.put(drug, counts.getOrDefault(drug, 0) + 1);
        }
        
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > 1) {
                warnings.add(new DrugWarning(
                    "Duplicate " + entry.getKey() + " detected (appears " + entry.getValue() + " times)",
                    DrugWarning.Severity.WARNING
                ));
            }
        }

        // Check for interactions
        for (int i = 0; i < normalized.size(); i++) {
            for (int j = i + 1; j < normalized.size(); j++) {
                String drug1 = normalized.get(i);
                String drug2 = normalized.get(j);
                
                List<DrugWarning> interactions = checkInteraction(drug1, drug2);
                warnings.addAll(interactions);
            }
        }

        return warnings;
    }

    /**
     * Checks for interactions between two specific drugs.
     * 
     * @param drug1 First drug name
     * @param drug2 Second drug name
     * @return List of warnings (empty if none)
     */
    public static List<DrugWarning> checkInteraction(String drug1, String drug2) {
        List<DrugWarning> warnings = new ArrayList<>();
        
        // Delegate to the DAO which queries the drug_interaction table bi-directionally
        com.mediscan.model.DrugInteraction interaction = interactionDAO.checkInteraction(drug1, drug2);
        
        if (interaction != null) {
            DrugWarning.Severity sev = DrugWarning.Severity.WARNING;
            if ("High".equalsIgnoreCase(interaction.getSeverity())) {
                sev = DrugWarning.Severity.ERROR;
            } else if ("Moderate".equalsIgnoreCase(interaction.getSeverity())) {
                sev = DrugWarning.Severity.WARNING;
            } else if ("Low".equalsIgnoreCase(interaction.getSeverity())) {
                sev = DrugWarning.Severity.INFO;
            }
            
            String msg = capitalize(interaction.getDrugA()) + " + " + capitalize(interaction.getDrugB()) + 
                         ": " + interaction.getDescription() + " (" + interaction.getRecommendation() + ")";
            warnings.add(new DrugWarning(msg, sev));
        }
        
        return warnings;
    }

	/**
	 * Capitalizes the first letter of a drug name.
	 */
	private static String capitalize(String str) {
		if (str == null || str.isEmpty()) return str;
		return str.substring(0, 1).toUpperCase() + str.substring(1).toLowerCase();
	}

	/**
	 * Formats a list of warnings into a readable string.
	 * 
	 * @param warnings List of warnings
	 * @return HTML-formatted string of warnings
	 */
	public static String formatWarningsAsHTML(List<DrugWarning> warnings) {
		if (warnings.isEmpty()) {
			return "<html>No warnings detected.</html>";
		}

		StringBuilder sb = new StringBuilder("<html>");
		sb.append("<ul style='margin: 0; padding-left: 20px;'>");
		
		for (DrugWarning w : warnings) {
			sb.append("<li>");
			
			// Color-code by severity
			String color;
			switch (w.getSeverity()) {
				case ERROR:
					color = "#d32f2f";    // Red
					break;
				case WARNING:
					color = "#f57c00";   // Orange
					break;
				case INFO:
				default:
					color = "#1976d2";      // Blue
					break;
			}
			
			sb.append("<span style='color: ").append(color).append(";'>");
			sb.append(escapeHtml(w.getMessage()));
			sb.append("</span>");
			sb.append("</li>");
		}
		
		sb.append("</ul></html>");
		return sb.toString();
	}

	private static String escapeHtml(String str) {
		if (str == null) return "";
		return str.replace("&", "&amp;")
		           .replace("<", "&lt;")
		           .replace(">", "&gt;")
		           .replace("\"", "&quot;")
		           .replace("'", "&#039;");
	}

	/**
	 * Entry point for future integration with external drug interaction APIs.
	 * TODO: Implement API integration when full drug database is available.
	 */
	public static void checkWithExternalAPI(String drugName, String apiKey) {
		// Placeholder for future API integration
		// Example: FDA Drug Interaction API, DrugBank, etc.
		throw new UnsupportedOperationException("External API integration not yet implemented");
	}
}
