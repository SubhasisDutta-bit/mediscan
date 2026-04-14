package com.mediscan.model;

public class DrugInteraction {
    private Long id;
    private String drugA;
    private String drugB;
    private String severity;
    private String description;
    private String recommendation;

    public DrugInteraction() {}

    public DrugInteraction(String drugA, String drugB, String severity, String description, String recommendation) {
        this.drugA = drugA;
        this.drugB = drugB;
        this.severity = severity;
        this.description = description;
        this.recommendation = recommendation;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getDrugA() {
        return drugA;
    }

    public void setDrugA(String drugA) {
        this.drugA = drugA;
    }

    public String getDrugB() {
        return drugB;
    }

    public void setDrugB(String drugB) {
        this.drugB = drugB;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRecommendation() {
        return recommendation;
    }

    public void setRecommendation(String recommendation) {
        this.recommendation = recommendation;
    }
}
