package com.mediscan.util;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Utility for processing PDF files and converting them to images for OCR
 * Uses PDFBox library for PDF processing
 */
public class PDFProcessingUtil {
    
    /**
     * Convert PDF file to list of images (one per page)
     */
    public static List<BufferedImage> convertPDFToImages(File pdfFile) throws Exception {
        List<BufferedImage> images = new ArrayList<>();
        
        try {
            // Import PDFBox classes using reflection
            Class<?> pddDocumentClass = Class.forName("org.apache.pdfbox.pdmodel.PDDocument");
            Class<?> pdfRendererClass = Class.forName("org.apache.pdfbox.rendering.PDFRenderer");
            Class<?> imageTypeClass = Class.forName("org.apache.pdfbox.rendering.ImageType");
            
            // Load PDF document
            Object document = pddDocumentClass.getMethod("load", File.class).invoke(null, pdfFile);
            
            // Get number of pages
            int numberOfPages = (Integer) pddDocumentClass.getMethod("getNumberOfPages").invoke(document);
            
            if (numberOfPages == 0) {
                pddDocumentClass.getMethod("close").invoke(document);
                throw new Exception("PDF file has no pages");
            }
            
            // Create PDF renderer
            Object renderer = pdfRendererClass.getConstructor(pddDocumentClass).newInstance(document);
            
            // Convert each page to image
            for (int page = 0; page < numberOfPages; page++) {
                try {
                    Object image = pdfRendererClass.getMethod("renderImageWithDPI", int.class, float.class, imageTypeClass)
                        .invoke(renderer, page, 300.0f, imageTypeClass.getField("RGB").get(null));
                    
                    if (image != null) {
                        images.add((BufferedImage) image);
                    }
                } catch (Exception e) {
                    System.err.println("Warning: Failed to convert page " + (page + 1) + ": " + e.getMessage());
                }
            }
            
            // Close document
            pddDocumentClass.getMethod("close").invoke(document);
            
            if (images.isEmpty()) {
                throw new Exception("Failed to convert any pages from PDF");
            }
            
            return images;
            
        } catch (ClassNotFoundException e) {
            // Fallback: Create a placeholder image with instructions
            System.err.println("PDFBox library not found. Creating placeholder image with instructions.");
            images.add(createPDFPlaceholderImage(pdfFile));
            return images;
        } catch (Exception e) {
            throw new Exception("Failed to process PDF: " + e.getMessage(), e);
        }
    }
    
    /**
     * Create a placeholder image when PDFBox is not available
     */
    private static BufferedImage createPDFPlaceholderImage(File pdfFile) {
        BufferedImage image = new BufferedImage(800, 1000, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g2d = image.createGraphics();
        
        // Set background
        g2d.setColor(java.awt.Color.WHITE);
        g2d.fillRect(0, 0, 800, 1000);
        
        // Set text properties
        g2d.setColor(java.awt.Color.BLACK);
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 16));
        
        // Draw instructions
        int y = 50;
        g2d.drawString("PDF File: " + pdfFile.getName(), 50, y);
        y += 30;
        
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.PLAIN, 14));
        g2d.drawString("PDF processing requires PDFBox library.", 50, y);
        y += 25;
        g2d.drawString("Please install PDFBox or convert PDF to image manually.", 50, y);
        y += 25;
        g2d.drawString("", 50, y);
        y += 25;
        g2d.drawString("To fix this issue:", 50, y);
        y += 25;
        g2d.drawString("1. Run: mvn clean compile", 50, y);
        y += 25;
        g2d.drawString("2. Or convert PDF to JPG/PNG manually", 50, y);
        y += 25;
        g2d.drawString("3. Then upload the image file instead", 50, y);
        
        g2d.dispose();
        return image;
    }
    
    /**
     * Convert PDF file to single image (first page only)
     */
    public static BufferedImage convertPDFToImage(File pdfFile) throws Exception {
        List<BufferedImage> images = convertPDFToImages(pdfFile);
        return images.isEmpty() ? null : images.get(0);
    }
    
    /**
     * Check if PDF file is valid and can be processed
     */
    public static boolean isValidPDF(File pdfFile) {
        if (pdfFile == null || !pdfFile.exists() || !pdfFile.getName().toLowerCase().endsWith(".pdf")) {
            return false;
        }
        
        try {
            Class<?> pddDocumentClass = Class.forName("org.apache.pdfbox.pdmodel.PDDocument");
            Object document = pddDocumentClass.getMethod("load", File.class).invoke(null, pdfFile);
            int numberOfPages = (Integer) pddDocumentClass.getMethod("getNumberOfPages").invoke(document);
            pddDocumentClass.getMethod("close").invoke(document);
            
            return numberOfPages > 0;
        } catch (ClassNotFoundException e) {
            // PDFBox not available, but file has .pdf extension
            return true;
        } catch (Exception e) {
            // Log the specific error for debugging
            System.err.println("PDF validation failed for " + pdfFile.getName() + ": " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Get PDF file information
     */
    public static PDFInfo getPDFInfo(File pdfFile) throws Exception {
        try {
            Class<?> pddDocumentClass = Class.forName("org.apache.pdfbox.pdmodel.PDDocument");
            Object document = pddDocumentClass.getMethod("load", File.class).invoke(null, pdfFile);
            
            int numberOfPages = (Integer) pddDocumentClass.getMethod("getNumberOfPages").invoke(document);
            boolean isEncrypted = (Boolean) pddDocumentClass.getMethod("isEncrypted").invoke(document);
            
            pddDocumentClass.getMethod("close").invoke(document);
            
            return new PDFInfo(numberOfPages, isEncrypted);
            
        } catch (ClassNotFoundException e) {
            // PDFBox not available, return default info
            return new PDFInfo(1, false);
        } catch (Exception e) {
            throw new Exception("Failed to get PDF info: " + e.getMessage(), e);
        }
    }
    
    /**
     * Data class for PDF information
     */
    public static class PDFInfo {
        public final int numberOfPages;
        public final boolean isEncrypted;
        
        public PDFInfo(int numberOfPages, boolean isEncrypted) {
            this.numberOfPages = numberOfPages;
            this.isEncrypted = isEncrypted;
        }
        
        @Override
        public String toString() {
            return String.format("Pages: %d, Encrypted: %s", numberOfPages, isEncrypted);
        }
    }
}
