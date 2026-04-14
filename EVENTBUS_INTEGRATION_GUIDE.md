# EventBus Integration Guide

## Overview
The EventBus allows panels to communicate and update automatically when data changes, eliminating the need for manual navigation to refresh content.

## How EventBus Works

1. **Event Definition**: Events are defined in `AppEvent.java`
2. **Event Posting**: Panels post events when data changes
3. **Event Listening**: Panels listen for relevant events and refresh

## Current Implementation

### Events Defined:
- `MEMBERS_UPDATED` - When member list changes
- `PRESCRIPTION_ADDED` - When prescription is created
- `PRESCRIPTION_UPDATED` - When prescription is modified
- `PRESCRIPTION_DELETED` - When prescription is deleted
- `MEDICATION_PLAN_SYNCED` - When prescriptions sync to medication plan
- `REFRESH_ALL` - Force all panels to refresh

### Example Usage:
```java
// In MemberPanel.java (line 437)
EventBus.post(AppEvent.MEMBERS_UPDATED, null);

// Listeners would be:
EventBus.addListener(AppEvent.MEMBERS_UPDATED, (e) -> reload());
```

## Integration Steps

### Step 1: Post Events in PrescriptionsPanel
When prescription changes occur, post events:
```java
// After adding prescription
EventBus.post(AppEvent.PRESCRIPTION_ADDED, prescription);

// After updating prescription
EventBus.post(AppEvent.PRESCRIPTION_UPDATED, prescription);

// After deleting prescription
EventBus.post(AppEvent.PRESCRIPTION_DELETED, prescription.getId());

// After syncing to medication plan
EventBus.post(AppEvent.MEDICATION_PLAN_SYNCED, medications);
```

### Step 2: Listen in DashboardPanel
```java
// In constructor
EventBus.addListener(AppEvent.PRESCRIPTION_ADDED, e -> reload());
EventBus.addListener(AppEvent.PRESCRIPTION_UPDATED, e -> reload());
EventBus.addListener(AppEvent.PRESCRIPTION_DELETED, e -> reload());
EventBus.addListener(AppEvent.MEDICATION_PLAN_SYNCED, e -> reload());

// Cleanup on remove
@Override
public void removeNotify() {
    super.removeNotify();
    EventBus.removeListener(AppEvent.PRESCRIPTION_ADDED, this);
    EventBus.removeListener(AppEvent.PRESCRIPTION_UPDATED, this);
    // ... etc
}
```

### Step 3: Listen in MedicationPanel
When medications are synced from prescriptions:
```java
// In constructor
EventBus.addListener(AppEvent.MEDICATION_PLAN_SYNCED, e -> reload());

// Cleanup
@Override
public void removeNotify() {
    super.removeNotify();
    EventBus.removeListener(AppEvent.MEDICATION_PLAN_SYNCED, this);
}
```

### Step 4: Listen in TodaySchedulePanel
When medications change, update schedule:
```java
EventBus.addListener(AppEvent.MEDICATION_PLAN_SYNCED, e -> reload());
```

### Step 5: Listen in PrescriptionsPanel
Refresh when other panels change:
```java
EventBus.addListener(AppEvent.REFRESH_ALL, e -> updateContent());
```

## Benefits

1. **Automatic Updates**: Panels refresh without manual navigation
2. **Consistency**: All panels show current data
3. **Decoupled**: Panels don't need direct references to each other
4. **Maintainable**: Easy to add new events and listeners

## Testing

After implementation:
1. Add a prescription → Dashboard should update
2. Delete prescription → Dashboard should update
3. Sync to medication plan → Medication Panel and Today's Schedule should update
4. All panels should refresh when REFRESH_ALL event is posted

## Future Enhancements

- Add user ID to event payloads for multi-user support
- Add timestamps to events for debugging
- Create event history for audit trail
- Add event logging for troubleshooting

