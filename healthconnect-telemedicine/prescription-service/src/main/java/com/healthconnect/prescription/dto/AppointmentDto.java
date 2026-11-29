package com.healthconnect.prescription.dto;

import java.time.LocalDateTime;

/** Shape of the JSON returned by appointment-service. */
public record AppointmentDto(Long id, Long patientId, Long doctorId, String patientName, String doctorName,
                             LocalDateTime appointmentTime, String reason, String status) {
}
