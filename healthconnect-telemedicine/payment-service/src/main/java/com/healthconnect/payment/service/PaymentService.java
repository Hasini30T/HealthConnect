package com.healthconnect.payment.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import com.healthconnect.payment.client.AppointmentClient;
import com.healthconnect.payment.client.DoctorClient;
import com.healthconnect.payment.dto.AppointmentDto;
import com.healthconnect.payment.dto.DoctorDto;
import com.healthconnect.payment.dto.PaymentDtos.*;
import com.healthconnect.payment.entity.*;
import com.healthconnect.payment.exception.ApiException;
import com.healthconnect.payment.gateway.RazorpayClient;
import com.healthconnect.payment.repository.InvoiceRepository;
import com.healthconnect.payment.repository.PaymentRepository;
import com.healthconnect.payment.repository.RefundRepository;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PaymentService {

    static final String MODE_RAZORPAY = "RAZORPAY";
    static final String MODE_SIMULATION = "SIMULATION";

    private final PaymentRepository payments;
    private final InvoiceRepository invoices;
    private final RefundRepository refunds;
    private final AppointmentClient appointmentClient;
    private final DoctorClient doctorClient;
    private final RazorpayClient razorpay;

    public PaymentService(PaymentRepository payments, InvoiceRepository invoices, RefundRepository refunds,
                          AppointmentClient appointmentClient, DoctorClient doctorClient,
                          RazorpayClient razorpay) {
        this.payments = payments;
        this.invoices = invoices;
        this.refunds = refunds;
        this.appointmentClient = appointmentClient;
        this.doctorClient = doctorClient;
        this.razorpay = razorpay;
    }

    // ------------------------------------------------------------------ configuration

    public PaymentConfigResponse config() {
        return new PaymentConfigResponse(mode(), razorpay.isEnabled() ? razorpay.getKeyId() : null,
                razorpay.getCurrency());
    }

    // ------------------------------------------------------------------ pay

    /**
     * Step 1 of paying: checks the appointment (Feign -> appointment-service), takes the fee from the
     * doctor (Feign -> doctor-service), creates a PENDING payment and a Razorpay order (or a simulated one).
     */
    public InitiateResponse initiate(Long patientId, InitiateRequest req) {
        AppointmentDto appointment = fetchAppointment(req.appointmentId());
        if (!appointment.patientId().equals(patientId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can pay only for your own appointments");
        }
        if (!"BOOKED".equals(appointment.status())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment is possible only for BOOKED appointments");
        }
        if (payments.existsByAppointmentIdAndStatusAndRefundedFalse(appointment.id(), PaymentStatus.SUCCESS)) {
            throw new ApiException(HttpStatus.CONFLICT, "This appointment is already paid");
        }

        // an unfinished payment for the same appointment is reused (no duplicate orders on page refresh)
        Payment payment = payments.findFirstByAppointmentIdAndStatusOrderByIdDesc(appointment.id(), PaymentStatus.PENDING)
                .orElse(null);
        if (payment == null) {
            DoctorDto doctor = fetchDoctor(appointment.doctorId());
            if (doctor.consultationFee() == null || doctor.consultationFee() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Doctor has no consultation fee set");
            }
            payment = new Payment();
            payment.setAppointmentId(appointment.id());
            payment.setPatientId(appointment.patientId());
            payment.setDoctorId(appointment.doctorId());
            payment.setPatientName(appointment.patientName());
            payment.setDoctorName(appointment.doctorName());
            payment.setAppointmentTime(appointment.appointmentTime());
            payment.setAmount(BigDecimal.valueOf(doctor.consultationFee()).setScale(2, RoundingMode.HALF_UP));
            payment.setCurrency(razorpay.getCurrency());
            payment.setStatus(PaymentStatus.PENDING);
            payment.setMode(mode());
            payment.setRazorpayOrderId(razorpay.isEnabled()
                    ? razorpay.createOrder(toPaise(payment.getAmount()), "hc_appt_" + appointment.id())
                    : "sim_order_" + shortId());
            payment = payments.save(payment);
        }
        return new InitiateResponse(payment.getId(), payment.getAppointmentId(), payment.getAmount(),
                toPaise(payment.getAmount()), payment.getCurrency(), payment.getMode(),
                payment.getRazorpayOrderId(), razorpay.isEnabled() ? razorpay.getKeyId() : null,
                payment.getStatus().name(), payment.getPatientName(), payment.getDoctorName(),
                payment.getAppointmentTime());
    }

    /** Step 2 (Razorpay mode): verifies the signature sent by Razorpay Checkout, marks SUCCESS, issues the invoice. */
    public PaymentResponse verify(Long patientId, VerifyRequest req) {
        Payment payment = findOwnedByPatient(req.paymentId(), patientId);
        if (!MODE_RAZORPAY.equals(payment.getMode())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This payment is a simulation - use /api/payments/simulate");
        }
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return toResponse(payment); // already verified, nothing to do
        }
        if (!req.razorpayOrderId().equals(payment.getRazorpayOrderId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Order id does not match this payment");
        }
        if (!razorpay.verifySignature(req.razorpayOrderId(), req.razorpayPaymentId(), req.razorpaySignature())) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Signature verification failed");
            payments.save(payment);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment verification failed (invalid signature)");
        }
        payment.setRazorpayPaymentId(req.razorpayPaymentId());
        return markSuccess(payment);
    }

    /** Step 2 (simulation mode): the "pay" / "decline" buttons of the demo payment screen. */
    public PaymentResponse simulate(Long patientId, SimulateRequest req) {
        Payment payment = findOwnedByPatient(req.paymentId(), patientId);
        if (!MODE_SIMULATION.equals(payment.getMode())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Simulation is disabled - this payment uses Razorpay");
        }
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            throw new ApiException(HttpStatus.CONFLICT, "This payment is already successful");
        }
        if (Boolean.TRUE.equals(req.success())) {
            payment.setRazorpayPaymentId("sim_pay_" + shortId());
            return markSuccess(payment);
        }
        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason("Payment declined (simulated)");
        return toResponse(payments.save(payment));
    }

    /** Called by the frontend when Razorpay Checkout reports a failed / cancelled payment. */
    public PaymentResponse markFailed(Long patientId, Long paymentId, String reason) {
        Payment payment = findOwnedByPatient(paymentId, patientId);
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only PENDING payments can be marked as failed");
        }
        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason(reason == null || reason.isBlank() ? "Payment failed" : reason);
        return toResponse(payments.save(payment));
    }

    // ------------------------------------------------------------------ read

    public PaymentResponse getById(Long id, Long callerId, String role) {
        return toResponse(findVisible(id, callerId, role));
    }

    /** Latest payment attempt of an appointment. */
    public PaymentResponse getByAppointment(Long appointmentId, Long callerId, String role) {
        Payment latest = payments.findByAppointmentIdOrderByIdDesc(appointmentId).stream().findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No payment found for this appointment"));
        checkParty(latest, callerId, role, "You cannot view this payment");
        return toResponse(latest);
    }

    /** Used by video-consultation-service (through Feign) to decide whether a consultation may start. */
    public PaymentStatusResponse statusForAppointment(Long appointmentId, Long callerId, String role) {
        List<Payment> list = payments.findByAppointmentIdOrderByIdDesc(appointmentId);
        if (list.isEmpty()) {
            return new PaymentStatusResponse(appointmentId, false, "NOT_PAID");
        }
        checkParty(list.get(0), callerId, role, "You cannot view this payment");
        boolean paid = list.stream().anyMatch(p -> p.getStatus() == PaymentStatus.SUCCESS && !p.isRefunded());
        if (paid) {
            return new PaymentStatusResponse(appointmentId, true, "SUCCESS");
        }
        boolean refunded = list.stream().anyMatch(Payment::isRefunded);
        return new PaymentStatusResponse(appointmentId, false,
                refunded ? "REFUNDED" : list.get(0).getStatus().name());
    }

    public List<PaymentResponse> getByPatient(Long patientId, Long callerId) {
        if (!patientId.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can view only your own payments");
        }
        return payments.findByPatientIdOrderByCreatedAtDesc(patientId).stream().map(this::toResponse).toList();
    }

    public List<PaymentResponse> getByDoctor(Long doctorId, Long callerId) {
        if (!doctorId.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can view only your own payments");
        }
        return payments.findByDoctorIdOrderByCreatedAtDesc(doctorId).stream().map(this::toResponse).toList();
    }

    public InvoiceResponse getInvoice(Long paymentId, Long callerId, String role) {
        Payment payment = findVisible(paymentId, callerId, role);
        Invoice invoice = invoices.findByPaymentId(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "No invoice yet - an invoice is generated after a successful payment"));
        return new InvoiceResponse(invoice.getId(), invoice.getInvoiceNumber(), invoice.getPaymentId(),
                invoice.getAppointmentId(), invoice.getPatientName(), invoice.getDoctorName(),
                invoice.getDescription(), payment.getAppointmentTime(), invoice.getAmount(),
                invoice.getCurrency(), payment.getMode(), payment.getRazorpayPaymentId(),
                payment.isRefunded(), invoice.getIssuedAt());
    }

    // ------------------------------------------------------------------ refunds

    /**
     * Patient: allowed when the appointment is CANCELLED. Doctor: allowed any time for his own payments.
     * Full refunds only (keeps the demo simple).
     */
    public RefundResponse refund(Long paymentId, Long callerId, String role, RefundRequest req) {
        Payment payment = findVisible(paymentId, callerId, role);
        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only successful payments can be refunded");
        }
        if (payment.isRefunded()) {
            throw new ApiException(HttpStatus.CONFLICT, "This payment is already refunded");
        }
        if ("PATIENT".equals(role)) {
            AppointmentDto appointment = fetchAppointment(payment.getAppointmentId());
            if (!"CANCELLED".equals(appointment.status())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "A refund can be requested only after the appointment is cancelled");
            }
        }

        Refund refund = new Refund();
        refund.setPaymentId(payment.getId());
        refund.setAmount(payment.getAmount());
        refund.setReason(req.reason());
        refund.setRequestedBy(role);
        refund.setStatus(RefundStatus.PENDING);
        try {
            refund.setRazorpayRefundId(MODE_RAZORPAY.equals(payment.getMode())
                    ? razorpay.refund(payment.getRazorpayPaymentId(), toPaise(payment.getAmount()), req.reason())
                    : "sim_rfnd_" + shortId());
        } catch (ApiException e) {
            refund.setStatus(RefundStatus.FAILED);
            refunds.save(refund);
            throw e;
        }
        refund.setStatus(RefundStatus.PROCESSED);
        refund.setProcessedAt(LocalDateTime.now());
        refund = refunds.save(refund);

        payment.setRefunded(true);
        payments.save(payment);
        return toRefundResponse(refund);
    }

    public List<RefundResponse> getRefunds(Long paymentId, Long callerId, String role) {
        findVisible(paymentId, callerId, role);
        return refunds.findByPaymentIdOrderByIdDesc(paymentId).stream().map(this::toRefundResponse).toList();
    }

    // ------------------------------------------------------------------ helpers

    private PaymentResponse markSuccess(Payment payment) {
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setFailureReason(null);
        payment.setPaidAt(LocalDateTime.now());
        payment = payments.save(payment);
        createInvoice(payment);
        return toResponse(payment);
    }

    private void createInvoice(Payment payment) {
        if (invoices.findByPaymentId(payment.getId()).isPresent()) {
            return;
        }
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-" + DateTimeFormatter.BASIC_ISO_DATE.format(payment.getPaidAt())
                + "-" + String.format("%05d", payment.getId()));
        invoice.setPaymentId(payment.getId());
        invoice.setAppointmentId(payment.getAppointmentId());
        invoice.setPatientId(payment.getPatientId());
        invoice.setDoctorId(payment.getDoctorId());
        invoice.setPatientName(payment.getPatientName());
        invoice.setDoctorName(payment.getDoctorName());
        invoice.setDescription("Online consultation with Dr. " + payment.getDoctorName()
                + " (appointment #" + payment.getAppointmentId() + ")");
        invoice.setAmount(payment.getAmount());
        invoice.setCurrency(payment.getCurrency());
        invoice.setIssuedAt(payment.getPaidAt());
        invoices.save(invoice);
    }

    private String mode() {
        return razorpay.isEnabled() ? MODE_RAZORPAY : MODE_SIMULATION;
    }

    private static long toPaise(BigDecimal amount) {
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 14);
    }

    private Payment findOrThrow(Long id) {
        return payments.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found"));
    }

    private Payment findOwnedByPatient(Long id, Long patientId) {
        Payment payment = findOrThrow(id);
        if (!payment.getPatientId().equals(patientId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This is not your payment");
        }
        return payment;
    }

    private Payment findVisible(Long id, Long callerId, String role) {
        Payment payment = findOrThrow(id);
        checkParty(payment, callerId, role, "You cannot access this payment");
        return payment;
    }

    private void checkParty(Payment payment, Long callerId, String role, String message) {
        boolean ownerPatient = "PATIENT".equals(role) && payment.getPatientId().equals(callerId);
        boolean ownerDoctor = "DOCTOR".equals(role) && payment.getDoctorId().equals(callerId);
        if (!ownerPatient && !ownerDoctor) {
            throw new ApiException(HttpStatus.FORBIDDEN, message);
        }
    }

    private AppointmentDto fetchAppointment(Long id) {
        try {
            return appointmentClient.getAppointment(id);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Appointment not found");
        }
    }

    private DoctorDto fetchDoctor(Long id) {
        try {
            return doctorClient.getDoctor(id);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Doctor not found");
        }
    }

    private PaymentResponse toResponse(Payment p) {
        return new PaymentResponse(p.getId(), p.getAppointmentId(), p.getPatientId(), p.getDoctorId(),
                p.getPatientName(), p.getDoctorName(), p.getAppointmentTime(), p.getAmount(), p.getCurrency(),
                p.getStatus().name(), p.getMode(), p.getRazorpayOrderId(), p.getRazorpayPaymentId(),
                p.getFailureReason(), p.isRefunded(), p.getCreatedAt(), p.getPaidAt());
    }

    private RefundResponse toRefundResponse(Refund r) {
        return new RefundResponse(r.getId(), r.getPaymentId(), r.getAmount(), r.getReason(), r.getRequestedBy(),
                r.getStatus().name(), r.getRazorpayRefundId(), r.getCreatedAt(), r.getProcessedAt());
    }
}
