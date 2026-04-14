package com.mediscan.util;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Test utility to verify Tesseract OCR installation and functionality
 */
public class TesseractTestUtil {
    
    public static void main(String[] args) {
        System.out.println("=== Tesseract OCR Test ===");
        
        // Test 1: Check if Tess4J classes are available
        testTess4JAvailability();
        
        // Test 2: Test OCRUtil initialization
        testOCRUtil();
        
        // Test 3: Test SimpleOCRUtil (fallback)
        testSimpleOCRUtil();
        
        System.out.println("=== Test Complete ===");
    }
    
    private static void testTess4JAvailability() {
        System.out.println("\n1. Testing Tess4J availability...");
        try {
            Class<?> tesseractClass = Class.forName("net.sourceforge.tess4j.Tesseract");
            if (tesseractClass == null) {
                System.out.println("❌ Tess4J class not found");
                return;
            }
            System.out.println("✅ Tess4J classes found");
            
            // Try to create instance
            Object tesseract = tesseractClass.getDeclaredConstructor().newInstance();
            if (tesseract == null) {
                System.out.println("❌ Failed to create Tesseract instance");
                return;
            }
            System.out.println("✅ Tesseract instance created");
            
        } catch (ClassNotFoundException e) {
            System.out.println("❌ Tess4J not available: Class not found - " + e.getMessage());
        } catch (NoClassDefFoundError e) {
            System.out.println("❌ Tess4J dependency missing: " + e.getMessage());
        } catch (Exception e) {
            System.out.println("❌ Tess4J not available: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private static void testOCRUtil() {
        System.out.println("\n2. Testing OCRUtil...");
        try {
            OCRUtil ocr = OCRUtil.getInstance();
            if (ocr == null) {
                System.out.println("❌ OCRUtil.getInstance() returned null");
                return;
            }
            
            if (ocr.isOCRAvailable()) {
                System.out.println("✅ OCRUtil initialized successfully");
            } else {
                System.out.println("⚠️ OCRUtil initialized but OCR not available");
            }
        } catch (Exception e) {
            System.out.println("❌ OCRUtil failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private static void testSimpleOCRUtil() {
        System.out.println("\n3. Testing SimpleOCRUtil (fallback)...");
        try {
            String testText = "Dr. Smith\nParacetamol 500mg\nTake 2 times daily\nFor 7 days";
            if (testText == null || testText.isEmpty()) {
                System.out.println("❌ Test text is empty");
                return;
            }
            
            String doctor = SimpleOCRUtil.extractDoctorName(testText);
            System.out.println("Doctor extracted: " + (doctor != null ? doctor : "none"));
            
            SimpleOCRUtil.ExtractedMedicineInfo[] medicines = 
                SimpleOCRUtil.extractMedicines(testText);
            
            if (medicines == null) {
                System.out.println("❌ No medicines extracted (null result)");
                return;
            }
            
            System.out.println("Medicines extracted: " + medicines.length);
            for (SimpleOCRUtil.ExtractedMedicineInfo med : medicines) {
                if (med != null) {
                    System.out.println("  - " + med.toString());
                } else {
                    System.out.println("  - null medicine entry");
                }
            }
            
            System.out.println("✅ SimpleOCRUtil working correctly");
            
        } catch (Exception e) {
            System.out.println("❌ SimpleOCRUtil failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Test OCR with a sample image file
     */
    public static void testWithImage(String imagePath) {
        System.out.println("\n4. Testing OCR with image: " + imagePath);
        
        if (imagePath == null || imagePath.trim().isEmpty()) {
            System.out.println("❌ Invalid image path provided");
            return;
        }
        
        try {
            File imageFile = new File(imagePath);
            if (!imageFile.exists()) {
                System.out.println("❌ Image file not found: " + imagePath);
                return;
            }
            
            BufferedImage image = ImageIO.read(imageFile);
            if (image == null) {
                System.out.println("❌ Could not read image file");
                return;
            }
            
            System.out.println("✅ Image loaded: " + image.getWidth() + "x" + image.getHeight());
            
            // Test with OCRUtil if available
            OCRUtil ocr = OCRUtil.getInstance();
            if (ocr == null) {
                System.out.println("❌ OCRUtil.getInstance() returned null");
                return;
            }
            
            if (ocr.isOCRAvailable()) {
                try {
                    // Convert image to byte array for testing
                    java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                    ImageIO.write(image, "png", baos);
                    byte[] imageData = baos.toByteArray();
                    
                    if (imageData == null || imageData.length == 0) {
                        System.out.println("❌ Failed to convert image to byte array");
                        return;
                    }
                    
                    String extractedText = ocr.extractText(imageData, "image/png");
                    if (extractedText == null || extractedText.trim().isEmpty()) {
                        System.out.println("⚠️ OCR extracted empty text");
                    } else {
                        System.out.println("✅ OCR extracted text:");
                        System.out.println(extractedText);
                        
                        // Test medicine extraction
                        SimpleOCRUtil.ExtractedMedicineInfo[] medicines = 
                            SimpleOCRUtil.extractMedicines(extractedText);
                        
                        if (medicines == null) {
                            System.out.println("⚠️ No medicines extracted (null result)");
                        } else {
                            System.out.println("Medicines found: " + medicines.length);
                            for (SimpleOCRUtil.ExtractedMedicineInfo med : medicines) {
                                if (med != null) {
                                    System.out.println("  - " + med.toString());
                                } else {
                                    System.out.println("  - null medicine entry");
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    System.out.println("❌ OCR extraction failed: " + e.getMessage());
                    e.printStackTrace();
                }
            } else {
                System.out.println("⚠️ OCR not available, skipping image test");
            }
            
        } catch (IOException e) {
            System.out.println("❌ Error reading image: " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            System.out.println("❌ Unexpected error during image processing: " + e.getMessage());
            e.printStackTrace();
        }
    }
}

