package com.mediscan.model;

public class MemberHealthSummary {
    private Long memberId;
    private String userId;
    private String fullName;
    private String relationship;
    private String avatarColor;
    private int activeMedicationCount;
    private int openHealthIssues;
    private Double latestBmi;
    private String latestBmiCategory;
    private int expiringCount;
    private int dosesThisMonth;
    private int prescriptionCount;

    public MemberHealthSummary() {}

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getRelationship() {
        return relationship;
    }

    public void setRelationship(String relationship) {
        this.relationship = relationship;
    }

    public String getAvatarColor() {
        return avatarColor;
    }

    public void setAvatarColor(String avatarColor) {
        this.avatarColor = avatarColor;
    }

    public int getActiveMedicationCount() {
        return activeMedicationCount;
    }

    public void setActiveMedicationCount(int activeMedicationCount) {
        this.activeMedicationCount = activeMedicationCount;
    }

    public int getOpenHealthIssues() {
        return openHealthIssues;
    }

    public void setOpenHealthIssues(int openHealthIssues) {
        this.openHealthIssues = openHealthIssues;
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

    public int getExpiringCount() {
        return expiringCount;
    }

    public void setExpiringCount(int expiringCount) {
        this.expiringCount = expiringCount;
    }

    public int getDosesThisMonth() {
        return dosesThisMonth;
    }

    public void setDosesThisMonth(int dosesThisMonth) {
        this.dosesThisMonth = dosesThisMonth;
    }

    public int getPrescriptionCount() {
        return prescriptionCount;
    }

    public void setPrescriptionCount(int prescriptionCount) {
        this.prescriptionCount = prescriptionCount;
    }
}
