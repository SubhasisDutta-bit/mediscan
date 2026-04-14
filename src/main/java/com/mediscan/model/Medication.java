package com.mediscan.model;

import java.time.LocalDate;

public class Medication {
	private Long id;
	private Long memberId;
	private String name;
	private String strength;
	private String form;
	private String route;
	private String dose;
	private String instructions;
	private boolean prn;
	private LocalDate startDate; // DATE
	private LocalDate endDate; // DATE (nullable)
	private Long healthIssueId; // FK -> health_issue.id (nullable)
	private Double pricePerUnit; // Price per unit (e.g., per tablet, per mL)
	private Integer totalQuantity;
	private Integer remainingQuantity;
	private String dayMask = "1111111";
	private Integer daysRemaining; // Computed
	private Boolean isActiveToday; // Computed
	private Long prescriptionId; // FK -> prescription.id (nullable)

	public Long getPrescriptionId() {
		return prescriptionId;
	}

	public void setPrescriptionId(Long prescriptionId) {
		this.prescriptionId = prescriptionId;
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

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getStrength() {
		return strength;
	}

	public void setStrength(String strength) {
		this.strength = strength;
	}

	public String getForm() {
		return form;
	}

	public void setForm(String form) {
		this.form = form;
	}

	public String getRoute() {
		return route;
	}

	public void setRoute(String route) {
		this.route = route;
	}

	public String getDose() {
		return dose;
	}

	public void setDose(String dose) {
		this.dose = dose;
	}

	public String getInstructions() {
		return instructions;
	}

	public void setInstructions(String instructions) {
		this.instructions = instructions;
	}

	public boolean isPrn() {
		return prn;
	}

	public void setPrn(boolean prn) {
		this.prn = prn;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public void setStartDate(LocalDate startDate) {
		this.startDate = startDate;
	}

	public LocalDate getEndDate() {
		return endDate;
	}

	public void setEndDate(LocalDate endDate) {
		this.endDate = endDate;
	}

	public Long getHealthIssueId() {
		return healthIssueId;
	}

	public void setHealthIssueId(Long healthIssueId) {
		this.healthIssueId = healthIssueId;
	}

	public Double getPricePerUnit() {
		return pricePerUnit;
	}

	public void setPricePerUnit(Double pricePerUnit) {
		this.pricePerUnit = pricePerUnit;
	}

	public Integer getTotalQuantity() {
		return totalQuantity;
	}

	public void setTotalQuantity(Integer totalQuantity) {
		this.totalQuantity = totalQuantity;
	}

	public Integer getRemainingQuantity() {
		return remainingQuantity;
	}

	public void setRemainingQuantity(Integer remainingQuantity) {
		this.remainingQuantity = remainingQuantity;
	}

	public String getDayMask() {
		return dayMask;
	}

	public void setDayMask(String dayMask) {
		this.dayMask = dayMask;
	}

	public Integer getDaysRemaining() {
		return daysRemaining;
	}

	public void setDaysRemaining(Integer daysRemaining) {
		this.daysRemaining = daysRemaining;
	}

	public Boolean getIsActiveToday() {
		return isActiveToday;
	}

	public void setIsActiveToday(Boolean isActiveToday) {
		this.isActiveToday = isActiveToday;
	}
}
