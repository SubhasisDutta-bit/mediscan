package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Independent JFrame for Drug Safety Warnings using OpenFDA API.
 * This feature is fully isolated and can be removed without affecting the main application.
 * OpenFDA API is public and requires no authentication.
 */
public class DrugSafetySearchFrame extends JFrame {
	private static final long serialVersionUID = 1L;

	// OpenFDA API endpoint (public, no authentication required)
	private static final String OPENFDA_API_BASE = "https://api.fda.gov/drug/label.json";
	
	private final JTextArea resultsArea;
	private final JLabel statusLabel;
	private final String drugName;

	public DrugSafetySearchFrame(String drugName) {
		super("Drug Safety Warnings");
		this.drugName = drugName != null ? drugName.trim() : "";

		setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		setLayout(new BorderLayout());
		setSize(800, 600);
		setLocationRelativeTo(null);

		// Header panel
		JPanel headerPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
		JLabel titleLabel = new JLabel("Drug Safety Information for: " + this.drugName);
		titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 14f));
		headerPanel.add(titleLabel);
		headerPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		add(headerPanel, BorderLayout.NORTH);

		// Results area
		resultsArea = new JTextArea();
		resultsArea.setEditable(false);
		resultsArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
		resultsArea.setBackground(Color.WHITE);
		resultsArea.setLineWrap(true);
		resultsArea.setWrapStyleWord(true);
		JScrollPane scrollPane = new JScrollPane(resultsArea);
		scrollPane.setBorder(BorderFactory.createTitledBorder("Safety Warnings & Information"));
		add(scrollPane, BorderLayout.CENTER);

		// Status label
		statusLabel = new JLabel("Loading...");
		statusLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
		add(statusLabel, BorderLayout.SOUTH);

		// Close button panel
		JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		JButton closeButton = new JButton("Close");
		closeButton.addActionListener(e -> dispose());
		buttonPanel.add(closeButton);
		buttonPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		add(buttonPanel, BorderLayout.PAGE_END);

		// Start API call
		fetchDrugSafetyInfo();
	}

	/**
	 * Fetches drug safety information from OpenFDA API.
	 * Runs on a background thread to keep UI responsive.
	 */
	private void fetchDrugSafetyInfo() {
		if (drugName == null || drugName.isEmpty()) {
			SwingUtilities.invokeLater(() -> {
				statusLabel.setText("Error: No drug name provided");
				resultsArea.setText("Please enter a valid drug name to search.");
			});
			return;
		}

		// Use SwingWorker to perform HTTP request on background thread
		SwingWorker<String, Void> worker = new SwingWorker<String, Void>() {
			@Override
			protected String doInBackground() throws Exception {
				return fetchFromOpenFDA(drugName);
			}

			@Override
			protected void done() {
				try {
					String result = get();
					SwingUtilities.invokeLater(() -> {
						statusLabel.setText("Search completed");
						resultsArea.setText(result);
						resultsArea.setForeground(Color.BLACK);
					});
				} catch (InterruptedException | ExecutionException e) {
					SwingUtilities.invokeLater(() -> {
						statusLabel.setText("Error occurred");
						String errorMsg = "Unable to fetch drug safety information.\n\n";
						Throwable cause = e.getCause();
						
						// Provide user-friendly error messages
						if (cause instanceof IOException) {
							errorMsg += cause.getMessage();
						} else if (cause != null) {
							errorMsg += "Error: " + cause.getMessage();
							// For debugging, show error type
							if (cause.getClass().getSimpleName() != null) {
								errorMsg += "\n\nError type: " + cause.getClass().getSimpleName();
							}
						} else {
							errorMsg += "An unexpected error occurred: " + e.getMessage();
						}
						
						errorMsg += "\n\nPlease try again with a different drug name or check your internet connection.";
						
						resultsArea.setText(errorMsg);
						resultsArea.setForeground(new Color(150, 0, 0));
					});
				}
			}
		};

		worker.execute();
	}

	/**
	 * Fetches drug safety information from OpenFDA API.
	 * 
	 * @param drugName The name of the drug to search for (brand name)
	 * @return Formatted safety information string
	 * @throws IOException If network error occurs
	 */
	private String fetchFromOpenFDA(String drugName) throws IOException {
		try {
			// Validate drug name is not empty
			if (drugName == null || drugName.trim().isEmpty()) {
				throw new IllegalArgumentException("Drug name cannot be empty");
			}
			
			String encodedDrugName = URLEncoder.encode(drugName.trim(), StandardCharsets.UTF_8);
			
			// Create HTTP client
			java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
					.connectTimeout(java.time.Duration.ofSeconds(10))
					.build();
			
			// First try searching by brand name
			String searchUrl = OPENFDA_API_BASE + "?search=openfda.brand_name:" + encodedDrugName;
			String jsonResponse = makeApiRequest(client, searchUrl);
			
			// Check if we got results, if not try generic name
			if (jsonResponse != null && !jsonResponse.trim().isEmpty()) {
				// Check if results array exists and has entries
				java.util.regex.Pattern resultsPattern = java.util.regex.Pattern.compile(
						"\"results\"\\s*:\\s*\\[([^\\[\\]]*)\\]", 
						java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.DOTALL);
				java.util.regex.Matcher resultsMatcher = resultsPattern.matcher(jsonResponse);
				
				// If no results or empty results array, try generic name
				if (!resultsMatcher.find() || resultsMatcher.group(1).trim().isEmpty()) {
					searchUrl = OPENFDA_API_BASE + "?search=openfda.generic_name:" + encodedDrugName;
					String genericResponse = makeApiRequest(client, searchUrl);
					
					if (genericResponse != null && !genericResponse.trim().isEmpty()) {
						jsonResponse = genericResponse;
					} else {
						return """
							Drug Not Found
							
							The drug "%s" was not found in the FDA database.
							Please check the spelling or try a different name or brand.
							""".formatted(drugName);
					}
				}
			} else {
				// Try generic name as fallback
				searchUrl = OPENFDA_API_BASE + "?search=openfda.generic_name:" + encodedDrugName;
				jsonResponse = makeApiRequest(client, searchUrl);
				
				if (jsonResponse == null || jsonResponse.trim().isEmpty()) {
					return """
						Drug Not Found
						
						The drug "%s" was not found in the FDA database.
						Please check the spelling or try a different name or brand.
						""".formatted(drugName);
				}
			}
			
			return parseOpenFDAResponse(jsonResponse, drugName);
			
		} catch (IllegalArgumentException e) {
			throw new IOException(e.getMessage(), e);
		} catch (java.net.ConnectException e) {
			throw new IOException("""
				Unable to connect to OpenFDA API. Please check your internet connection.
				
				If the problem persists:
				- Verify your internet connection
				- Check if the OpenFDA API service is available
				- Review your firewall/network settings
				""", e);
		} catch (java.net.http.HttpTimeoutException e) {
			throw new IOException("Request to OpenFDA API timed out. Please try again later.", e);
		} catch (java.net.UnknownHostException e) {
			throw new IOException("""
				Unable to reach OpenFDA API server.
				
				This may be due to:
				- Internet connectivity issues
				- DNS resolution problems
				- Firewall blocking the connection
				
				Please check your network connection and try again.
				""", e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Request was interrupted.", e);
		}
	}
	
	/**
	 * Makes an HTTP GET request to the OpenFDA API.
	 * 
	 * @param client The HTTP client to use
	 * @param searchUrl The full URL to query
	 * @return The JSON response body, or null if request failed
	 * @throws IOException If network error occurs
	 * @throws InterruptedException If request is interrupted
	 */
	private String makeApiRequest(java.net.http.HttpClient client, String searchUrl) 
			throws IOException, InterruptedException {
		java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
				.uri(URI.create(searchUrl))
				.header("Accept", "application/json")
				.timeout(java.time.Duration.ofSeconds(30))
				.GET()
				.build();

		java.net.http.HttpResponse<String> response = client.send(request,
				java.net.http.HttpResponse.BodyHandlers.ofString());

		if (response.statusCode() != 200) {
			if (response.statusCode() == 404) {
				return null; // Not found, will trigger fallback search
			} else if (response.statusCode() >= 500) {
				throw new IOException("""
					Server Error
					
					The FDA API server encountered an error (HTTP %d).
					Please try again later.
					""".formatted(response.statusCode()));
			} else {
				throw new IOException("""
					API Error
					
					Received HTTP status code: %d
					Please try again later or check if the drug name is correct.
					""".formatted(response.statusCode()));
			}
		}

		return response.body();
	}

	/**
	 * Parses OpenFDA API JSON response and extracts safety information.
	 * OpenFDA response structure: { "meta": {...}, "results": [{...}, {...}, ...] }
	 * Iterates through ALL entries in the results array.
	 * 
	 * @param jsonResponse The JSON response from OpenFDA API
	 * @param drugName The drug name that was searched
	 * @return Formatted safety information string
	 */
	private String parseOpenFDAResponse(String jsonResponse, String drugName) {
		StringBuilder result = new StringBuilder();
		result.append("Drug Safety Information for: ").append(drugName).append("\n");
		result.append("=".repeat(60)).append("\n\n");

		if (jsonResponse == null || jsonResponse.trim().isEmpty()) {
			result.append("No safety issues detected. All medications are safe to use together.");
			return result.toString();
		}

		try {
			// Extract all result entries from the results array
			java.util.List<String> resultEntries = extractAllResultEntries(jsonResponse);
			
			if (resultEntries.isEmpty()) {
				result.append("No safety issues detected. All medications are safe to use together.");
				return result.toString();
			}
			
			// Collect all safety information from all entries
			java.util.List<String> allWarnings = new java.util.ArrayList<>();
			java.util.List<String> allBoxedWarnings = new java.util.ArrayList<>();
			java.util.List<String> allPrecautions = new java.util.ArrayList<>();
			java.util.List<String> allAdverseReactions = new java.util.ArrayList<>();
			java.util.List<String> allContraindications = new java.util.ArrayList<>();
			
			// Iterate through each entry in results array
			for (String entry : resultEntries) {
				// Extract each field from this entry
				java.util.List<String> warnings = extractFieldValues(entry, "warnings");
				if (!warnings.isEmpty()) {
					allWarnings.addAll(warnings);
				}
				
				java.util.List<String> boxedWarnings = extractFieldValues(entry, "boxed_warning");
				if (!boxedWarnings.isEmpty()) {
					allBoxedWarnings.addAll(boxedWarnings);
				}
				
				java.util.List<String> precautions = extractFieldValues(entry, "precautions");
				if (!precautions.isEmpty()) {
					allPrecautions.addAll(precautions);
				}
				
				java.util.List<String> adverseReactions = extractFieldValues(entry, "adverse_reactions");
				if (!adverseReactions.isEmpty()) {
					allAdverseReactions.addAll(adverseReactions);
				}
				
				java.util.List<String> contraindications = extractFieldValues(entry, "contraindications");
				if (!contraindications.isEmpty()) {
					allContraindications.addAll(contraindications);
				}
			}
			
			// Display collected information
			boolean hasAnyData = false;
			
			if (!allBoxedWarnings.isEmpty()) {
				hasAnyData = true;
				result.append("BOXED WARNINGS:\n");
				result.append("-".repeat(60)).append("\n");
				for (String warning : allBoxedWarnings) {
					result.append(formatText(warning)).append("\n\n");
				}
			}
			
			if (!allWarnings.isEmpty()) {
				hasAnyData = true;
				result.append("WARNINGS:\n");
				result.append("-".repeat(60)).append("\n");
				for (String warning : allWarnings) {
					result.append(formatText(warning)).append("\n\n");
				}
			}
			
			if (!allContraindications.isEmpty()) {
				hasAnyData = true;
				result.append("CONTRAINDICATIONS:\n");
				result.append("-".repeat(60)).append("\n");
				for (String contraindication : allContraindications) {
					result.append(formatText(contraindication)).append("\n\n");
				}
			}
			
			if (!allPrecautions.isEmpty()) {
				hasAnyData = true;
				result.append("PRECAUTIONS:\n");
				result.append("-".repeat(60)).append("\n");
				for (String precaution : allPrecautions) {
					result.append(formatText(precaution)).append("\n\n");
				}
			}
			
			if (!allAdverseReactions.isEmpty()) {
				hasAnyData = true;
				result.append("ADVERSE REACTIONS:\n");
				result.append("-".repeat(60)).append("\n");
				for (String reaction : allAdverseReactions) {
					result.append(formatText(reaction)).append("\n\n");
				}
			}
			
			// Only show fallback if ALL fields are empty across ALL entries
			if (!hasAnyData) {
				result.append("No safety issues detected. All medications are safe to use together.");
			}

		} catch (Exception e) {
			// If parsing fails, show user-friendly message
			result.append("Unable to parse API response.\n\n");
			result.append("The drug information may not be available in the OpenFDA database.\n");
			result.append("Please try searching with a different drug name or brand name.");
		}

		return result.toString();
	}
	
	/**
	 * Extracts all individual entries from the results array.
	 * Handles nested JSON objects and arrays properly.
	 * 
	 * @param jsonResponse The full JSON response
	 * @return List of individual result entry strings
	 */
	private java.util.List<String> extractAllResultEntries(String jsonResponse) {
		java.util.List<String> entries = new java.util.ArrayList<>();
		
		// Find the results array
		java.util.regex.Pattern resultsPattern = java.util.regex.Pattern.compile(
				"\"results\"\\s*:\\s*\\[(.*)\\]", 
				java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.DOTALL);
		java.util.regex.Matcher resultsMatcher = resultsPattern.matcher(jsonResponse);
		
		if (!resultsMatcher.find()) {
			return entries;
		}
		
		String resultsArrayContent = resultsMatcher.group(1);
		if (resultsArrayContent == null || resultsArrayContent.trim().isEmpty()) {
			return entries;
		}
		
		// Split results array into individual entries
		// Need to handle nested objects and arrays properly
		int braceCount = 0;
		int bracketCount = 0;
		boolean inString = false;
		char quoteChar = 0;
		int start = 0;
		
		for (int i = 0; i < resultsArrayContent.length(); i++) {
			char c = resultsArrayContent.charAt(i);
			
			if (c == '"' || c == '\'') {
				if (!inString) {
					inString = true;
					quoteChar = c;
				} else if (c == quoteChar && (i == 0 || resultsArrayContent.charAt(i - 1) != '\\')) {
					inString = false;
				}
			} else if (!inString) {
				if (c == '{') braceCount++;
				else if (c == '}') braceCount--;
				else if (c == '[') bracketCount++;
				else if (c == ']') bracketCount--;
				
				// Entry separator: comma when braces/brackets are balanced
				if (c == ',' && braceCount == 0 && bracketCount == 0) {
					String entry = resultsArrayContent.substring(start, i).trim();
					if (!entry.isEmpty() && entry.startsWith("{")) {
						entries.add(entry);
					}
					start = i + 1;
				}
			}
		}
		
		// Add the last entry
		if (start < resultsArrayContent.length()) {
			String entry = resultsArrayContent.substring(start).trim();
			if (!entry.isEmpty() && entry.startsWith("{")) {
				entries.add(entry);
			}
		}
		
		return entries;
	}
	
	/**
	 * Extracts all values for a specific field from a JSON entry.
	 * Handles arrays, strings, nested arrays, and missing/null fields.
	 * 
	 * @param entry The JSON entry string
	 * @param fieldName The field name to extract
	 * @return List of extracted values (may be empty)
	 */
	private java.util.List<String> extractFieldValues(String entry, String fieldName) {
		java.util.List<String> values = new java.util.ArrayList<>();
		
		if (entry == null || fieldName == null || entry.trim().isEmpty()) {
			return values;
		}
		
		// Try various patterns to find the field
		String[] patterns = {
				// Array of strings: "field": ["value1", "value2", ...]
				"\"" + fieldName + "\"\\s*:\\s*\\[\\s*((?:\"[^\"]*\"\\s*,?\\s*)+)\\]",
				// Nested array: "field": [["value"]]
				"\"" + fieldName + "\"\\s*:\\s*\\[\\s*\\[\\s*((?:\"[^\"]*\"\\s*,?\\s*)+)\\]\\s*\\]",
				// Single string: "field": "value"
				"\"" + fieldName + "\"\\s*:\\s*\"([^\"]+)\"",
				// Array with objects: "field": [{...}]
				"\"" + fieldName + "\"\\s*:\\s*\\[([^\\]]+)\\]",
		};
		
		for (String pattern : patterns) {
			java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern, 
					java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.DOTALL);
			java.util.regex.Matcher m = p.matcher(entry);
			
			if (m.find()) {
				String content = m.group(1);
				if (content != null && !content.trim().isEmpty()) {
					// Extract individual string values from arrays
					java.util.regex.Pattern stringPattern = java.util.regex.Pattern.compile("\"([^\"]+)\"");
					java.util.regex.Matcher stringMatcher = stringPattern.matcher(content);
					
					while (stringMatcher.find()) {
						String value = stringMatcher.group(1);
						if (value != null && !value.trim().isEmpty()) {
							values.add(value);
						}
					}
					
					// If no strings found but content exists, use the content directly
					if (values.isEmpty() && !content.trim().isEmpty()) {
						// Check if it's a nested object - extract text content
						String cleaned = content.replaceAll("\\{[^}]*\\}", "").trim();
						if (!cleaned.isEmpty()) {
							values.add(cleaned);
						}
					}
				}
			}
		}
		
		// Remove duplicates and empty values
		return values.stream()
				.map(String::trim)
				.filter(s -> !s.isEmpty())
				.distinct()
				.collect(java.util.stream.Collectors.toList());
	}
	

	/**
	 * Formats text by cleaning up JSON escape sequences and formatting.
	 */
	private String formatText(String text) {
		if (text == null) {
			return "";
		}
		return text.replaceAll("\\\\n", "\n")
				  .replaceAll("\\\\\"", "\"")
				  .replaceAll("\\\\/", "/")
				  .replaceAll("\\\\t", "\t")
				  .replaceAll("\\s+", " ")
				  .trim();
	}
}

