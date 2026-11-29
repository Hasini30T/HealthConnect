package com.healthconnect.prescription.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class PrescriptionDtos {

    public record CreateRequest(
            @NotNull Long appointmentId,
            @NotBlank String diagnosis,
            @NotBlank String medicines,
            String notes) {
    }

    public record PrescriptionResponse(Long id, Long appointmentId, Long patientId, Long doctorId,
                                       String patientName, String doctorName, String diagnosis,
                                       String medicines, String notes, LocalDateTime createdAt) {
    }
}
