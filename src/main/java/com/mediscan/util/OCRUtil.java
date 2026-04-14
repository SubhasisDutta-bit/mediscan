package com.mediscan.util;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

/**
 * OCR utility for extracting text from prescription images
 * Uses Tesseract OCR to scan handwritten or printed prescription text
 * Provides smart extraction of medicine names, dosages, and frequencies
 * 
 * Note: This version includes fallback handling for Tess4J dependency issues
 */
public class OCRUtil {
    
    private static Object tesseract; // Use Object to avoid compilation errors
    private static OCRUtil instance;
    private static boolean tesseractAvailable = false;
    
    private OCRUtil() {
        initializeTesseract();
    }
    
    private void initializeTesseract() {
        try {
            // Try to load Tesseract classes dynamically
            Class<?> tesseractClass = Class.forName("net.sourceforge.tess4j.Tesseract");
            
            tesseract = tesseractClass.getDeclaredConstructor().newInstance();
            
            // Configure Tesseract data path
            String os = System.getProperty("os.name").toLowerCase();
            String dataPath;
            
            if (os.contains("win")) {
                dataPath = "C:\\Program Files\\Tesseract-OCR\\tessdata";
            } else if (os.contains("mac")) {
                dataPath = "/usr/local/share/tessdata";
            } else {
                dataPath = "/usr/share/tesseract/tessdata";
            }
            
            // Set data path using reflection
            tesseractClass.getMethod("setDatapath", String.class).invoke(tesseract, dataPath);
            tesseractClass.getMethod("setLanguage", String.class).invoke(tesseract, "eng");
            
            tesseractAvailable = true;
            System.out.println("Tesseract OCR initialized successfully with data path: " + dataPath);
            
        } catch (Exception e) {
            System.err.println("Warning: Could not initialize Tesseract OCR: " + e.getMessage());
            System.err.println("OCR features will be disabled. Tess4J dependency may be missing.");
            tesseractAvailable = false;
        }
    }
    
    public static OCRUtil getInstance() {
        if (instance == null) {
            instance = new OCRUtil();
        }
        return instance;
    }
    
    /**
     * Perform OCR on a prescription image and extract text
     */
    public String extractText(byte[] imageData, String mimeType) {
        if (!tesseractAvailable || tesseract == null) {
            throw new IllegalStateException("Tesseract OCR is not available. Please ensure Tess4J dependency is included.");
        }
        
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(imageData));
            if (image == null) {
                throw new IllegalArgumentException("image == null!");
            }
            
            // Perform OCR using reflection
            Class<?> tesseractClass = tesseract.getClass();
            String text = (String) tesseractClass.getMethod("doOCR", BufferedImage.class).invoke(tesseract, image);
            
            return text;
            
        } catch (Exception e) {
            throw new RuntimeException("OCR processing failed: " + e.getMessage(), e);
        }
    }
    
    /**
     * Check if OCR is available
     */
    public boolean isOCRAvailable() {
        return tesseractAvailable;
    }
    
    /**
     * Extract medicine information from scanned text
     * Uses pattern matching to identify medicine names, dosages, and frequencies
     */
    public ExtractedMedicineInfo[] extractMedicines(String ocrText) {
        List<ExtractedMedicineInfo> medicines = new ArrayList<>();
        
        // Clean up the text - remove extra whitespace
        String cleanedText = ocrText.replaceAll("\\s+", " ");
        
        // Pattern 1: Medicine name followed by dosage
        // Example: "Paracetamol 500mg" or "Amoxicillin 250mg"
        Pattern medicinePattern = Pattern.compile(
            "([A-Za-z]+(?:\\s+[A-Za-z]+)*)\\s*" +  // Medicine name
            "([0-9]+\\s*(?:mg|mcg|g|ml|l|%))?",      // Dosage
            Pattern.CASE_INSENSITIVE
        );
        
        // Pattern 2: Frequency extraction
        // Examples: "2 times daily", "Once a day", "3 times a day", "QID", "TID", "BID"
        Pattern frequencyPattern = Pattern.compile(
            "(?:take\\s+)?" +
            "([0-9]+|one|once|twice|three|four|fifteen|thirty)\\s*" +
            "(?:times?\\s*)?(?:daily|a day|per day|day|day)?",
            Pattern.CASE_INSENSITIVE
        );
        
        // Split text into lines for processing
        String[] lines = cleanedText.split("\\n");
        
        ExtractedMedicineInfo currentMedicine = null;
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            
            // Check if this line contains a medicine name
            Matcher medMatcher = medicinePattern.matcher(line);
            if (medMatcher.find()) {
                String name = medMatcher.group(1);
                String dosage = medMatcher.group(2);
                
                currentMedicine = new ExtractedMedicineInfo();
                currentMedicine.medicineName = name;
                currentMedicine.dose = dosage != null ? dosage : "";
                
                medicines.add(currentMedicine);
            }
            
            // Check for frequency
            Matcher freqMatcher = frequencyPattern.matcher(line);
            if (freqMatcher.find() && currentMedicine != null) {
                String freqStr = freqMatcher.group(1).toLowerCase();
                String frequency = convertFrequency(freqStr);
                currentMedicine.frequency = frequency;
            }
            
            // Additional patterns for duration
            Pattern durationPattern = Pattern.compile(
                "(?:for|take for)\\s*([0-9]+)\\s*(days?|weeks?)",
                Pattern.CASE_INSENSITIVE
            );
            Matcher durMatcher = durationPattern.matcher(line);
            if (durMatcher.find() && currentMedicine != null) {
                int days = Integer.parseInt(durMatcher.group(1));
                currentMedicine.durationDays = days;
            }
        }
        
        return medicines.toArray(new ExtractedMedicineInfo[0]);
    }
    
    private String convertFrequency(String freqStr) {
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
     * Extract doctor name from OCR text
     */
    public String extractDoctorName(String ocrText) {
        // Pattern: "Dr. Smith" or "Doctor Name"
        Pattern doctorPattern = Pattern.compile(
            "(?:dr\\.?|doctor)\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)",
            Pattern.CASE_INSENSITIVE
        );
        
        Matcher matcher = doctorPattern.matcher(ocrText);
        if (matcher.find()) {
            return matcher.group(1);
        }
        
        return null;
    }
    
    /**
     * Extract diagnosis from OCR text
     */
    public String extractDiagnosis(String ocrText) {
        // Look for common diagnosis keywords
        String[] diagnosisKeywords = {"diagnosis", "dx:", "condition:", "symptoms:"};
        
        for (String keyword : diagnosisKeywords) {
            Pattern pattern = Pattern.compile(
                keyword + "\\s*:?\\s*([A-Za-z,\\s]+)",
                Pattern.CASE_INSENSITIVE
            );
            
            Matcher matcher = pattern.matcher(ocrText);
            if (matcher.find()) {
                return matcher.group(1).trim();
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
    }
}

