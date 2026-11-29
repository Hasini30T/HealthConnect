package com.healthconnect.appointment.dto;

/** Shape of the JSON returned by doctor-service. */
public record DoctorDto(Long id, String name, String email, String specialization,
                        Integer experienceYears, Double consultationFee, Boolean available) {
}
