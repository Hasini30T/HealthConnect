package com.healthconnect.appointment.dto;

/** Shape of the JSON returned by patient-service. */
public record PatientDto(Long id, String name, String email, Integer age, String gender, String phone) {
}
