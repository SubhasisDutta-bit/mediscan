package com.mediscan.util;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mediscan.model.PrescriptionMedicine;

/**
 * Enhanced OCR utility with image preprocessing for better accuracy
 * Handles handwritten prescription scanning with improved text extraction
 */
public class EnhancedOCRUtil {
    
    /**
     * Preprocess image for better OCR accuracy
     */
    public static BufferedImage preprocessImage(BufferedImage originalImage) {
        if (originalImage == null) return null;
        
        // Convert to grayscale
        BufferedImage grayscale = convertToGrayscale(originalImage);
        
        // Enhance contrast
        BufferedImage enhanced = enhanceContrast(grayscale);
        
        // Apply sharpening filter
        BufferedImage sharpened = applySharpening(enhanced);
        
        // Scale up for better OCR (2x)
        BufferedImage scaled = scaleImage(sharpened, 2.0);
        
        return scaled;
    }
    
    /**
     * Convert image to grayscale
     */
    private static BufferedImage convertToGrayscale(BufferedImage original) {
        BufferedImage grayscale = new BufferedImage(
            original.getWidth(), original.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g2d = grayscale.createGraphics();
        g2d.drawImage(original, 0, 0, null);
        g2d.dispose();
        return grayscale;
    }
    
    /**
     * Enhance contrast using histogram equalization
     */
    private static BufferedImage enhanceContrast(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage enhanced = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        
        // Simple contrast enhancement
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int rgb = image.getRGB(x, y);
                int gray = rgb & 0xFF;
                
                // Apply contrast enhancement
                int enhancedGray = Math.min(255, Math.max(0, (gray - 128) * 2 + 128));
                enhanced.setRGB(x, y, (enhancedGray << 16) | (enhancedGray << 8) | enhancedGray);
            }
        }
        
