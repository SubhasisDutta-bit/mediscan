package com.mediscan.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Simple OCR utility that works without Tess4J dependency Provides basic text
 * extraction and pattern matching for prescriptions
 * 
 * This is a fallback version that can be used when Tess4J is not available
 */
public class SimpleOCRUtil {

    /**
     * Extract medicine information from text (manual input or basic OCR) Uses
     * pattern matching to identify medicine names, dosages, and frequencies
     */
    public static ExtractedMedicineInfo[] extractMedicines(String text) {
        List<ExtractedMedicineInfo> medicines = new ArrayList<>();

        if (text == null || text.trim().isEmpty()) {
            return medicines.toArray(new ExtractedMedicineInfo[0]);
        }

        // Clean up the text but preserve line structure for better parsing
        String cleanedText = text.replace("\r\n", "\n").replace('\r', '\n');

        // Pattern 1: Medicine name with strength (e.g., "Paracetamol 500mg",
        // "Amoxicillin 250 mg")
        Pattern medicinePattern = Pattern.compile(
                "^\\s*(?:[0-9]+\\.\\s*)?([A-Z][A-Za-z0-9\\s\\-]+?)\\s+([0-9]+\\s*(?:mg|mcg|μg|g|ml|l|%|IU|unit|units|tablet|tab|capsule|cap))\\b",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

        // Pattern for medicine name without initial strength (fallback)
        Pattern medNameOnlyPattern = Pattern
                .compile("^\\s*(?:[0-9]+\\.\\s*)?([A-Z][A-Za-z0-9\\s\\-]{2,})\\s*(?:[:\\-]|$)", Pattern.MULTILINE);

        // Pattern 2: Frequency extraction (after medicine)
        // Examples: "2 times daily", "Once a day", "3 times a day", "BID", "TDS", "QID"
        Pattern frequencyPattern = Pattern.compile(
                "(?:times?\\s*)?([0-9]+|one|once|twice|twice daily|three|tds|tid|four|qid|bd|bid|od)\\s*(?:times?)?\\s*(?:daily|a day|per day|times?\\s*daily)?\\b",
                Pattern.CASE_INSENSITIVE);

        // Pattern 3: Duration/Course
        Pattern durationPattern = Pattern.compile(
                "(?:for\\s+|take\\s+for\\s+|course\\s+of\\s+|duration\\s*:?)\\s*([0-9]+)\\s*(?:days?|d\\b|weeks?|w\\b|months?|m\\b)",
                Pattern.CASE_INSENSITIVE);

        // Pattern 4: Route (oral, IV, IM, etc.)
        Pattern routePattern = Pattern.compile(
                "(?:route\\s*:?\\s*|via\\s+)\\s*(oral|po|iv|im|intramuscular|intravenous|topical|inhaled|sublingual|rectal)\\b",
                Pattern.CASE_INSENSITIVE);

        String[] lines = cleanedText.split("\n");
        ExtractedMedicineInfo currentMedicine = null;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("//") || line.startsWith("#"))
                continue;

            // Try to match medicine with strength
            Matcher medMatcher = medicinePattern.matcher(line);
            if (medMatcher.find()) {
                String name = medMatcher.group(1).trim();
                String dosage = medMatcher.group(2).trim();

                currentMedicine = new ExtractedMedicineInfo();
                currentMedicine.medicineName = name;
                currentMedicine.strength = dosage;
                currentMedicine.dose = dosage;

                medicines.add(currentMedicine);
                continue;
            }

            // Fallback: Try medicine name only pattern
            Matcher nameOnlyMatcher = medNameOnlyPattern.matcher(line);
            if (nameOnlyMatcher.find() && currentMedicine == null) {
                String name = nameOnlyMatcher.group(1).trim();
                // Avoid false positives for common words
                if (!name.equalsIgnoreCase("notes") && !name.equalsIgnoreCase("remarks")
                        && !name.equalsIgnoreCase("doctor") && !name.equalsIgnoreCase("patient")) {
                    currentMedicine = new ExtractedMedicineInfo();
                    currentMedicine.medicineName = name;
                    medicines.add(currentMedicine);
                    continue;
                }
            }

            // Extract additional details for current medicine
            if (currentMedicine != null) {
                // Frequency
                Matcher freqMatcher = frequencyPattern.matcher(line);
                if (freqMatcher.find() && currentMedicine.frequency == null) {
                    String freqStr = freqMatcher.group(1).toLowerCase();
                    currentMedicine.frequency = convertFrequency(freqStr);
                }

                // Duration
                Matcher durMatcher = durationPattern.matcher(line);
                if (durMatcher.find() && currentMedicine.durationDays == null) {
                    try {
                        int days = Integer.parseInt(durMatcher.group(1));
                        currentMedicine.durationDays = days;
                    } catch (NumberFormatException e) {
                        // Ignore
                    }
                }

                // Route
                Matcher routeMatcher = routePattern.matcher(line);
                if (routeMatcher.find() && currentMedicine.route == null) {
                    currentMedicine.route = routeMatcher.group(1).trim();
                }

                // If we find a new medicine indicator, move to next medicine
                if (medNameOnlyPattern.matcher(line).find()) {
                    currentMedicine = null;
                }
            }
        }

