# How to Debug - Step by Step

## Run the App and Check Console

I've added **extensive debug logging**. When you run the app and navigate to Today's Schedule or Dashboard, you'll see output like:

```
DEBUG: Loading medications for member ID: 123
DEBUG: Found 5 medications for member 123
DEBUG: Processing 5 medications, today is 2024-01-15
DEBUG: Medication: Aspirin, PRN: false, Start: 2024-01-01, End: 2024-12-31
DEBUG: Medication Aspirin has 2 dose times
DEBUG: Medication: Painkiller, PRN: true, Start: 2024-01-01, End: null
DEBUG: Skipping PRN medication: Painkiller
...
DEBUG: Total schedule rows created: 8
```

## What This Tells Us

The debug output shows **exactly where the data is being lost**:

### Scenario 1: No medications found
```
DEBUG: Loading medications for member ID: 123
DEBUG: Found 0 medications for member 123
```
**Problem:** No medications in database for this member
**Solution:** Add medications via Medication Plan panel

### Scenario 2: Medications found but filtered out
```
DEBUG: Found 5 medications for member 123
DEBUG: Skipping PRN medication: Painkiller
DEBUG: Skipping future medication: Antibiotic, starts 2024-02-01
```
**Problem:** All medications are PRN or not active today
**Solution:** Add non-PRN medications with start date <= today

### Scenario 3: No dose times
```
DEBUG: Medication Aspirin has 0 dose times
DEBUG: Skipping Aspirin - no dose times
```
**Problem:** Medication exists but has no dose times scheduled
**Solution:** Edit medication to add dose times (e.g., 08:00, 20:00)

### Scenario 4: Everything works
```
DEBUG: Total schedule rows created: 8
```
**Good!** Data is flowing correctly

## What to Do Next

1. **Run the app**
2. **Open the console/terminal** where you're running it
3. **Navigate to Today's Schedule**
4. **Look at the debug output**
5. **Share what you see** with me

The debug messages will tell us EXACTLY why data isn't showing!

## Common Issues and Fixes

### Issue: "Found 0 medications"
**Cause:** No medications added to database
**Fix:** Go to Medication Plan → Add medication

### Issue: "Medication has 0 dose times"
**Cause:** Medication exists but no times scheduled
**Fix:** Edit medication and add dose times

### Issue: "Skipping PRN medication"
**Cause:** Medication is marked as "as-needed"
**Fix:** Either create non-PRN medications OR the system is working correctly (PRN don't show in scheduled list)

### Issue: "Skipping future medication"
**Cause:** Start date is in the future
**Fix:** Change start date to today or earlier

## Quick Test - Create Sample Data

To verify the system is working:

1. Go to **Medication Plan** panel
2. Click **Add** button
3. Fill in:
   - Name: "Test Medicine"
   - Dose: "1 tablet"
   - Add dose time: **08:00**
   - Add dose time: **20:00**
   - Price per unit: **10.00**
   - Start date: **Today**
   - **Uncheck** PRN checkbox
4. Click Save
5. Go to **Today's Schedule**
6. **Check console output** - you should see:
   ```
   DEBUG: Found 1 medications for member X
   DEBUG: Medication: Test Medicine has 2 dose times
   DEBUG: Total schedule rows created: 2
   ```
7. Schedule should show 2 rows (08:00 and 20:00)

## Next Steps

Run the app now and tell me what debug output you see!