        return enhanced;
    }
    
    /**
     * Apply sharpening filter
     */
    private static BufferedImage applySharpening(BufferedImage image) {
        float[] kernel = {
            0, -1, 0,
            -1, 5, -1,
            0, -1, 0
        };
        
        ConvolveOp sharpenOp = new ConvolveOp(new Kernel(3, 3, kernel));
        return sharpenOp.filter(image, null);
    }
    
    /**
     * Scale image by given factor
     */
    private static BufferedImage scaleImage(BufferedImage original, double scale) {
        int newWidth = (int) (original.getWidth() * scale);
        int newHeight = (int) (original.getHeight() * scale);
        
        BufferedImage scaled = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g2d = scaled.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.drawImage(original, 0, 0, newWidth, newHeight, null);
        g2d.dispose();
        
        return scaled;
    }
    
    /**
     * Enhanced medicine extraction with better patterns
     */
    public static List<ExtractedMedicineInfo> extractMedicinesEnhanced(String text) {
        List<ExtractedMedicineInfo> medicines = new ArrayList<>();
        
        if (text == null || text.trim().isEmpty()) {
            return medicines;
        }
        
        // Clean and normalize text
        String cleanedText = normalizeText(text);
        
        // Enhanced patterns for medicine extraction
        Pattern[] medicinePatterns = {
            // Pattern 1: Medicine name with dosage (e.g., "Paracetamol 500mg")
            Pattern.compile("([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)\\s*([0-9]+\\s*(?:mg|mcg|g|ml|l|%|tablets?|capsules?))", Pattern.CASE_INSENSITIVE),
            
            // Pattern 2: Medicine name followed by strength (e.g., "Amoxicillin 250mg")
            Pattern.compile("([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)\\s*([0-9]+\\s*(?:mg|mcg|g|ml))", Pattern.CASE_INSENSITIVE),
            
            // Pattern 3: Generic medicine names
            Pattern.compile("([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)\\s*([0-9]+)", Pattern.CASE_INSENSITIVE)
        };
        
        // Enhanced frequency patterns
        Pattern[] frequencyPatterns = {
            Pattern.compile("(?:take\\s+|\\b)([0-9]+|one|once|twice|three|four)\\s*(?:times?\\s*)?(?:daily|a day|per day|day)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(bid|tid|qid|od|bd|td|qd)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(?:every\\s+)?([0-9]+)\\s*(?:hours?|hrs?)\\b", Pattern.CASE_INSENSITIVE)
        };
        
        // Enhanced duration patterns
        Pattern[] durationPatterns = {
            Pattern.compile("(?:for\\s+|take\\s+for\\s+)([0-9]+)\\s*(?:days?|weeks?|months?)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(?:continue\\s+for\\s+)([0-9]+)\\s*(?:days?|weeks?)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(?:until\\s+finished|until\\s+complete)\\b", Pattern.CASE_INSENSITIVE)
        };
        
        // Price per unit patterns (₹, Rs., $, etc.)
        Pattern[] pricePatterns = {
            Pattern.compile("(?:₹|Rs\\.?|INR)\\s*([0-9]+(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\$\\s*([0-9]+(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE)
        };
        
        // Limit parsing to the Medicines section only to avoid picking up notes/signature
        String medsSection = cleanedText;
        int medsIdx = indexOfIgnoreCase(cleanedText, "Medicines:");
        if (medsIdx >= 0) {
            medsSection = cleanedText.substring(medsIdx + "Medicines:".length());
        }
        // Stop at common end markers
        int endIdx = firstIndexOfIgnoreCase(medsSection, new String[]{"Notes:", "Note:", "Dr.", "Doctor:", "Signature", "Follow up"});
        if (endIdx >= 0) {
            medsSection = medsSection.substring(0, endIdx);
        }

        // Split section into lines and process
        String[] lines = medsSection.split("\\n");
        ExtractedMedicineInfo currentMedicine = null;
        
        // Common medicine names used as fallback when OCR distorts dosage or separators
        String[] fallbackMedicineNames = new String[] { "paracetamol", "acetaminophen", "metformin", "amlodipine" };

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            
            // Strip list bullet like "1." or "-"
            line = line.replaceFirst("^\\s*(?:[0-9]+\\.|[-*])\\s*", "");

            // Try each medicine pattern
            boolean createdOnThisLine = false;
            for (Pattern pattern : medicinePatterns) {
                Matcher matcher = pattern.matcher(line);
                if (matcher.find()) {
                    String name = matcher.group(1).trim();
                    String dosage = matcher.group(2).trim();
                    // Guard against false positives like lines starting with "Take"
                    if (name.equalsIgnoreCase("take") || name.equalsIgnoreCase("tablet") ||
                        name.equalsIgnoreCase("tablets") || name.equalsIgnoreCase("tab") ||
                        name.equalsIgnoreCase("capsule") || name.equalsIgnoreCase("capsules")) {
                        // Don't start a new medicine for instruction-only lines
                        break;
                    }
                    
                    currentMedicine = new ExtractedMedicineInfo();
                    currentMedicine.medicineName = name;
                    currentMedicine.dose = dosage;
                    
                    medicines.add(currentMedicine);
                    createdOnThisLine = true;
                    break;
                }
            }
            
            // Fallback: if no medicine pattern matched but the line contains a known name (e.g., Paracetamol)
            if (!createdOnThisLine) {
                String lower = line.toLowerCase();
                for (String known : fallbackMedicineNames) {
                    if (lower.contains(known)) {
                        ExtractedMedicineInfo e = new ExtractedMedicineInfo();
                        e.medicineName = capitalizeWords(known);
                        // Try to pick dosage from the same line
                        Matcher d = Pattern.compile("([0-9]+\\s*(?:mg|mcg|g|ml|l|%))", Pattern.CASE_INSENSITIVE).matcher(line);
                        if (d.find()) e.dose = d.group(1).trim();
                        medicines.add(e);
                        currentMedicine = e;
                        createdOnThisLine = true;
                        break;
                    }
                }
            }

            // Extract frequency if we have a current medicine
            if (currentMedicine != null) {
                // If dose missing, try to salvage from this line
                if (currentMedicine.dose == null || currentMedicine.dose.isBlank()) {
                    Matcher d = Pattern.compile("([0-9]+\\s*(?:mg|mcg|g|ml|l|%))", Pattern.CASE_INSENSITIVE).matcher(line);
                    if (d.find()) currentMedicine.dose = d.group(1).trim();
                }
                for (Pattern pattern : frequencyPatterns) {
                    Matcher matcher = pattern.matcher(line);
                    if (matcher.find()) {
                        String freqStr = matcher.group(1).toLowerCase();
                        currentMedicine.frequency = convertFrequencyEnhanced(freqStr);
                        break;
                    }
                }
                
                // Extract duration
                for (Pattern pattern : durationPatterns) {
                    Matcher matcher = pattern.matcher(line);
                    if (matcher.find()) {
                        if (matcher.groupCount() > 0 && matcher.group(1) != null) {
                            int days = Integer.parseInt(matcher.group(1));
                            currentMedicine.durationDays = days;
                        } else {
                            currentMedicine.durationText = "Until finished";
                        }
                        break;
                    }
                }
                
                // PRN / when needed detection goes into instructions and frequency
                if (line.toLowerCase().contains("when needed") || line.toLowerCase().contains("prn")) {
                    currentMedicine.instructions = (currentMedicine.instructions == null ? "" : currentMedicine.instructions + ". ") + "When needed";
                    if (currentMedicine.frequency == null || currentMedicine.frequency.isBlank()) {
                        currentMedicine.frequency = "PRN";
                    }
                }
                
                // Extract price per unit
                if (currentMedicine.pricePerUnit == null) {
                    for (Pattern pattern : pricePatterns) {
                        Matcher m = pattern.matcher(line);
                        if (m.find()) {
                            try {
                                currentMedicine.pricePerUnit = Double.parseDouble(m.group(1));
                            } catch (NumberFormatException ignored) {}
                            break;
                        }
                    }
                }
            }
        }
        
        return medicines;
    }

    /**
     * Extract multiple diseases/diagnoses as a list, splitting on commas and conjunctions
     */
    public static List<String> extractDiseasesList(String text) {
        List<String> out = new ArrayList<>();
        String dx = extractDiagnosisEnhanced(text);
        if (dx == null || dx.isBlank()) return out;
        // Normalize separators and split
        String normalized = dx.replace("/", ",").replace(" and ", ",").replace(" & ", ",");
        String[] parts = normalized.split(",");
        for (String p : parts) {
            String s = p.trim();
            if (!s.isEmpty()) out.add(capitalizeWords(s));
        }
        return out;
    }

    private static String capitalizeWords(String s) {
        String[] tokens = s.toLowerCase().split("\\s+");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < tokens.length; i++) {
            if (tokens[i].isEmpty()) continue;
            b.append(Character.toUpperCase(tokens[i].charAt(0))).append(tokens[i].substring(1));
            if (i < tokens.length - 1) b.append(' ');
        }
        return b.toString();
    }

    private static int indexOfIgnoreCase(String text, String needle) {
        String t = text.toLowerCase();
        int idx = t.indexOf(needle.toLowerCase());
        return idx;
    }

    private static int firstIndexOfIgnoreCase(String text, String[] needles) {
        String t = text.toLowerCase();
        int best = -1;
        for (String n : needles) {
            int i = t.indexOf(n.toLowerCase());
            if (i >= 0 && (best == -1 || i < best)) best = i;
        }
        return best;
    }
    
    /**
     * Normalize text for better pattern matching
     */
    private static String normalizeText(String text) {
        if (text == null) return "";
        // Normalize newlines first and preserve them
        String withUnixNewlines = text.replace("\r\n", "\n").replace('\r', '\n');
        // Replace Unicode dashes with ASCII hyphen for pattern matching
        withUnixNewlines = withUnixNewlines.replace('\u2013', '-').replace('\u2014', '-');
        // Replace non-breaking spaces
        withUnixNewlines = withUnixNewlines.replace('\u00A0', ' ');

        // Normalize spacing on each line but keep line structure
        StringBuilder out = new StringBuilder();
        String[] lines = withUnixNewlines.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line != null) {
                // Collapse spaces and tabs but keep meaningful hyphens and numbers/units
                line = line.replaceAll("[ \\t\\f\\u000B\\r]+", " ").trim();
            }
            out.append(line);
            if (i < lines.length - 1) out.append('\n');
        }
        return out.toString().trim();
    }
    
    /**
     * Enhanced frequency conversion
     */
    private static String convertFrequencyEnhanced(String freqStr) {
        freqStr = freqStr.toLowerCase().trim();
        
        // Handle medical abbreviations
        switch (freqStr) {
            case "od": return "Once daily";
            case "bd": return "Twice daily";
            case "td": return "Three times daily";
            case "qid": return "Four times daily";
            case "bid": return "Twice daily";
            case "tid": return "Three times daily";
        }
        
        // Handle numeric and word forms
        if (freqStr.equals("one") || freqStr.equals("once") || freqStr.equals("1")) {
            return "Once daily";
        } else if (freqStr.equals("two") || freqStr.equals("twice") || freqStr.equals("2")) {
            return "Twice daily";
        } else if (freqStr.equals("three") || freqStr.equals("3")) {
            return "Three times daily";
        } else if (freqStr.equals("four") || freqStr.equals("4")) {
            return "Four times daily";
        } else {
            return freqStr + " times daily";
        }
    }
    
    /**
     * Extract doctor information with enhanced patterns
     */
    public static DoctorInfo extractDoctorInfo(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        
        System.out.println("Extracting doctor info from text: " + text);
        DoctorInfo doctorInfo = new DoctorInfo();
        
        // Enhanced doctor name patterns
        Pattern[] doctorPatterns = {
            Pattern.compile("(?:dr\\.?|doctor)\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(?:dr\\.?|doctor)\\s+([A-Z][a-z]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("([A-Z][a-z]+\\s+[A-Z][a-z]+)\\s*(?:md|mbbs|mb|ms)", Pattern.CASE_INSENSITIVE)
        };
        
        for (Pattern pattern : doctorPatterns) {
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                doctorInfo.name = matcher.group(1).trim();
                System.out.println("Found doctor name: " + doctorInfo.name);
                break;
            }
        }
        
        // Extract clinic/hospital
        Pattern[] clinicPatterns = {
            Pattern.compile("(?:clinic|hospital|medical center|health center)\\s*:?\\s*([A-Za-z\\s]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("([A-Za-z\\s]+)\\s*(?:clinic|hospital|medical center)", Pattern.CASE_INSENSITIVE)
        };
        
        for (Pattern pattern : clinicPatterns) {
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                doctorInfo.clinic = matcher.group(1).trim();
                System.out.println("Found clinic: " + doctorInfo.clinic);
                break;
            }
        }
        
        System.out.println("Final doctor info: " + doctorInfo);
        return doctorInfo;
    }
    
    /**
     * Extract diagnosis with enhanced patterns
     */
    public static String extractDiagnosisEnhanced(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        
        System.out.println("Extracting diagnosis from text: " + text);
        
        // Enhanced diagnosis patterns
        String[] diagnosisKeywords = {
            "diagnosis", "dx:", "condition:", "symptoms:", "complaint:", 
            "problem:", "disease:", "disorder:", "syndrome:"
        };
        
        for (String keyword : diagnosisKeywords) {
            Pattern pattern = Pattern.compile(
                keyword + "\\s*:?\\s*([A-Za-z,\\s\\-]+?)(?:\\.|\\n|$)",
                Pattern.CASE_INSENSITIVE
            );
            
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                String diagnosis = matcher.group(1).trim();
                System.out.println("Found diagnosis: " + diagnosis);
                return diagnosis;
            }
        }
        
        return null;
    }
    
    /**
     * Data classes for extracted information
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
        public Double pricePerUnit; // parsed price if present
        
        @Override
        public String toString() {
            return String.format("Medicine: %s, Dose: %s, Frequency: %s", 
                medicineName, dose, frequency);
        }
    }
    
    public static class DoctorInfo {
        public String name;
        public String clinic;
        public String specialization;
        
        @Override
        public String toString() {
            return String.format("Dr. %s (%s)", name, clinic);
        }
    }

    // --- OCR Medicine DTO ---
    public static class OCRMedicine {
        public String name, dose, strength, frequency, form, route, timing, price, durationText;
        public Integer durationDays;
        public Double pricePerUnit;
        public String healthIssue; // for explicit linkage
        public List<String> associatedDiseases = new ArrayList<>();
    }

    public static class OCRResult {
        public String doctor;
        public String clinic;
        public String notes;
        public LocalDate prescriptionDate;
        public List<String> healthIssues = new ArrayList<>();
        public List<OCRMedicine> medicines = new ArrayList<>();
    }

    // === Editable Regex Patterns ===
    private static final Pattern RX_DOCTOR = Pattern.compile("^\\s*Doctor:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RX_CLINIC = Pattern.compile("^\\s*(Clinic|Hospital):\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    // Match "Health Issue:", "Health Issue 1:", "Health Issue 2:", etc.
    private static final Pattern RX_HEALTH_ISSUE = Pattern.compile(
        "^\\s*Health\\s*Issue\\s*(?:\\d+)?:?\\s*(.+)$", 
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern RX_DOSE = Pattern.compile("^\\s*Dose:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RX_ROUTE = Pattern.compile("^\\s*Route:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RX_TIMING = Pattern.compile("^\\s*(Timing|Frequency):\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RX_DURATION = Pattern.compile("^\\s*Duration:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    // Match "Price:", "Price per unit:", "Price/unit:", etc.
    private static final Pattern RX_PRICE = Pattern.compile(
        "^\\s*Price\\s*(?:per\\s*unit|/unit)?:?\\s*[₹$Rs\\.]?\\s*([^\\n]+)$", 
        Pattern.CASE_INSENSITIVE
    );
    // Medicine start line: broader match to catch more medicines
    // Matches: lines starting with a capitalized word that contain strength (500mg, 50mcg)
    // OR end with known form words (Tablet, Capsule, etc.)
    // OR start with a numbered item followed by a capitalized name
    private static final Pattern RX_MED_START = Pattern.compile(
        "^(?:[0-9]+\\.\\s*)?" + // optional number prefix like "1. "
        "(" +
            // Option A: Name followed by strength units
            "(?:[A-Z][A-Za-z\\- ]*?\\b[0-9]+\\s*(?:mg|mcg|g|ml|l|iu|units|%)\\b[^:]*?)" +
            "|" +
            // Option B: Name ending with form keyword  
            "(?:[A-Z][^:]*?(?:Tablet|Inhaler|Capsule|Injection|Syrup|Powder|Liquid|Drops|Cream|Spray|Gel|Ointment|Suspension|Solution|Lozenges?)\\b.*)" +
            "|" +
            // Option C: Single capitalized word that looks like a medicine name (not a label keyword)
            "(?:[A-Z][a-z]{2,}(?:\\s+[A-Z][a-z]{2,})*)" +
        ")$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern RX_FOR_DISEASE = Pattern.compile("^\\s*For\\s+([A-Za-z0-9 ,\\-]+)\\s*[:\\-]?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RX_NOTES = Pattern.compile("^\\s*(?:Notes?|Instructions?):\\s*(.+)$", Pattern.CASE_INSENSITIVE);

    public static OCRResult extractAllFields(String text) {
        OCRResult result = new OCRResult();
        if (text == null || text.trim().isEmpty()) return result;
        String[] lines = normalizeText(text).split("\\n");
        result.healthIssues = new ArrayList<>();
        result.medicines = new ArrayList<>();
        String doctor = null, clinic = null, currentHealthIssue = null;
        OCRMedicine currentMed = null;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim(); if (line.isEmpty()) continue;
            // Remove simple list markers like "1." or bullet dashes
            line = line.replaceFirst("^\\s*(?:[0-9]+\\.|[-*])\\s*", "");
            Matcher m;
            // Doctor
            m = RX_DOCTOR.matcher(line); if (m.find()) { doctor = m.group(1).trim(); System.out.println("[OCR] Doctor: " + doctor); continue; }
            // Clinic/Hospital
            m = RX_CLINIC.matcher(line); if (m.find()) { clinic = m.group(2).trim(); System.out.println("[OCR] Clinic: " + clinic); continue; }
            // Health Issue - match "Health Issue:", "Health Issue 1:", "Health Issue 2:", etc.
            m = RX_HEALTH_ISSUE.matcher(line); 
            if (m.find()) {
                String healthIssueText = m.group(1).trim();
                if (!healthIssueText.isEmpty()) {
                    final String healthIssueKey = healthIssueText;
                    // Accumulate all unique health issues found across lines
                    if (result.healthIssues.stream().noneMatch(s -> s.equalsIgnoreCase(healthIssueKey))) {
                        result.healthIssues.add(healthIssueText);
                        System.out.println("[OCR] Health Issue parsed: " + healthIssueText);
                    }
                    // Also set as current for medicine association
                    currentHealthIssue = healthIssueText;
                }
                continue;
            }
            // Medicine start block
            m = RX_MED_START.matcher(line);
            if (m.find()) {
                // save previous medicine if open
                if (currentMed != null) result.medicines.add(currentMed);
                currentMed = new OCRMedicine();
                String rawLine = line.trim();
                System.out.println("[OCR] Medicine line detected: \"" + rawLine + "\"");
                
                // --- OCR character corrections before strength parsing ---
                // Aggressive fix: replace ALL letter-digit confusions near unit words
                String correctedLine = rawLine;
                // Step 1: Fix common OCR letter→digit confusions adjacent to digits or units
                correctedLine = correctedLine
                    .replaceAll("(?<=[0-9])[Oo](?=[0-9]|\\s*(?:mg|mcg|ml|g)\\b)", "0")
                    .replaceAll("(?<=[0-9])[lI](?=[0-9]|\\s*(?:mg|mcg|ml|g)\\b)", "1")
                    .replaceAll("(?<=[0-9])[Ss](?=[0-9]|\\s*(?:mg|mcg|ml|g)\\b)", "5")
                    .replaceAll("(?<=[0-9])e(?=[0-9]|\\s*(?:mg|mcg|ml|g)\\b)", "0")
                    .replaceAll("(?<=[0-9])[Bb](?=[0-9]|\\s*(?:mg|mcg|ml|g)\\b)", "8")
                    .replaceAll("(?<=[0-9])[Zz](?=[0-9]|\\s*(?:mg|mcg|ml|g)\\b)", "2")
                    .replaceAll("(?<=[0-9])[Gg](?=[0-9]|\\s*(?:mg|mcg|ml|g)\\b)", "6");
                // Step 2: Fix digit-like letters that START a strength token (before other digits/units)
                correctedLine = correctedLine
                    .replaceAll("(?<=\\s)[Oo](?=[0-9]+\\s*(?:mg|mcg|ml|g)\\b)", "0")
                    .replaceAll("(?<=\\s)[Ss](?=[0-9]+\\s*(?:mg|mcg|ml|g)\\b)", "5")
                    .replaceAll("(?<=\\s)[lI](?=[0-9]+\\s*(?:mg|mcg|ml|g)\\b)", "1");
                
                if (!correctedLine.equals(rawLine)) {
                    System.out.println("[OCR] Corrected line: \"" + correctedLine + "\"");
                }
                
                // --- Parse strength from the corrected line ---
                Matcher strengthMatcher = Pattern.compile(
                    "\\b(\\d+\\.?\\d*)\\s*(mg|mcg|g|ml|l|iu|units|%)\\b", 
                    Pattern.CASE_INSENSITIVE).matcher(correctedLine);
                if (strengthMatcher.find()) {
                    currentMed.strength = strengthMatcher.group(1) + strengthMatcher.group(2).toLowerCase();
                    System.out.println("[OCR] Strength parsed: " + currentMed.strength);
                } else {
                    // Broader fallback: any number followed eventually by a unit, allowing OCR noise between
                    Matcher broadMatcher = Pattern.compile(
                        "\\b(\\d+)\\s*\\.?\\s*(\\d*)\\s*(?:[^a-zA-Z0-9])?\\s*(mg|mcg|g|ml|l|iu|units|%)\\b",
                        Pattern.CASE_INSENSITIVE).matcher(correctedLine);
                    if (broadMatcher.find()) {
                        String num = broadMatcher.group(1) + broadMatcher.group(2);
                        currentMed.strength = num + broadMatcher.group(3).toLowerCase();
                        System.out.println("[OCR] Strength (broad fallback): " + currentMed.strength);
                    } else {
                        System.out.println("[OCR] WARNING: No strength found in: \"" + correctedLine + "\"");
                    }
                }
                
                // --- Parse form from the line (e.g. "Tablet", "Capsule", "Inhaler") ---
                Matcher formMatcher = Pattern.compile(
                    "\\b(Tablet|Capsule|Inhaler|Syrup|Injection|Drops|Cream|Spray|Powder|Liquid|Gel|Ointment|Suspension|Solution|Lozenges?)\\b",
                    Pattern.CASE_INSENSITIVE).matcher(rawLine);
                if (formMatcher.find()) {
                    String rawForm = formMatcher.group(1);
                    currentMed.form = rawForm.substring(0, 1).toUpperCase() + rawForm.substring(1).toLowerCase();
                }
                
                // --- Clean base name: remove strength tokens and form words ---
                String cleanName = rawLine
                    .replaceAll("(?i)\\b\\d+\\.?\\d*\\s*(mg|mcg|g|ml|l|iu|units|%)\\b", "")
                    .replaceAll("(?i)\\b(Tablet|Capsule|Inhaler|Syrup|Injection|Drops|Cream|Spray|Powder|Liquid|Gel|Ointment|Suspension|Solution|Lozenges?)s?\\b", "")
                    .replaceAll("\\s+", " ").trim();
                // Remove trailing OCR remnants like "5e" or lone digits at end
                cleanName = cleanName.replaceAll("\\s+\\d+[a-zA-Z]?$", "").trim();
                currentMed.name = cleanName.isEmpty() ? rawLine : cleanName;
                
                currentMed.healthIssue = currentHealthIssue;
                
                // Skip label-like lines that look like medicine names but are actually section headings
                String lowerName = currentMed.name.toLowerCase();
                if (lowerName.equals("medicines") || lowerName.equals("medication") || lowerName.equals("medications") ||
                    lowerName.equals("prescription") || lowerName.equals("doctor") || lowerName.equals("clinic") ||
                    lowerName.equals("patient") || lowerName.equals("date") || lowerName.equals("diagnosis") ||
                    lowerName.equals("follow") || lowerName.equals("signature") || lowerName.equals("notes")) {
                    currentMed = null; // Discard false positive
                    continue;
                }
                continue;
            }
            // Medicine subfields
            if (currentMed != null) {
                // Inline disease tag like: "For Hypothyroidism:"
                m = RX_FOR_DISEASE.matcher(line); if (m.find()) { currentMed.healthIssue = capitalizeWords(m.group(1).trim()); continue; }
                m = RX_DOSE.matcher(line); if (m.find()) { currentMed.dose = m.group(1).trim(); continue; }
                m = RX_ROUTE.matcher(line); if (m.find()) { currentMed.route = m.group(1).trim(); continue; }
                m = RX_TIMING.matcher(line); if (m.find()) { currentMed.timing = m.group(2).trim(); continue; }
                m = RX_DURATION.matcher(line); if (m.find()) {
                    currentMed.durationText = m.group(1).trim();
                    currentMed.durationDays = parseDurationDays(currentMed.durationText);
                    continue; }
                // Price per unit - match "Price:", "Price per unit:", "Price/unit:", etc.
                m = RX_PRICE.matcher(line); 
                if (m.find()) {
                    String priceText = m.group(1).trim();
                    currentMed.price = priceText;
                    
                    try {
                        Matcher num = Pattern.compile("([0-9]+(?:\\.[0-9]{1,2})?)").matcher(priceText);
                        if (num.find()) {
                            currentMed.pricePerUnit = Double.parseDouble(num.group(1));
                        }
                    } catch (Exception e) {
                        System.err.println("[OCR] Error parsing price: " + priceText + " - " + e.getMessage());
                    }
                    continue;
                }
                // Notes/Instructions
                m = RX_NOTES.matcher(line);
                if (m.find()) {
                    String noteText = m.group(1).trim();
                    if (currentMed.dose == null || currentMed.dose.isBlank()) {
                        // Sometimes notes contain dose info
                        Matcher doseMatcher = Pattern.compile("([0-9]+\\s*(?:mg|mcg|g|ml))", Pattern.CASE_INSENSITIVE).matcher(noteText);
                        if (doseMatcher.find()) currentMed.dose = doseMatcher.group(1).trim();
                    }
                    continue;
                }
            }
        }
        if (currentMed != null) result.medicines.add(currentMed);
        result.doctor = doctor;
        result.clinic = clinic;
        if ((result.healthIssues == null || result.healthIssues.isEmpty()) && (result.medicines != null && !result.medicines.isEmpty())) {
            // if no issues and we have medicines, map all to null and prompt for in UI
            for (OCRMedicine med : result.medicines) med.healthIssue = null;
        }
        if (result.doctor == null) System.out.println("[WARN] Doctor not detected");
        if (result.clinic == null) System.out.println("[WARN] Clinic not detected");
        if (result.healthIssues == null || result.healthIssues.isEmpty()) System.out.println("[WARN] No Health Issues detected");
        System.out.println("[OCR] Medicines parsed: " + (result.medicines != null ? result.medicines.size() : 0));
        return result;
    }

    // Helper for duration text
    private static Integer parseDurationDays(String s) {
        if (s == null) return null;
        s = s.toLowerCase();
        Matcher n = Pattern.compile("(\\d+)").matcher(s);
        if (!n.find()) return null;
        int val = Integer.parseInt(n.group(1));
        if (s.contains("month")) return val * 30;
        if (s.contains("week")) return val * 7;
        if (s.contains("day")) return val;
        return null;
    }

    public static class DiseaseMedicineAssignment {
        public String disease;
        public PrescriptionMedicine med;
        public DiseaseMedicineAssignment(String d, PrescriptionMedicine m) { disease = d; med = m; }
    }

    // Extracts each medicine with its target disease (or null/unassigned if ambiguous)
    public static List<DiseaseMedicineAssignment> extractDiseaseMedicinePairs(String ocrText) {
        List<DiseaseMedicineAssignment> out = new ArrayList<>();
        if (ocrText == null || ocrText.trim().isEmpty()) return out;
        String text = normalizeText(ocrText);
        List<String> diseases = extractDiseasesList(text);
        // Split into medicine sections by numbered pattern
        Pattern p = Pattern.compile("(\\d+\\.[^\\n]*\\n(?:[ \\t].*\\n*)*)", Pattern.MULTILINE);
        Matcher m = p.matcher(text.substring(text.toLowerCase().indexOf("medicines:")));
        while (m.find()) {
            String medBlock = m.group(1);
            String diseaseForMed = null;
            // Search up to 2 lines above for 'For [Disease]:' or inline
            Matcher tagMatcher = Pattern.compile("For ([A-Za-z0-9 ,\\-]+)\\s*[:\\-]?", Pattern.CASE_INSENSITIVE).matcher(medBlock);
            if (tagMatcher.find()) diseaseForMed = capitalizeWords(tagMatcher.group(1));
            if (diseaseForMed == null) {
                if (diseases.size()==1) diseaseForMed = diseases.get(0);
            }
            // Parse med fields
            PrescriptionMedicine med = new PrescriptionMedicine();
            String[] lines = medBlock.split("\n");
            StringBuilder medName = new StringBuilder();
            for (String l : lines) {
                if (l.trim().isEmpty()) continue;
                if (l.trim().endsWith("Tablet") || l.trim().endsWith("Inhaler") || l.trim().endsWith("Capsule")) { medName.append(l.trim()); break; }
                if (medName.length()==0) medName.append(l.trim());
            }
            med.setMedicineName(medName.toString());
            for (String l : lines) {
                l = l.trim();
                if (l.toLowerCase().startsWith("dose:")) med.setDose(l.substring(5).trim());
                if (l.toLowerCase().startsWith("route:")) med.setInstructions(l.substring(6).trim());
                if (l.toLowerCase().startsWith("timing:")) med.setFrequency(l.substring(7).trim());
                if (l.toLowerCase().startsWith("duration:")) {
                    String dur = l.substring(9).trim();
                    med.setDurationText(dur);
                    Matcher md = Pattern.compile("(\\d+)").matcher(dur);
                    if (md.find()) med.setDurationDays(dur.toLowerCase().contains("month")?Integer.parseInt(md.group(1))*30:Integer.parseInt(md.group(1)));
                }
                if (l.toLowerCase().startsWith("price:")) {
                    Matcher pr = Pattern.compile("([0-9]+)").matcher(l);
                    if (pr.find()) med.setNotes("pricePerUnit="+pr.group(1));
                }
            }
            out.add(new DiseaseMedicineAssignment(diseaseForMed, med)); // diseaseForMed may be null if ambiguous, flag for review
        }
        return out;
    }
}

