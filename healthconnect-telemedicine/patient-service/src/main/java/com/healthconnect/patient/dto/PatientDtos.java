package com.healthconnect.patient.dto;

import jakarta.validation.constraints.*;

public class PatientDtos {

    public record RegisterRequest(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, message = "must be at least 6 characters") String password,
            @NotNull @Min(0) @Max(120) Integer age,
            @NotBlank String gender,
            @NotBlank @Pattern(regexp = "\\d{10}", message = "must be a 10 digit number") String phone) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record LoginResponse(String token, Long id, String name, String role) {
    }

    public record UpdateRequest(
            @NotBlank String name,
            @NotNull @Min(0) @Max(120) Integer age,
            @NotBlank String gender,
            @NotBlank @Pattern(regexp = "\\d{10}", message = "must be a 10 digit number") String phone) {
    }

    public record PatientResponse(Long id, String name, String email, Integer age, String gender, String phone) {
    }
}
