package com.healthconnect.doctor.dto;

import jakarta.validation.constraints.*;

public class DoctorDtos {

    public record RegisterRequest(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, message = "must be at least 6 characters") String password,
            @NotBlank String specialization,
            @NotNull @Min(0) Integer experienceYears,
            @NotNull @Positive Double consultationFee) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record LoginResponse(String token, Long id, String name, String role) {
    }

    public record DoctorResponse(Long id, String name, String email, String specialization,
                                 Integer experienceYears, Double consultationFee, Boolean available) {
    }
}
