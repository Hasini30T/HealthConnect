package com.healthconnect.video.dto;

/** Shape of the JSON returned by payment-service (GET /api/payments/appointment/{id}/status). */
public record PaymentStatusDto(Long appointmentId, boolean paid, String status) {
}
