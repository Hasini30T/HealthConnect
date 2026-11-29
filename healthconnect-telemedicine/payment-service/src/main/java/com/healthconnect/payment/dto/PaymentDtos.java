package com.healthconnect.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.*;

public class PaymentDtos {

    public record InitiateRequest(@NotNull Long appointmentId) {
    }

    /** Everything the frontend needs to open Razorpay Checkout (or the simulated payment screen). */
    public record InitiateResponse(Long paymentId, Long appointmentId, BigDecimal amount, long amountInPaise,
                                   String currency, String mode, String razorpayOrderId,
                                   String razorpayKeyId, String status, String patientName,
                                   String doctorName, LocalDateTime appointmentTime) {
    }

    /** The three values Razorpay Checkout returns after a successful payment. */
    public record VerifyRequest(@NotNull Long paymentId,
                                @NotBlank String razorpayOrderId,
                                @NotBlank String razorpayPaymentId,
                                @NotBlank String razorpaySignature) {
    }

    /** SIMULATION mode only: pretend the card payment succeeded (true) or was declined (false). */
    public record SimulateRequest(@NotNull Long paymentId, @NotNull Boolean success) {
    }

    public record FailRequest(String reason) {
    }

    public record RefundRequest(@NotBlank String reason) {
    }

    public record PaymentResponse(Long id, Long appointmentId, Long patientId, Long doctorId,
                                  String patientName, String doctorName, LocalDateTime appointmentTime,
                                  BigDecimal amount, String currency, String status, String mode,
                                  String razorpayOrderId, String razorpayPaymentId, String failureReason,
                                  boolean refunded, LocalDateTime createdAt, LocalDateTime paidAt) {
    }

    public record InvoiceResponse(Long id, String invoiceNumber, Long paymentId, Long appointmentId,
                                  String patientName, String doctorName, String description,
                                  LocalDateTime appointmentTime, BigDecimal amount, String currency,
                                  String paymentMode, String razorpayPaymentId, boolean refunded,
                                  LocalDateTime issuedAt) {
    }

    public record RefundResponse(Long id, Long paymentId, BigDecimal amount, String reason,
                                 String requestedBy, String status, String razorpayRefundId,
                                 LocalDateTime createdAt, LocalDateTime processedAt) {
    }

    public record PaymentConfigResponse(String mode, String razorpayKeyId, String currency) {
    }

    /** Used by video-consultation-service: has this appointment been paid for? status = SUCCESS / PENDING / FAILED / REFUNDED / NOT_PAID */
    public record PaymentStatusResponse(Long appointmentId, boolean paid, String status) {
    }
}
