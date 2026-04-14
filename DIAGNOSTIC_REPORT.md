# Diagnostic Report - Medication Data Flow Issues

## Critical Issue Identified

The problem is that **all the panels are using the SELF member ID BEFORE ensuring the SELF member actually exists in the database.**

### Current Flow (BROKEN):

1. User logs in
2. DashboardPanel constructor runs
3. Line 117: `AppState.get().getCurrentUserSelfMember()` is called
4. This calls `MemberDAO.ensureSelfMemberExists()` 
5. BUT if SELF member doesn't exist, it tries to create one using user profile data
6. **If this fails or returns null**, then `primaryMemberId = -1`
7. CostSummaryCard is initialized with `memberId = -1`
8. When querying: `medDao.listByMember(-1)` returns EMPTY list
9. Result: No medications shown, no cost displayed

### Same Issue in Today's Schedule:

1. TodaySchedulePanel loads members via `memberDao.listActiveMemByUserId()`
2. Gets list of members, including SELF if it exists
3. BUT if SELF member never created, list is empty or doesn't include SELF
4. Result: No medications appear

## Solution Required

We need to ENSURE that the SELF member actually exists in the database before trying to use it. The issue is in the initialization order.

### Files That Need Fixing:

1. **DashboardPanel.java** - Line 117-119
   - Currently assumes selfMember != null
   - Need to properly handle the null case OR ensure SELF member exists earlier

2. **MemberDAO.ensureSelfMemberExists()** - Line 173-200
   - This method creates SELF member but might fail
   - Need better error handling

3. **AppState.getCurrentUserSelfMember()** - Line 53-60
   - Calls ensureSelfMemberExists which might fail
   - Need to handle the case where it returns null

## Root Cause

The application startup sequence is:
1. Login
2. MainFrame created
3. DashboardPanel created in MainFrame constructor
4. DashboardPanel tries to get SELF member
5. **If SELF member doesn't exist in DB yet, the Dashboard gets no medications**

This is a classic initialization race condition.

## Recommended Fix

1. Ensure SELF member exists during login process (BEFORE creating MainFrame)
2. Or, make Dashboard handle the case where no member exists yet
3. Or, ensure all panels handle null member ID gracefully

Let me implement the proper fix now.
