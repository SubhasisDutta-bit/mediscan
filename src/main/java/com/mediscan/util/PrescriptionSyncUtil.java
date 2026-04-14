package com.mediscan.util;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.model.Medication;
import com.mediscan.model.PrescriptionMedicine;

/**
 * Utility for detecting conflicts and overlaps when syncing prescriptions with Medication Plan
 * Ensures data integrity and provides intelligent conflict resolution
 */
public class PrescriptionSyncUtil {
    
    /**
     * Check for conflicts between prescription medicines and existing medication plan
     * Returns a list of conflict warnings
     */
    public static List<ConflictWarning> checkConflicts(
            List<PrescriptionMedicine> prescriptionMeds,
            List<Medication> existingMeds,
            long memberId,
            LocalDate prescriptionDate) {
        
        List<ConflictWarning> conflicts = new ArrayList<>();
        
        if (prescriptionMeds == null || prescriptionMeds.isEmpty()) {
            return conflicts;
        }
        
        // Check each prescription medicine against existing medications
        for (PrescriptionMedicine pm : prescriptionMeds) {
            String medName = pm.getMedicineName().toLowerCase().trim();
            
            for (Medication existingMed : existingMeds) {
                if (existingMed.getName() == null) continue;
                String existingName = existingMed.getName().toLowerCase().trim();
                
                // Exact name match
                if (medName.equals(existingName)) {
                    ConflictWarning warning = checkForDuplicateOrConflict(pm, existingMed, prescriptionDate);
                    if (warning != null) {
                        conflicts.add(warning);
                    }
                }
                
                // Partial match (e.g., "Paracetamol 500" vs "Paracetamol")
                if (medName.contains(existingName) || existingName.contains(medName)) {
                    ConflictWarning warning = checkForPossibleDuplicate(pm, existingMed, prescriptionDate);
                    if (warning != null) {
                        conflicts.add(warning);
                    }
                }
                
                // Check for overlapping date ranges
                if (existingMed.getStartDate() != null) {
                    LocalDate endDate = existingMed.getEndDate() != null 
                        ? existingMed.getEndDate() 
                        : LocalDate.now().plusYears(1); // Assume current med continues
                    
                    if (!prescriptionDate.isBefore(existingMed.getStartDate()) && 
                        !prescriptionDate.isAfter(endDate)) {
                        ConflictWarning warning = checkForOverlappingRegimen(pm, existingMed, prescriptionDate);
                        if (warning != null) {
                            conflicts.add(warning);
                        }
                    }
                }
            }
        }
        
        return conflicts;
    }
    
    /**
     * Check if prescription medicine is a duplicate of existing medication
     */
    private static ConflictWarning checkForDuplicateOrConflict(
            PrescriptionMedicine pm, 
            Medication existingMed,
            @SuppressWarnings("unused") LocalDate prescriptionDate) {
        
        // Check if medication is still active
        LocalDate today = LocalDate.now();
        boolean isActive = existingMed.getStartDate() != null && 
                          !existingMed.getStartDate().isAfter(today) &&
                          (existingMed.getEndDate() == null || !existingMed.getEndDate().isBefore(today));
        
        if (isActive) {
            // Exact match - might be a refill
            return new ConflictWarning(
                ConflictType.POSSIBLE_DUPLICATE,
                existingMed.getName(),
                "This medication is already in your Medication Plan. It might be a refill or duplicate prescription.",
                pm,
                existingMed
            );
        }
        
        return null;
    }
    
    /**
     * Check if prescription medicine might be a duplicate (partial name match)
     */
    private static ConflictWarning checkForPossibleDuplicate(
            PrescriptionMedicine pm,
            Medication existingMed,
            @SuppressWarnings("unused") LocalDate prescriptionDate) {
        
        LocalDate today = LocalDate.now();
        boolean isActive = existingMed.getStartDate() != null && 
                          !existingMed.getStartDate().isAfter(today) &&
                          (existingMed.getEndDate() == null || !existingMed.getEndDate().isBefore(today));
        
        if (isActive) {
            return new ConflictWarning(
                ConflictType.POSSIBLE_DUPLICATE,
                existingMed.getName(),
                "Similar medication exists in your plan: " + existingMed.getName() + 
                ". Please verify if this is a different medication or a duplicate.",
                pm,
                existingMed
            );
        }
        
        return null;
    }
    
