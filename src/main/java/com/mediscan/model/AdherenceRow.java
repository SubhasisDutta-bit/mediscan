package com.mediscan.model;

public class AdherenceRow {
    private String memberName;
    private String medicationName;
    private String strength;
    private int scheduledDoses;
    private int takenDoses;
    private int skippedDoses;
    private double adherencePct;
    private String statusLabel;

    public AdherenceRow() {}

    public String getMemberName() {
        return memberName;
    }

    public void setMemberName(String memberName) {
        this.memberName = memberName;
    }

    public String getMedicationName() {
        return medicationName;
    }

    public void setMedicationName(String medicationName) {
        this.medicationName = medicationName;
    }

    public String getStrength() {
        return strength;
    }

    public void setStrength(String strength) {
        this.strength = strength;
    }

    public int getScheduledDoses() {
        return scheduledDoses;
    }

    public void setScheduledDoses(int scheduledDoses) {
        this.scheduledDoses = scheduledDoses;
    }

    public int getTakenDoses() {
        return takenDoses;
    }

    public void setTakenDoses(int takenDoses) {
        this.takenDoses = takenDoses;
    }

    public int getSkippedDoses() {
        return skippedDoses;
    }

    public void setSkippedDoses(int skippedDoses) {
        this.skippedDoses = skippedDoses;
    }

    public double getAdherencePct() {
        return adherencePct;
    }

    public void setAdherencePct(double adherencePct) {
        this.adherencePct = adherencePct;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public void setStatusLabel(String statusLabel) {
        this.statusLabel = statusLabel;
    }
}
