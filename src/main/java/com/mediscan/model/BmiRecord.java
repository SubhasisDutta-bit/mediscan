package com.mediscan.model;

import java.time.Instant;

public class BmiRecord {
    private Long id;
    private Long memberId;
    private Double weight; // in kg
    private Double height; // in cm
    private Double bmi;
    private Instant recordedAt;
    private String notes;
    private String bmiCategory;

    public BmiRecord() {}

    public BmiRecord(Long memberId, Double weight, Double height, String notes) {
        this.memberId = memberId;
        this.weight = weight;
        this.height = height;
        this.notes = notes;
        this.recordedAt = Instant.now();
        calculateBmi();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Double getWeight() {
        return weight;
    }

    public void setWeight(Double weight) {
        this.weight = weight;
        calculateBmi();
    }

    public Double getHeight() {
        return height;
    }

    public void setHeight(Double height) {
        this.height = height;
        calculateBmi();
    }

    public Double getBmi() {
        return bmi;
    }

    public void setBmi(Double bmi) {
        this.bmi = bmi;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public void setRecordedAt(Instant recordedAt) {
        this.recordedAt = recordedAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    private void calculateBmi() {
        if (weight != null && height != null && height > 0) {
            // Convert height from cm to meters
            double heightInMeters = height / 100.0;
            this.bmi = weight / (heightInMeters * heightInMeters);
        } else {
            this.bmi = null;
        }
    }

    public void setBmiCategory(String bmiCategory) {
        this.bmiCategory = bmiCategory;
    }

    public String getBmiCategory() {
        if (bmiCategory != null) return bmiCategory;
        if (bmi == null) return "Unknown";
        
        if (bmi < 18.5) return "Underweight";
        if (bmi < 25) return "Normal";
        if (bmi < 30) return "Overweight";
        return "Obese";
    }

    public String getBmiCategoryWithColor() {
        String category = getBmiCategory();
        String color;
        if ("Underweight".equals(category)) {
            color = "#2196F3"; // Blue
        } else if ("Normal".equals(category)) {
            color = "#4CAF50"; // Green
        } else if ("Overweight".equals(category)) {
            color = "#FF9800"; // Orange
        } else if ("Obese".equals(category)) {
            color = "#F44336"; // Red
        } else {
            color = "#757575"; // Gray
        }
        return "<html><span style='color:" + color + ";'>" + category + "</span></html>";
    }

    @Override
    public String toString() {
        return String.format("BMI: %.1f (%s)", 
            bmi != null ? bmi : 0.0, 
            getBmiCategory());
    }
}