    /**
     * Check if prescription medicine overlaps with existing medication regimen
     */
    private static ConflictWarning checkForOverlappingRegimen(
            PrescriptionMedicine pm,
            Medication existingMed,
            @SuppressWarnings("unused") LocalDate prescriptionDate) {
        
        return new ConflictWarning(
            ConflictType.OVERLAPPING_REGIMEN,
            existingMed.getName(),
            "This prescription overlaps with your existing medication plan. Dates: " + 
            existingMed.getStartDate() + " to " + existingMed.getEndDate(),
            pm,
            existingMed
        );
    }
    
    /**
     * Generate suggestions for adding prescription medicines to medication plan
     */
    public static List<SyncSuggestion> generateSyncSuggestions(
            List<PrescriptionMedicine> prescriptionMeds,
            List<Medication> existingMeds,
            long memberId,
            LocalDate prescriptionDate) {
        
        List<SyncSuggestion> suggestions = new ArrayList<>();
        
        for (PrescriptionMedicine pm : prescriptionMeds) {
            String medName = pm.getMedicineName().toLowerCase().trim();
            boolean foundMatch = false;
            
            // Check if this medicine already exists
            for (Medication existingMed : existingMeds) {
                if (existingMed.getName() != null && 
                    existingMed.getName().toLowerCase().trim().equals(medName)) {
                    foundMatch = true;
                    
                    // Suggest updating existing medication
                    suggestions.add(new SyncSuggestion(
                        SyncAction.UPDATE,
                        pm,
                        existingMed,
                        "Update existing medication with new prescription details"
                    ));
                    break;
                }
            }
            
            if (!foundMatch) {
                // Suggest adding as new medication
                suggestions.add(new SyncSuggestion(
                    SyncAction.ADD,
                    pm,
                    null,
                    "Add new medication to your Medication Plan"
                ));
            }
        }
        
        return suggestions;
    }
    
    /**
     * Create medication from prescription medicine with default values
     */
    public static Medication convertToMedication(
            PrescriptionMedicine pm,
            long memberId,
            LocalDate startDate,
            LocalDate endDate,
            Long healthIssueId) {
        
        Medication medication = new Medication();
        medication.setMemberId(memberId);
        medication.setName(pm.getMedicineName());
        medication.setStrength(pm.getStrength());
        medication.setForm(pm.getForm());
        medication.setRoute(pm.getRoute());
        medication.setDose(pm.getDose());
        medication.setInstructions(pm.getInstructions());
        medication.setHealthIssueId(healthIssueId);
        medication.setStartDate(startDate);
        medication.setEndDate(endDate);
        medication.setPrn(false);
        
        // Assign price_per_unit from PrescriptionMedicine
        medication.setPricePerUnit(pm.getPricePerUnit());
        
        return medication;
    }
    
