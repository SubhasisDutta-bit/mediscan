package com.mediscan.model;

public class BmiStats {
    private Long memberId;
    private String fullName;
    private int totalReadings;
    private Double minBmi;
    private Double maxBmi;
    private Double avgBmi;
    private Double latestBmi;
    private String latestBmiCategory;
    private Double latestWeightKg;
    private Double bmiChange;

    public BmiStats() {}

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public int getTotalReadings() {
        return totalReadings;
    }

    public void setTotalReadings(int totalReadings) {
        this.totalReadings = totalReadings;
    }

    public Double getMinBmi() {
        return minBmi;
    }

    public void setMinBmi(Double minBmi) {
        this.minBmi = minBmi;
    }

    public Double getMaxBmi() {
        return maxBmi;
    }

    public void setMaxBmi(Double maxBmi) {
        this.maxBmi = maxBmi;
    }

    public Double getAvgBmi() {
        return avgBmi;
    }

    public void setAvgBmi(Double avgBmi) {
        this.avgBmi = avgBmi;
    }

    public Double getLatestBmi() {
        return latestBmi;
    }

    public void setLatestBmi(Double latestBmi) {
        this.latestBmi = latestBmi;
    }

    public String getLatestBmiCategory() {
        return latestBmiCategory;
    }

    public void setLatestBmiCategory(String latestBmiCategory) {
        this.latestBmiCategory = latestBmiCategory;
    }

    public Double getLatestWeightKg() {
        return latestWeightKg;
    }

    public void setLatestWeightKg(Double latestWeightKg) {
        this.latestWeightKg = latestWeightKg;
    }

    public Double getBmiChange() {
        return bmiChange;
    }

    public void setBmiChange(Double bmiChange) {
        this.bmiChange = bmiChange;
    }
}
