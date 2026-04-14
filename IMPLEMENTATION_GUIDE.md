# Medication Safety Warnings & Cost Tracking Implementation Guide

## Overview
This guide documents the implementation of two major features:
1. **Medication Safety Warnings** - Checks for dangerous drug interactions and duplicates
2. **Cost Tracking & Money Spent** - Tracks medication prices and displays cost summaries

## Files Created/Modified

### New Files Created

#### 1. `src/main/java/com/mediscan/util/DrugSafetyUtil.java`
**Purpose**: Drug safety checking utility with interaction rules and duplicate detection.

**Key Features**:
- Hardcoded list of known dangerous drug interactions (Ibuprofen + Warfarin, Aspirin + Warfarin, etc.)
- Case-insensitive drug name normalization
- Duplicate detection
- Color-coded warnings by severity (ERROR, WARNING, INFO)
- HTML-formatted warning messages
- Entry points for future API integration (TODO comments included)

**Usage Example**:
```java
List<DrugWarning> warnings = DrugSafetyUtil.checkMedications(medicationNames);
String html = DrugSafetyUtil.formatWarningsAsHTML(warnings);
```

#### 2. `src/main/java/com/mediscan/util/MedicationCostUtil.java`
**Purpose**: Medication cost calculations and formatting.

**Key Features**:
- Daily, weekly, monthly cost calculations
- Custom time period calculations
- Currency formatting (₹ by default, configurable)
- Cost breakdown generation
- Works with dose times per day

**Usage Example**:
```java
MedicationCostUtil costUtil = new MedicationCostUtil();
Double monthlyCost = costUtil.calculateMonthlyCost(medication, doseTimesPerDay);
String formatted = costUtil.formatCost(monthlyCost); // "₹1,500.00"
```

#### 3. `src/main/java/com/mediscan/view/DrugSafetySummaryCard.java`
**Purpose**: Dashboard card displaying drug safety warnings.

**Features**:
- Shows warnings for active medications
- Color-coded by severity (red for errors, orange for warnings)
- Updates automatically when medications change

#### 4. `src/main/java/com/mediscan/view/CostSummaryCard.java`
**Purpose**: Dashboard card displaying medication cost summaries.

**Features**:
- Monthly cost calculation
- Per-medication breakdown
- Only shows medications with price information

#### 5. `sql/AddMedicationPrice.sql`
**Purpose**: Database migration to add price_per_unit column.

### Files Modified

#### 1. `src/main/java/com/mediscan/model/Medication.java`
**Changes**:
- Added `pricePerUnit` field (Double)
- Added getter/setter for price field

#### 2. `src/main/java/com/mediscan/dao/MedicationDAO.java`
**Changes**:
- Updated all SQL queries to include `price_per_unit` column
- Updated `insert`, `update`, `bind`, and `map` methods to handle price field

#### 3. `src/main/java/com/mediscan/view/AddEditMedicationDialog.java`
**Changes**:
- Added `txtPrice` field for price input
- Added `warningsPanel` and `lblWarnings` for displaying safety warnings
- Added real-time safety checking when drug name changes
- Updated `load()` method to load price
- Updated `onSave()` method to save price
- Added `checkDrugSafety()` method
- Warning panel appears automatically when issues are detected

#### 4. `src/main/java/com/mediscan/view/MedicationPanel.java`
**Changes**:
- Added "Price/Unit" and "Monthly Cost" columns to table
- Updated table model to display cost information
- Real-time cost calculation based on dose times

#### 5. `src/main/java/com/mediscan/view/DashboardPanel.java`
**Changes**:
- Replaced placeholder cards with real `DrugSafetySummaryCard` and `CostSummaryCard`
- Added reload logic for new cards
- Integrated safety and cost display

## Database Schema Changes

Run the migration script:
```sql
ALTER TABLE medication ADD COLUMN IF NOT EXISTS price_per_unit DECIMAL(10,2);
```

**Migration File**: `sql/AddMedicationPrice.sql`

## How It Works

### Drug Safety System

