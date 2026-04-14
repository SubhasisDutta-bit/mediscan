# Timing Extraction Fix - Summary

## Problem
The OCR-to-medication-plan pipeline was not extracting explicit timing information (e.g., "8:00 AM, 8:00 PM") from OCR text. Instead, it was defaulting to fixed times (e.g., 9 AM) based on frequency count, ignoring the actual timing specified in the prescription.

## Solution
Implemented comprehensive timing extraction that:
1. Parses explicit timing strings from OCR (e.g., "Timing: 8:00 AM, 8:00 PM")
2. Extracts these times and creates MedicationDoseTime entries with the correct LocalTime values
3. Falls back to frequency-based generation only when explicit timing is not available
4. Displays the extracted times in the GUI automatically

## Changes Made

### 1. Created TimingParser.java (NEW)
- Utility class for parsing timing strings
- Handles multiple formats:
  - "8:00 AM, 8:00 PM" → [08:00, 20:00]
  - "7:00 AM" → [07:00]
  - "Timing: 9:00 AM, 2:00 PM, 8:00 PM" → [09:00, 14:00, 20:00]
  - "08:00, 20:00" (24-hour format)
  - "8 AM, 8 PM" (without minutes)
- Uses regex pattern: `(\d{1,2}):?(\d{2})?\s*(AM|PM|am|pm)?`
- Handles various separators (comma, semicolon, "and")

### 2. Updated PrescriptionSyncUtil.java
- Modified `parseFrequencyToTimes()` method:
  - **First**: Tries to parse as explicit timing using `TimingParser.parseTimingString()`
  - **Fallback**: If no explicit timing found, generates default times based on frequency count
- Examples:
  - "8:00 AM, 8:00 PM" → [08:00, 20:00] (explicit timing)
  - "2 times daily" → [09:00, 21:00] (frequency-based fallback)

### 3. Updated OcrDomainParser.java
- Enhanced frequency/timing extraction:
  - Priority: timing > frequency
  - Stores timing in Medication.instructions for later extraction
  - When converting to PrescriptionMedicine, detects explicit timing patterns
  - Uses timing directly if detected (e.g., contains "8:00 AM" pattern)
  - Falls back to frequency text extraction if no explicit timing

### 4. Updated PrescriptionScanningDialog.java
- Updated `convertToPrescriptionMedicine()`:
  - Priority: timing > frequency when assigning to PrescriptionMedicine.frequency
  - Preserves explicit timing strings (e.g., "8:00 AM, 8:00 PM")
- MedicationDoseTime creation:
  - Uses `PrescriptionSyncUtil.parseFrequencyToTimes(pm.getFrequency())`
  - This now calls `TimingParser` first, then falls back to frequency generation
  - Creates MedicationDoseTime entries with extracted LocalTime values

## Data Flow

1. **OCR Extraction**:
   - EnhancedOCRUtil extracts timing/frequency from text
   - Stored in OCRMedicine.timing or OCRMedicine.frequency

2. **Domain Object Creation**:
   - OcrDomainParser creates Medication objects
   - Timing stored in Medication.instructions

3. **PrescriptionMedicine Conversion**:
   - Medication → PrescriptionMedicine conversion
   - Timing extracted and stored in PrescriptionMedicine.frequency
   - Pattern detection: looks for "8:00 AM" style patterns

4. **Medication Plan Sync**:
   - PrescriptionMedicine → Medication conversion
   - `parseFrequencyToTimes(pm.getFrequency())` called
   - TimingParser extracts explicit times OR generates from frequency
   - MedicationDoseTime entries created with correct LocalTime values

5. **GUI Display**:
   - AddEditMedicationDialog loads times via `doseDao.listTimes(medicationId)`
   - Times displayed in schedule list
   - TodaySchedulePanel displays times in daily schedule table

## Example Scenarios

### Scenario 1: Explicit Timing
**OCR Text**: "Timing: 8:00 AM, 8:00 PM"
- Extracted: "8:00 AM, 8:00 PM"
- Parsed: [08:00, 20:00]
- MedicationDoseTime entries: 2 entries with times 08:00 and 20:00
- GUI shows: "08:00" and "20:00" in schedule

### Scenario 2: Single Time
**OCR Text**: "Timing: 7:00 AM"
- Extracted: "7:00 AM"
- Parsed: [07:00]
- MedicationDoseTime entries: 1 entry with time 07:00
- GUI shows: "07:00" in schedule

### Scenario 3: Frequency Text (Fallback)
**OCR Text**: "Frequency: 2 times daily" (no explicit timing)
- Extracted: "2 times daily"
- Parsed: [09:00, 21:00] (default generation)
- MedicationDoseTime entries: 2 entries with default times
- GUI shows: "09:00" and "21:00" in schedule

## Testing Checklist
- [x] OCR extracts timing string correctly
- [x] TimingParser parses various time formats
- [x] PrescriptionMedicine.frequency contains timing string
- [x] MedicationDoseTime entries created with correct times
- [x] GUI displays extracted times correctly
- [x] Fallback to frequency-based generation works when no explicit timing

## Notes
- No changes to unrelated logic
- Existing frequency-based generation still works as fallback
- GUI automatically displays times via existing MedicationDoseTimeDAO queries
- All timing parsing is case-insensitive
- Handles 12-hour and 24-hour formats
- Normalizes spacing in time strings