        return medicines.toArray(new ExtractedMedicineInfo[0]);
    }

    private static String convertFrequency(String freqStr) {
        freqStr = freqStr.toLowerCase().trim();

        if (freqStr.equals("one") || freqStr.equals("once") || freqStr.equals("1")) {
            return "Once a day";
        } else if (freqStr.equals("two") || freqStr.equals("twice") || freqStr.equals("bid") || freqStr.equals("2")) {
            return "2 times daily";
        } else if (freqStr.equals("three") || freqStr.equals("tid") || freqStr.equals("3")) {
            return "3 times daily";
        } else if (freqStr.equals("four") || freqStr.equals("qid") || freqStr.equals("4")) {
            return "4 times daily";
        } else if (freqStr.equals("fifteen") || freqStr.equals("15")) {
            return "Every 15 minutes";
        } else if (freqStr.equals("thirty") || freqStr.equals("30")) {
            return "Every 30 minutes";
        } else {
            return freqStr + " times daily"; // Default
        }
    }

    /**
     * Extract doctor name from text
     */
    public static String extractDoctorName(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }

        // Patterns: "Dr. Smith", "Dr Smith", "Doctor Name", "Dr: John Smith"
        Pattern[] doctorPatterns = {
                Pattern.compile("(?:Dr\\.?|Doctor)\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)\\b", Pattern.CASE_INSENSITIVE),
                Pattern.compile("(?:Dr\\.?|Doctor)\\s*:?\\s+([A-Z][a-z]+)\\b", Pattern.CASE_INSENSITIVE),
                Pattern.compile("(?:Prescribed By|Signed By)\\s*:?\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)\\b",
                        Pattern.CASE_INSENSITIVE) };

        for (Pattern pattern : doctorPatterns) {
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                return matcher.group(1).trim();
            }
        }

        return null;
    }

    /**
     * Extract diagnosis from text
     */
    public static String extractDiagnosis(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }

        // Look for common diagnosis keywords with more patterns
        String[] diagnosisKeywords = { "diagnosis", "dx", "condition", "symptoms", "chief complaint", "complaint",
                "problem", "disease", "disorder" };

        for (String keyword : diagnosisKeywords) {
            // Pattern: "Diagnosis: Fever, Cough" or "Dx: Hypertension"
            Pattern pattern = Pattern.compile(keyword + "\\s*:?\\s*([A-Za-z,\\s\\-()]+?)(?:\\.|\\n|$)",
                    Pattern.CASE_INSENSITIVE);

            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                String diagnosis = matcher.group(1).trim();
                // Clean up extra whitespace and punctuation
                diagnosis = diagnosis.replaceAll("\\s+", " ").replaceAll("[,\\s]+$", "");
                if (!diagnosis.isEmpty()) {
                    return diagnosis;
                }
            }
        }

        return null;
    }

    /**
     * Data class for extracted medicine information
     */
    public static class ExtractedMedicineInfo {
        public String medicineName;
        public String strength;
        public String form;
        public String dose;
        public String frequency;
        public Integer durationDays;
        public String durationText;
        public String route;
        public String instructions;
        public String notes;

        @Override
        public String toString() {
            return String.format("Medicine: %s, Dose: %s, Frequency: %s", medicineName, dose, frequency);
        }
    }
}
