package com.mediscan.model;

import java.time.Instant;
import java.time.LocalTime;

public class MedicationDoseTime {
	private Long id;
	private Long medicationId;
	private LocalTime timeOfDay; // HH:mm:ss
	private Instant createdAt; // optional (for display/audit)
	private Instant updatedAt; // optional

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getMedicationId() {
		return medicationId;
	}

	public void setMedicationId(Long medicationId) {
		this.medicationId = medicationId;
	}

	public LocalTime getTimeOfDay() {
		return timeOfDay;
	}

	public void setTimeOfDay(LocalTime timeOfDay) {
		this.timeOfDay = timeOfDay;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	@Override
	public String toString() {
		return timeOfDay != null ? timeOfDay.toString() : "(time)";
	}
}
