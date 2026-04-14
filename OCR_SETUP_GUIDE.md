# OCR Setup Guide - Tesseract Integration

## Current Status ✅

### What's Working:
- ✅ Tesseract OCR installed on Windows (`C:\Program Files\Tesseract-OCR\tesseract.exe`)
- ✅ OCRUtil with fallback handling (no compilation errors)
- ✅ SimpleOCRUtil for pattern matching (works without Tess4J)
- ✅ Test utility confirms everything is set up correctly

### What Needs Tess4J:
- Full OCR text extraction from images
- Integration with prescription scanning

## Option 1: Fix Tess4J Dependency (Recommended)

### Step 1: Check Maven Dependencies
The Tess4J dependency is in `pom.xml` but may not be resolved. Try:

```bash
# If you have Maven installed
mvn clean compile
mvn dependency:resolve

# Or refresh your IDE's Maven dependencies
```

### Step 2: Manual Tess4J JAR Download
If Maven isn't working, download manually:

1. Go to: https://github.com/nguyenq/tess4j/releases
2. Download `tess4j-5.9.0.jar`
3. Place in `lib/` folder
4. Add to classpath in your IDE

### Step 3: Verify Installation
Run the test again:
```bash
java -cp ".;../../../target/classes;lib/tess4j-5.9.0.jar" com.mediscan.util.TesseractTestUtil
```

## Option 2: Use SimpleOCRUtil (Current Working Solution)

The `SimpleOCRUtil` works without Tess4J and provides:

### Features:
- ✅ Extract doctor names from text
- ✅ Extract medicine names and dosages
- ✅ Parse frequency patterns
- ✅ Extract diagnosis information
- ✅ Pattern matching for prescriptions

### Usage Example:
```java
// Extract from manual text input
String prescriptionText = "Dr. Smith\nParacetamol 500mg\nTake 2 times daily\nFor 7 days";

String doctor = SimpleOCRUtil.extractDoctorName(prescriptionText);
SimpleOCRUtil.ExtractedMedicineInfo[] medicines = 
    SimpleOCRUtil.extractMedicines(prescriptionText);

// Results:
// doctor = "Smith"
// medicines[0].medicineName = "Paracetamol"
// medicines[0].dose = "500mg"
// medicines[0].frequency = "2 times daily"
```

## Option 3: Hybrid Approach (Best of Both)

Use both utilities:

```java
public class PrescriptionOCRService {
    
    public ExtractedPrescriptionData extractFromImage(byte[] imageData) {
        OCRUtil ocr = OCRUtil.getInstance();
        
        if (ocr.isOCRAvailable()) {
            // Use full OCR
            String text = ocr.extractText(imageData, "image/png");
            return extractFromText(text);
        } else {
            // Fallback to manual input
            return null; // Prompt user to enter text manually
        }
    }
    
    public ExtractedPrescriptionData extractFromText(String text) {
        // Use SimpleOCRUtil for pattern matching
        String doctor = SimpleOCRUtil.extractDoctorName(text);
        String diagnosis = SimpleOCRUtil.extractDiagnosis(text);
        SimpleOCRUtil.ExtractedMedicineInfo[] medicines = 
            SimpleOCRUtil.extractMedicines(text);
            
        return new ExtractedPrescriptionData(doctor, diagnosis, medicines);
    }
}
```

## Testing Your Setup

### Test 1: Basic Pattern Matching
```java
String testText = "Dr. John Smith\nParacetamol 500mg\nTake 2 times daily\nFor 7 days";
SimpleOCRUtil.ExtractedMedicineInfo[] medicines = SimpleOCRUtil.extractMedicines(testText);
System.out.println("Found " + medicines.length + " medicines");
```

### Test 2: With Image (if Tess4J works)
```java
// Load an image file
File imageFile = new File("prescription.png");
BufferedImage image = ImageIO.read(imageFile);

// Convert to byte array
ByteArrayOutputStream baos = new ByteArrayOutputStream();
ImageIO.write(image, "png", baos);
byte[] imageData = baos.toByteArray();

// Extract text
OCRUtil ocr = OCRUtil.getInstance();
if (ocr.isOCRAvailable()) {
    String text = ocr.extractText(imageData, "image/png");
    System.out.println("Extracted: " + text);
}
```

## Integration with Prescription System

### In AddEditPrescriptionDialog:
```java
// Upload image button
uploadButton.addActionListener(e -> {
    JFileChooser chooser = new JFileChooser();
    if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
        File imageFile = chooser.getSelectedFile();
        
        // Try OCR extraction
        PrescriptionOCRService service = new PrescriptionOCRService();
        ExtractedPrescriptionData data = service.extractFromImage(imageFile);
        
        if (data != null) {
            // Auto-fill form
            doctorField.setText(data.getDoctorName());
            diagnosisField.setText(data.getDiagnosis());
            // Add medicines to list
        } else {
            // Show manual input dialog
            showManualInputDialog();
        }
    }
});
```

## Troubleshooting

### Tess4J Not Found
- **Problem**: `net.sourceforge.tess4j.Tesseract` not found
- **Solution**: Download Tess4J JAR manually or fix Maven

### Tesseract Data Path Error
- **Problem**: "Could not initialize Tesseract OCR"
- **Solution**: Verify Tesseract installation path in `OCRUtil.java`

### Pattern Matching Issues
- **Problem**: Medicines not extracted correctly
- **Solution**: Adjust regex patterns in `SimpleOCRUtil.java`

## Next Steps

1. **Immediate**: Use `SimpleOCRUtil` for manual text input
2. **Short-term**: Fix Tess4J dependency for full OCR
3. **Long-term**: Build prescription scanning UI

## Files Created

- ✅ `OCRUtil.java` - Full OCR with Tess4J (fallback handling)
- ✅ `SimpleOCRUtil.java` - Pattern matching without Tess4J
- ✅ `TesseractTestUtil.java` - Test utility
- ✅ This guide

## Summary

You have a working OCR system! The `SimpleOCRUtil` provides prescription text parsing without requiring Tess4J. When you fix the Tess4J dependency, you'll get full image-to-text OCR capabilities.

**Current Status**: Ready to use with manual text input
**Next Goal**: Fix Tess4J for image scanning