1. **Interaction Rules**: Stored in `DrugSafetyUtil.INTERACTION_MAP`
   - Currently includes: Ibuprofen+Warfarin, Aspirin+Warfarin, ACE inhibitors+potassium-sparing diuretics, etc.
   - Easy to expand with more rules

2. **Checking Process**:
   - When user enters/edits a medication name, `checkDrugSafety()` is called
   - Retrieves all existing medications for the member
   - Checks current medication against existing medications for interactions
   - Checks for duplicates (case-insensitive)
   - Displays warnings in real-time

3. **Warning Display**:
   - Shows in `AddEditMedicationDialog` above the form fields
   - Color-coded (red for ERROR, orange for WARNING, blue for INFO)
   - HTML-formatted for readability

### Cost Tracking System

1. **Price Input**: 
   - Users can enter price per unit when adding/editing medications
   - Field is optional (nullable in database)

2. **Cost Calculation**:
   - Daily cost = price_per_unit × times_per_day
   - Monthly cost = daily_cost × 30
   - Weekly cost = daily_cost × 7

3. **Display Locations**:
   - **Dashboard**: Shows total monthly cost and safety warnings
   - **Medication Panel**: Table shows price/unit and monthly cost per medication
   - **Add/Edit Dialog**: Shows warnings in real-time

4. **Currency**:
   - Default: ₹ (Indian Rupee)
   - Configurable via `MedicationCostUtil` constructor

## Example Usage

### Scenario 1: Dangerous Interaction Detected

User tries to add "Warfarin" when "Ibuprofen" already exists:
- Warning appears: "Ibuprofen + Warfarin: Major bleeding risk. Check with healthcare provider."
- Shown in red (ERROR severity)

### Scenario 2: Duplicate Medication

User tries to add "Paracetamol" again:
- Warning appears: "Duplicate paracetamol detected (appears 2 times)"
- Shown in orange (WARNING severity)

### Scenario 3: Cost Tracking

User enters medication:
- Name: "Ibuprofen"
- Price per unit: ₹10
- Dose times: 2 per day
- Monthly cost displayed: ₹600 (₹10 × 2 × 30 days)

## Future Enhancements

### Drug Safety
1. **API Integration**: Connect to external drug interaction databases
   - FDA Drug Interaction API
   - DrugBank API
   - Integrate via `DrugSafetyUtil.checkWithExternalAPI()`

2. **Enhanced Rules**:
   - More interaction pairs
   - Pregnancy category warnings
   - Renal/hepatic dosing adjustments
   - Age-specific warnings

### Cost Tracking
1. **Advanced Reporting**:
   - Historical cost trends
   - Per-health-issue cost breakdown
   - Insurance claims integration

2. **Multi-Currency**:
   - Support for different currencies per user
   - Exchange rate conversion

## Notes

- Drug name matching is case-insensitive and trims whitespace
- Warnings check against active medications only (between start/end dates)
- Price is optional - medications can exist without price information
- All cost calculations assume 30-day months
- Currency formatting includes comma separators (e.g., "₹1,500.50")

## Testing

To test the new features:

1. **Test Drug Interactions**:
   - Add "Ibuprofen"
   - Try to add "Warfarin" and see warning appear

2. **Test Duplicate Detection**:
   - Add "Paracetamol"
   - Try to add "paracetamol" again and see duplicate warning

3. **Test Cost Tracking**:
   - Add medication with price ₹10
   - Set dose times to 2 per day
   - Verify monthly cost shows ₹600 in dashboard

4. **Test Database Migration**:
   - Run `sql/AddMedicationPrice.sql`
   - Existing medications will have NULL price_per_unit
   - New medications can have price entered

## Summary

The implementation provides:
- ✅ Real-time drug interaction checking
- ✅ Duplicate medication detection
- ✅ Case-insensitive, whitespace-tolerant name matching
- ✅ Price tracking per medication
- ✅ Cost summaries (daily, weekly, monthly)
- ✅ Dashboard integration
- ✅ Beautiful, color-coded UI warnings
- ✅ Entry points for future API integration
- ✅ Robust error handling
- ✅ Backward compatibility (price is optional)