    /**
     * Parse frequency string or timing string to LocalTime list for medication schedule
     * First tries to parse as explicit timing (e.g., "8:00 AM, 8:00 PM")
     * Falls back to frequency-based generation (e.g., "2 times daily" -> default times)
     * 
     * Examples: 
     * - "8:00 AM, 8:00 PM" -> [08:00, 20:00]
     * - "7:00 AM" -> [07:00]
     * - "2 times daily" -> [09:00, 21:00] (default if no explicit timing)
     * - "Once a day" -> [09:00] (default if no explicit timing)
     * - "3 times daily" -> [08:00, 14:00, 20:00] (default if no explicit timing)
     */
    public static List<java.time.LocalTime> parseFrequencyToTimes(String frequencyOrTiming) {
        if (frequencyOrTiming == null || frequencyOrTiming.trim().isEmpty()) {
            return new ArrayList<>();
        }
        
        // First, try to parse as explicit timing string (e.g., "8:00 AM, 8:00 PM")
        List<java.time.LocalTime> explicitTimes = com.mediscan.util.TimingParser.parseTimingString(frequencyOrTiming);
        if (!explicitTimes.isEmpty()) {
            return explicitTimes;
        }
        
        // If no explicit times found, fall back to frequency-based generation
        String freq = frequencyOrTiming.toLowerCase().trim();
        List<java.time.LocalTime> times = new ArrayList<>();
        
        // Extract numeric value
        int count = 1;
        if (freq.contains("once") || freq.contains("one time")) {
            count = 1;
        } else if (freq.contains("twice") || freq.contains("two times") || freq.contains("bid")) {
            count = 2;
        } else if (freq.contains("three times") || freq.contains("tid")) {
            count = 3;
        } else if (freq.contains("four times") || freq.contains("qid")) {
            count = 4;
        } else {
            // Try to extract number
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(\\d+)");
            java.util.regex.Matcher matcher = pattern.matcher(freq);
            if (matcher.find()) {
                count = Integer.parseInt(matcher.group(1));
            }
        }
        
        // Generate times based on count
        switch (count) {
            case 1:
                times.add(java.time.LocalTime.of(9, 0)); // Default: 9 AM
                break;
            case 2:
                times.add(java.time.LocalTime.of(9, 0));  // 9 AM
                times.add(java.time.LocalTime.of(21, 0)); // 9 PM
                break;
            case 3:
                times.add(java.time.LocalTime.of(8, 0));   // 8 AM
                times.add(java.time.LocalTime.of(14, 0));  // 2 PM
                times.add(java.time.LocalTime.of(20, 0));  // 8 PM
                break;
            case 4:
                times.add(java.time.LocalTime.of(8, 0));   // 8 AM
                times.add(java.time.LocalTime.of(12, 0));  // 12 PM
                times.add(java.time.LocalTime.of(18, 0));  // 6 PM
                times.add(java.time.LocalTime.of(22, 0));  // 10 PM
                break;
            default:
                times.add(java.time.LocalTime.of(9, 0));
                break;
        }
        
        return times;
    }
    
    /**
     * Conflict types
     */
    public enum ConflictType {
        DUPLICATE,
        POSSIBLE_DUPLICATE,
        OVERLAPPING_REGIMEN,
        DRUG_INTERACTION,
        DOSE_MISMATCH
    }
    
    /**
     * Sync action types
     */
    public enum SyncAction {
        ADD,
        UPDATE,
        SKIP
    }
    
    /**
     * Represents a conflict warning when syncing prescriptions
     */
    public static class ConflictWarning {
        public final ConflictType type;
        public final String medicationName;
        public final String message;
        public final PrescriptionMedicine prescriptionMedicine;
        public final Medication existingMedication;
        
        public ConflictWarning(ConflictType type, String medicationName, String message,
                              PrescriptionMedicine prescriptionMedicine, Medication existingMedication) {
            this.type = type;
            this.medicationName = medicationName;
            this.message = message;
            this.prescriptionMedicine = prescriptionMedicine;
            this.existingMedication = existingMedication;
        }
    }
    
    /**
     * Represents a suggestion for syncing prescription to medication plan
     */
    public static class SyncSuggestion {
        public final SyncAction action;
        public final PrescriptionMedicine prescriptionMedicine;
        public final Medication existingMedication;
        public final String description;
        
        public SyncSuggestion(SyncAction action, PrescriptionMedicine prescriptionMedicine,
                              Medication existingMedication, String description) {
            this.action = action;
            this.prescriptionMedicine = prescriptionMedicine;
            this.existingMedication = existingMedication;
            this.description = description;
        }
    }
}

