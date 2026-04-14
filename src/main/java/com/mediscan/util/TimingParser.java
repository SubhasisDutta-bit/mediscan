package com.mediscan.util;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility class for parsing timing strings from OCR text
 * Examples: "8:00 AM, 8:00 PM" -> [08:00, 20:00]
 *           "7:00 AM" -> [07:00]
 *           "Timing: 9:00 AM, 2:00 PM, 8:00 PM" -> [09:00, 14:00, 20:00]
 */
public class TimingParser {
    
    // Pattern to match time strings like "8:00 AM", "20:00", "7:30 PM", etc.
    private static final Pattern TIME_PATTERN = Pattern.compile(
        "(?:^|\\s|,|;)\\s*(\\d{1,2}):?(\\d{2})?\\s*(AM|PM|am|pm)?",
        Pattern.CASE_INSENSITIVE
    );
    
    // DateTimeFormatter for 12-hour format with AM/PM
    private static final DateTimeFormatter TIME_FORMATTER_12 = DateTimeFormatter.ofPattern("h:mm a");
    private static final DateTimeFormatter TIME_FORMATTER_24 = DateTimeFormatter.ofPattern("H:mm");
    
    /**
     * Parse timing string to list of LocalTime objects
     * Handles formats like:
     * - "8:00 AM, 8:00 PM"
     * - "7:00 AM"
     * - "Timing: 9:00 AM, 2:00 PM, 8:00 PM"
     * - "08:00, 20:00" (24-hour format)
     * - "8 AM, 8 PM" (without minutes)
     * 
     * @param timingString The timing string to parse (e.g., "8:00 AM, 8:00 PM")
     * @return List of LocalTime objects, empty list if parsing fails
     */
    public static List<LocalTime> parseTimingString(String timingString) {
        List<LocalTime> times = new ArrayList<>();
        
        if (timingString == null || timingString.trim().isEmpty()) {
            return times;
        }
        
        // Remove "Timing:" prefix if present
        String text = timingString.trim();
        if (text.toLowerCase().startsWith("timing:")) {
            text = text.substring(7).trim();
        }
        if (text.toLowerCase().startsWith("frequency:")) {
            text = text.substring(9).trim();
        }
        
        // Split by common separators (comma, semicolon, "and", etc.)
        String[] parts = text.split("[,;]|\\s+and\\s+", Pattern.CASE_INSENSITIVE);
        
        for (String part : parts) {
            part = part.trim();
            if (part.isEmpty()) {
                continue;
            }
            
            LocalTime time = parseSingleTime(part);
            if (time != null && !times.contains(time)) {
                times.add(time);
            }
        }
        
        // If splitting didn't work, try to find all time patterns in the string
        if (times.isEmpty()) {
            Matcher matcher = TIME_PATTERN.matcher(text);
            while (matcher.find()) {
                String hourStr = matcher.group(1);
                String minuteStr = matcher.group(2);
                String amPm = matcher.group(3);
                
                LocalTime time = parseTimeComponents(hourStr, minuteStr, amPm);
                if (time != null && !times.contains(time)) {
                    times.add(time);
                }
            }
        }
        
        return times;
    }
    
    /**
     * Parse a single time string (e.g., "8:00 AM", "20:00", "7:30 PM")
     */
    private static LocalTime parseSingleTime(String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) {
            return null;
        }
        
        timeStr = timeStr.trim();
        
        // Try parsing as standard 12-hour format with AM/PM
        try {
            // Handle formats like "8:00 AM" or "8 AM"
            if (timeStr.toUpperCase().contains("AM") || timeStr.toUpperCase().contains("PM")) {
                // Normalize format: ensure minutes if missing
                if (!timeStr.contains(":")) {
                    // "8 AM" -> "8:00 AM"
                    timeStr = timeStr.replaceAll("(\\d+)\\s*(AM|PM)", "$1:00 $2");
                }
                return LocalTime.parse(timeStr, TIME_FORMATTER_12);
            }
        } catch (DateTimeParseException e) {
            // Try other formats
        }
        
        // Try parsing as 24-hour format
        try {
            // Handle formats like "08:00" or "20:00"
            if (timeStr.contains(":")) {
                return LocalTime.parse(timeStr, TIME_FORMATTER_24);
            }
        } catch (DateTimeParseException e) {
            // Try parsing with components
        }
        
        // Try to extract components manually
        Matcher matcher = TIME_PATTERN.matcher(timeStr);
        if (matcher.find()) {
            String hourStr = matcher.group(1);
            String minuteStr = matcher.group(2);
            String amPm = matcher.group(3);
            return parseTimeComponents(hourStr, minuteStr, amPm);
        }
        
        return null;
    }
    
    /**
     * Parse time from individual components
     */
    private static LocalTime parseTimeComponents(String hourStr, String minuteStr, String amPm) {
        if (hourStr == null || hourStr.isEmpty()) {
            return null;
        }
        
        try {
            int hour = Integer.parseInt(hourStr);
            int minute = (minuteStr != null && !minuteStr.isEmpty()) ? Integer.parseInt(minuteStr) : 0;
            
            // Handle AM/PM
            if (amPm != null && !amPm.isEmpty()) {
                String amPmUpper = amPm.toUpperCase();
                if (amPmUpper.equals("PM") && hour != 12) {
                    hour += 12;
                } else if (amPmUpper.equals("AM") && hour == 12) {
                    hour = 0;
                }
            }
            
            // Validate hour and minute ranges
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
                return null;
            }
            
            return LocalTime.of(hour, minute);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

