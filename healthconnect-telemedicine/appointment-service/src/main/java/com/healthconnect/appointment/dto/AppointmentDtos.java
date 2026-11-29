package com.healthconnect.appointment.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.*;

public class AppointmentDtos {

    public record BookRequest(
            @NotNull Long doctorId,
            @NotNull @Future(message = "must be a future date and time") LocalDateTime appointmentTime,
            @NotBlank String reason) {
    }

    public record AppointmentResponse(Long id, Long patientId, Long doctorId, String patientName,
                                      String doctorName, LocalDateTime appointmentTime,
                                      String reason, String status) {
    }
}
