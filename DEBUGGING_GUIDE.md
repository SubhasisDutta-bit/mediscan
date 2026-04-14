# Debugging Guide - Finding Why Data Doesn't Show

## What I Fixed

I've added **comprehensive error handling and debug logging** to identify the root cause of missing data.

## Debug Output to Check

When you run the app now, you'll see debug messages in the console showing:

1. **Dashboard:**
   - "WARNING: No member ID available for dashboard cost card" (if no member found)
   - "Error getting primary member for dashboard" (if exception occurs)

2. **Today's Schedule:**
   - "DEBUG: Loading medications for member ID: X"
   - "DEBUG: Found N medications for member X"
   - "DEBUG: No member selected" (if dropdown empty)
   - "DEBUG: Selected member has no ID!" (if member has invalid ID)

## How to Diagnose

### Step 1: Check if SELF Member Exists

Open your database and run:
```sql
SELECT * FROM user_member WHERE relationship = 'SELF' AND user_id = 'YOUR_USER_ID';
```

**If this returns empty** - That's your problem! The SELF member doesn't exist yet.

**Solution:** The `ensureSelfMemberExists()` method should create it, but it might be failing.

### Step 2: Check Console Output

When you:
1. Start the app
2. Navigate to Today's Schedule
3. Navigate to Dashboard

Look for debug messages. They will tell you:
- What member ID is being used
- How many medications were found
- Whether any errors occurred

### Step 3: Manual Verification

Try this in the app:
1. Go to "Members" panel
2. Check if YOUR SELF member appears in the list
3. If NOT, that's the root cause!

## Expected Behavior

### If SELF Member EXISTS:
- Dashboard cost card shows monthly total
- Today's Schedule shows medications
- Health Profile shows cost

### If SELF Member DOESN'T EXIST:
- Dashboard shows "No active medications" 
- Today's Schedule is empty
- Health Profile shows 0 medications

## Quick Test

Add a medication directly in the database:
```sql
-- First get your member ID
SELECT id FROM user_member WHERE relationship = 'SELF' AND user_id = 'YOUR_USER_ID';

-- Then add a test medication (use the ID from above)
INSERT INTO medication (member_id, name, dose, price_per_unit, is_prn, start_date)
VALUES (YOUR_MEMBER_ID, 'Test Medicine', '1 tablet', 10.00, false, CURRENT_DATE);

-- Add a dose time
INSERT INTO medication_dose_time (medication_id, time)
VALUES ((SELECT id FROM medication WHERE name = 'Test Medicine' LIMIT 1), '08:00:00');
```

Then refresh the app and check if it appears in Today's Schedule.

## Files Modified for Debugging

1. **DashboardPanel.java** - Added extensive error handling and logging
2. **TodaySchedulePanel.java** - Added debug output for medication loading
3. Both now properly handle null/error cases

## What the Debug Output Will Tell You

The debug messages will help identify:
- ✅ Is the member ID valid?
- ✅ Are medications being queried from the database?
- ✅ Are medications being filtered correctly?
- ✅ Are dose times being loaded?

Once you run the app, check the console output and share what you see!
