package com.mediscan.util;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mediscan.dao.HealthIssueDAO;
import com.mediscan.dao.PrescriptionDAO;
import com.mediscan.dao.PrescriptionMedicineDAO;
import com.mediscan.model.HealthIssue;
import com.mediscan.model.Medication;
import com.mediscan.model.Prescription;
import com.mediscan.model.PrescriptionMedicine;
import com.mediscan.util.EnhancedOCRUtil.OCRMedicine;
import com.mediscan.util.EnhancedOCRUtil.OCRResult;


/**
 * Utility class for parsing OCR results into domain model objects
 * This class converts OCR extracted data into HealthIssue and Medication objects
 * that can be stored in the OcrDataModel singleton
 */
public class OcrDomainParser {
    
    /**
     * Parse OCR results into domain objects, store them in the OcrDataModel, and persist to database
     * @param ocrText The raw OCR text to parse
     * @param prescriptionId The ID of the prescription these items belong to
     * @return true if parsing was successful, false otherwise
     */
    public static boolean parseOcrToDomainObjects(String ocrText, Long prescriptionId) {
        if (ocrText == null || ocrText.trim().isEmpty()) {
            System.err.println("Warning: Empty OCR text provided");
            return false;
        }
        
        OCRResult ocrResult = null;
        List<HealthIssue> healthIssues = new ArrayList<>();
        List<Medication> medications = new ArrayList<>();
        boolean anyHealthIssuesSaved = false;
        boolean anyMedicinesSaved = false;
        
        try {
            // Extract all fields using the enhanced OCR utility
            try {
                ocrResult = EnhancedOCRUtil.extractAllFields(ocrText);
                if (ocrResult == null) {
                    System.err.println("Warning: OCR extraction returned null result");
                    return false;
                }
            } catch (Exception ex) {
                System.err.println("Error extracting OCR fields: " + ex.getMessage());
                ex.printStackTrace();
                return false;
            }
            
            // OcrDataModel removed - using direct DB persistence instead
            
            // Parse health issues
            try {
                healthIssues = parseHealthIssues(ocrResult);
            } catch (Exception ex) {
                System.err.println("Error parsing health issues: " + ex.getMessage());
                ex.printStackTrace();
                healthIssues = new ArrayList<>(); // Reset to empty list on error
            }
            
            // Initialize DAOs for database persistence
            HealthIssueDAO healthIssueDAO = null;
            PrescriptionMedicineDAO medicineDAO = null;
            PrescriptionDAO prescriptionDAO = null;
            
            try {
                healthIssueDAO = new HealthIssueDAO();
                medicineDAO = new PrescriptionMedicineDAO();
                prescriptionDAO = new PrescriptionDAO();
            } catch (Exception ex) {
                System.err.println("Error initializing DAOs: " + ex.getMessage());
                ex.printStackTrace();
                // Continue with null DAOs, will skip DB operations
            }
            
            // Save health issues to database if member ID is set and DAO is available
            if (healthIssueDAO != null) {
                for (HealthIssue hi : healthIssues) {
                    if (hi != null && hi.getMemberId() > 0) {
                        try {
                            // Save or update each health issue in DB
                            long id = healthIssueDAO.insertOrUpdate(hi);
                            hi.setId(id); // Update with generated ID
                            anyHealthIssuesSaved = true;
                        } catch (Exception e) {
                            System.err.println("Warning: Failed to save health issue: " + e.getMessage());
                            e.printStackTrace();
                            // Continue processing other items
                        }
                    }
                }
            }
            
            // Parse medications
            try {
                medications = parseMedications(ocrResult);
            } catch (Exception ex) {
                System.err.println("Error parsing medications: " + ex.getMessage());
                ex.printStackTrace();
                medications = new ArrayList<>(); // Reset to empty list on error
            }
            
            // Convert medications to PrescriptionMedicine objects and save to database
            if (medicineDAO != null && prescriptionId != null && prescriptionId > 0) {
                for (Medication med : medications) {
                    if (med == null) continue;
                    
                    try {
                        PrescriptionMedicine pm = new PrescriptionMedicine();
                        pm.setPrescriptionId(prescriptionId);
                        pm.setMedicineName(med.getName() != null ? med.getName() : "Unknown");
                        
                        // Assign strength from OCR/Medication model, with fallback extraction if needed
                        String strength = med.getStrength();
                        if (strength == null || strength.trim().isEmpty()) {
                            // Try extracting from medicine name if not already set
                            String searchText = med.getName();
                            if (med.getDose() != null && !med.getDose().isEmpty()) {
                                searchText = searchText + " " + med.getDose();
                            }
                            strength = extractStrengthFromText(searchText);
                        }
                        pm.setStrength(strength);
                        
                        // Assign form from OCR/Medication model
                        pm.setForm(med.getForm());
                        
                        // Assign dose from OCR/Medication model
                        pm.setDose(med.getDose());
                        
                        // Assign route from OCR/Medication model
                        pm.setRoute(med.getRoute());
                        
                        // Assign instructions from OCR/Medication model
                        pm.setInstructions(med.getInstructions());
                        
                        // Assign frequency/timing - extract from instructions
                        // Priority: explicit timing (e.g., "8:00 AM, 8:00 PM") > frequency text (e.g., "2 times daily")
                        String frequencyOrTiming = "As directed";
                        if (med.getInstructions() != null && !med.getInstructions().isEmpty()) {
                            String instructions = med.getInstructions();
                            
                            // First, try to extract explicit timing (e.g., "8:00 AM, 8:00 PM")
                            // Check if instructions contain time patterns
                            if (instructions.matches(".*\\d{1,2}:?\\d{0,2}\\s*(AM|PM|am|pm).*")) {
                                // This looks like explicit timing - use it directly
                                frequencyOrTiming = instructions.trim();
                            } else {
                                // Try to extract frequency text from instructions
                                frequencyOrTiming = extractFrequencyFromText(instructions);
                                if (frequencyOrTiming == null || frequencyOrTiming.trim().isEmpty()) {
                                    frequencyOrTiming = "As directed";
                                }
                            }
                        }
                        pm.setFrequency(frequencyOrTiming);
                        
                        // Set duration if available
                        if (med.getStartDate() != null && med.getEndDate() != null) {
                            long days = java.time.temporal.ChronoUnit.DAYS.between(
                                med.getStartDate(), med.getEndDate());
                            pm.setDurationDays((int) days);
                            pm.setDurationText(days + " days");
                        }
                        
                        // Assign price_per_unit directly from Medication model
                        pm.setPricePerUnit(med.getPricePerUnit());
                        
                        // Save or update each medicine in DB using insertOrUpdate
                        long id = medicineDAO.insertOrUpdate(pm);
                        pm.setId(id); // Update with generated ID
                        anyMedicinesSaved = true;
                    } catch (Exception e) {
                        System.err.println("Warning: Failed to save prescription medicine: " + e.getMessage());
                        e.printStackTrace();
                        // Continue processing other items
                    }
                }
            }
            
            // Persist prescription details (diagnosis, doctor name) if prescriptionId is provided
            if (prescriptionDAO != null && prescriptionId != null && prescriptionId > 0 && ocrResult != null) {
                try {
                    Prescription prescription = prescriptionDAO.findById(prescriptionId);
                    if (prescription != null) {
                        boolean updated = false;
                        
                        // Update doctor name if extracted and not already set
                        if (ocrResult.doctor != null && !ocrResult.doctor.trim().isEmpty()) {
                            if (prescription.getDoctorName() == null || prescription.getDoctorName().trim().isEmpty()) {
                                prescription.setDoctorName(ocrResult.doctor.trim());
                                updated = true;
                            }
                        }
                        
                        // Update clinic/hospital if extracted and not already set
                        if (ocrResult.clinic != null && !ocrResult.clinic.trim().isEmpty()) {
                            if (prescription.getClinicHospital() == null || prescription.getClinicHospital().trim().isEmpty()) {
                                prescription.setClinicHospital(ocrResult.clinic.trim());
                                updated = true;
                            }
                        }
                        
                        // Update diagnosis if extracted
                        if (ocrResult.healthIssues != null && !ocrResult.healthIssues.isEmpty()) {
                            String diagnosisText = String.join(", ", ocrResult.healthIssues);
                            if (prescription.getDiagnosis() == null || prescription.getDiagnosis().trim().isEmpty()) {
                                prescription.setDiagnosis(diagnosisText);
                                updated = true;
                            }
                        }
                        
                        // Update prescription in database if any fields were updated
                        if (updated) {
                            prescriptionDAO.update(prescription);
                            System.out.println("[OCR] Updated prescription details: id=" + prescriptionId);
                        }
                    }
                } catch (Exception e) {
                    System.err.println("Warning: Failed to update prescription details: " + e.getMessage());
                    e.printStackTrace();
                    // Continue - this is not critical for the OCR parsing process
                }
            }
            
            // Return true if we either saved data to DB or at least parsed some medications
            return anyHealthIssuesSaved || anyMedicinesSaved || !medications.isEmpty();
            
        } catch (Exception e) {
            System.err.println("Error parsing OCR to domain objects: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Overloaded method for backward compatibility
     * @param ocrText The raw OCR text to parse
     * @return true if parsing was successful, false otherwise
     */
    public static boolean parseOcrToDomainObjects(String ocrText) {
        // Use a default prescription ID of null when not specified
        return parseOcrToDomainObjects(ocrText, null);
    }
    
    /**
     * Parse health issues from OCR result
     * @param ocrResult The OCR result containing diagnoses
     * @return List of HealthIssue domain objects
     */
    private static List<HealthIssue> parseHealthIssues(OCRResult ocrResult) {
        List<HealthIssue> issues = new ArrayList<>();
        
        if (ocrResult == null) {
            System.err.println("Warning: Null OCR result provided to parseHealthIssues");
            return issues;
        }
        
        try {
            Set<String> uniqueIssues = new HashSet<>();
            
            if (ocrResult.healthIssues != null) {
                for (String diagnosis : ocrResult.healthIssues) {
                    if (diagnosis != null && !diagnosis.trim().isEmpty()) {
                        String normalizedDiagnosis = diagnosis.trim();
                        
                        // Skip duplicates
                        if (!uniqueIssues.add(normalizedDiagnosis.toLowerCase())) {
                            continue;
                        }
                        
                        try {
                            HealthIssue issue = new HealthIssue();
                            issue.setName(normalizedDiagnosis);
                            issue.setDescription("Extracted from prescription via OCR");
                            issue.setOccurredAt(Instant.now());
                            issues.add(issue);
                        } catch (Exception e) {
                            System.err.println("Error creating health issue: " + e.getMessage());
                            // Continue with next diagnosis
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error in parseHealthIssues: " + e.getMessage());
            e.printStackTrace();
        }
        
        return issues;
    }
    
    /**
     * Parse medications from OCR result
     * @param ocrResult The OCR result containing medicines
     * @return List of Medication domain objects
     */
    private static List<Medication> parseMedications(OCRResult ocrResult) {
        List<Medication> medications = new ArrayList<>();
        
        if (ocrResult == null) {
            System.err.println("Warning: Null OCR result provided to parseMedications");
            return medications;
        }
        
        try {
            Set<String> uniqueMedications = new HashSet<>();
            
            if (ocrResult.medicines != null) {
                for (OCRMedicine ocrMed : ocrResult.medicines) {
                    try {
                        if (ocrMed == null) {
                            continue;
                        }
                        
                        if (ocrMed.name != null && !ocrMed.name.trim().isEmpty()) {
                            String normalizedName = ocrMed.name.trim();
                            
                            // Skip duplicates
                            if (!uniqueMedications.add(normalizedName.toLowerCase())) {
                                continue;
                            }
                            
                            Medication medication = new Medication();
                            
                            // Set basic properties
                            medication.setName(normalizedName);
                            
                            // Assign strength directly from OCR field first
                            String extractedStrength = null;
                            if (ocrMed.strength != null && !ocrMed.strength.trim().isEmpty()) {
                                extractedStrength = ocrMed.strength.trim();
                            } else {
                                // Extract strength from medicine name or description (e.g., "Levetiracetam 500mg Tablet")
                                StringBuilder searchText = new StringBuilder(normalizedName);
                                if (ocrMed.dose != null && !ocrMed.dose.isEmpty()) {
                                    searchText.append(" ").append(ocrMed.dose);
                                }
                                
                                extractedStrength = extractStrengthFromText(searchText.toString());
                            }
                            
                            if (extractedStrength != null && !extractedStrength.isEmpty()) {
                                medication.setStrength(extractedStrength);
                            }
                            
                            // Assign form directly from OCR (e.g., "Tablet", "Capsule")
                            if (ocrMed.form != null && !ocrMed.form.trim().isEmpty()) {
                                medication.setForm(ocrMed.form.trim());
                            }
                            
                            // Assign dose from OCR dose field (e.g., "1 tablet", "10 mL")
                            if (ocrMed.dose != null && !ocrMed.dose.isEmpty()) {
                                medication.setDose(ocrMed.dose.trim());
                            } else {
                                medication.setDose("As directed");
                            }
                            
                            // Set route if available
                            if (ocrMed.route != null && !ocrMed.route.isEmpty()) {
                                medication.setRoute(ocrMed.route.trim());
                            }
                            
                            // Assign frequency/timing from OCR (e.g., "2 times daily", "BID", "TID")
                            // Priority: timing > frequency
                            // Store timing/frequency in instructions for later extraction
                            StringBuilder instructions = new StringBuilder();
                            if (ocrMed.timing != null && !ocrMed.timing.isEmpty()) {
                                // Timing contains explicit times (e.g., "8:00 AM, 8:00 PM")
                                instructions.append(ocrMed.timing.trim());
                            } else if (ocrMed.frequency != null && !ocrMed.frequency.isEmpty()) {
                                // Frequency contains text (e.g., "2 times daily")
                                instructions.append(ocrMed.frequency.trim());
                            }
                            if (ocrMed.durationText != null && !ocrMed.durationText.isEmpty()) {
                                if (instructions.length() > 0) {
                                    instructions.append(". ");
                                }
                                instructions.append("Take for ").append(ocrMed.durationText.trim());
                            }
                            if (instructions.length() == 0) {
                                medication.setInstructions("As directed");
                            } else {
                                medication.setInstructions(instructions.toString());
                            }
                            
                            // Store frequency separately in a way we can retrieve it
                            // We'll extract it from instructions when creating PrescriptionMedicine
                            
                            // Set dates
                            try {
                                LocalDate now = LocalDate.now();
                                medication.setStartDate(now);
                                
                                // Set end date if duration is specified
                                if (ocrMed.durationDays != null && ocrMed.durationDays > 0) {
                                    medication.setEndDate(now.plusDays(ocrMed.durationDays));
                                } else {
                                    // Default to 30 days if no duration specified
                                    medication.setEndDate(now.plusDays(30));
                                }
                            } catch (Exception e) {
                                System.err.println("Error setting dates: " + e.getMessage());
                                // Set default dates on error
                                LocalDate now = LocalDate.now();
                                medication.setStartDate(now);
                                medication.setEndDate(now.plusDays(30));
                            }
                            
                            // Set price if available
                            if (ocrMed.pricePerUnit != null) {
                                medication.setPricePerUnit(ocrMed.pricePerUnit);
                            }
                            
                            // Validate the medication object before adding
                            if (validateMedication(medication)) {
                                medications.add(medication);
                            }
                        }
                    } catch (Exception e) {
                        System.err.println("Error processing medication: " + e.getMessage());
                        e.printStackTrace();
                        // Continue with next medication
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error in parseMedications: " + e.getMessage());
            e.printStackTrace();
        }
        
        return medications;
    }
    
    /**
     * Validates a medication object to ensure it has all required fields
     * @param medication The medication to validate
     * @return true if valid, false otherwise
     */
    private static boolean validateMedication(Medication medication) {
        try {
            // Check if medication object is null
            if (medication == null) {
                System.err.println("Warning: Null medication object provided to validateMedication");
                return false;
            }
            
            // Check required fields
            if (medication.getName() == null || medication.getName().trim().isEmpty()) {
                System.err.println("Warning: Medication with empty name detected");
                return false;
            }
            
            try {
                // Ensure start date is not null and not in the future
                if (medication.getStartDate() == null || medication.getStartDate().isAfter(LocalDate.now())) {
                    medication.setStartDate(LocalDate.now());
                }
            } catch (Exception e) {
                System.err.println("Error validating start date: " + e.getMessage());
                medication.setStartDate(LocalDate.now());
            }
            
            try {
                // Ensure end date is not null and after start date
                if (medication.getEndDate() == null || medication.getEndDate().isBefore(medication.getStartDate())) {
                    medication.setEndDate(medication.getStartDate().plusDays(30));
                }
            } catch (Exception e) {
                System.err.println("Error validating end date: " + e.getMessage());
                medication.setEndDate(medication.getStartDate().plusDays(30));
            }
            
            // Ensure other required fields have at least default values
            if (medication.getDose() == null || medication.getDose().trim().isEmpty()) {
                medication.setDose("As directed");
            }
            
            return true;
        } catch (Exception e) {
            System.err.println("Error in validateMedication: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Extract frequency information from text (e.g., "2 times daily", "BID", "TID", "once daily")
     * @param text The text to extract frequency from
     * @return Frequency string or null if not found
     */
    private static String extractFrequencyFromText(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        
        String lowerText = text.toLowerCase().trim();
        
        // Common frequency patterns
        if (lowerText.contains("once") || lowerText.contains("one time") || lowerText.contains("od")) {
            return "Once a day";
        } else if (lowerText.contains("twice") || lowerText.contains("two times") || lowerText.contains("bid")) {
            return "2 times daily";
        } else if (lowerText.contains("three times") || lowerText.contains("tid")) {
            return "3 times daily";
        } else if (lowerText.contains("four times") || lowerText.contains("qid")) {
            return "4 times daily";
        }
        
        // Try to extract numeric frequency (e.g., "2 times", "3 times")
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
            "(\\d+)\\s*(?:times|time|per)\\s*(?:daily|day|d)", 
            java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher matcher = pattern.matcher(lowerText);
        if (matcher.find()) {
            int count = Integer.parseInt(matcher.group(1));
            if (count == 1) {
                return "Once a day";
            } else {
                return count + " times daily";
            }
        }
        
        // Return the original text if it looks like frequency info
        if (lowerText.length() < 50 && (lowerText.contains("daily") || lowerText.contains("time"))) {
            return text.trim();
        }
        
        return null;
    }
    
    /**
     * Extract medicine strength from text using regex pattern
     * Examples: "Levetiracetam 500mg Tablet" -> "500mg"
     *           "Levothyroxine 5mcg Tablet" -> "5mcg"
     *           "Medicine 10ml Syrup" -> "10ml"
     * 
     * @param text The text to search for strength pattern
     * @return Extracted strength string (e.g., "500mg", "5mcg") or null if not found
     */
    private static String extractStrengthFromText(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        
        // Pattern to match strength: digits followed by optional space and unit
        // Matches: "500mg", "5mcg", "10ml", "250 mg", "5 mcg", "100 IU", "10 units"
        java.util.regex.Pattern strengthPattern = java.util.regex.Pattern.compile(
            "(\\d+\\s?(mg|mcg|g|ml|IU|units))", 
            java.util.regex.Pattern.CASE_INSENSITIVE);
        
        java.util.regex.Matcher matcher = strengthPattern.matcher(text);
        if (matcher.find()) {
            String strength = matcher.group(1).trim();
            // Normalize spacing - remove space between number and unit if present
            strength = strength.replaceAll("\\s+", "");
            return strength;
        }
        
        return null;
    }
}