package com.healthconnect.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import com.healthconnect.payment.client.AppointmentClient;
import com.healthconnect.payment.client.DoctorClient;
import com.healthconnect.payment.dto.AppointmentDto;
import com.healthconnect.payment.dto.DoctorDto;
import com.healthconnect.payment.dto.PaymentDtos.*;
import com.healthconnect.payment.entity.Invoice;
import com.healthconnect.payment.entity.Payment;
import com.healthconnect.payment.entity.PaymentStatus;
import com.healthconnect.payment.entity.Refund;
import com.healthconnect.payment.exception.ApiException;
import com.healthconnect.payment.gateway.RazorpayClient;
import com.healthconnect.payment.repository.InvoiceRepository;
import com.healthconnect.payment.repository.PaymentRepository;
import com.healthconnect.payment.repository.RefundRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceTest {

    @Mock PaymentRepository payments;
    @Mock InvoiceRepository invoices;
    @Mock RefundRepository refunds;
    @Mock AppointmentClient appointmentClient;
    @Mock DoctorClient doctorClient;
    @Mock RazorpayClient razorpay;
    @InjectMocks PaymentService service;

    @BeforeEach
    void simulationMode() {
        when(razorpay.isEnabled()).thenReturn(false); // no Razorpay keys -> SIMULATION
        when(razorpay.getCurrency()).thenReturn("INR");
        when(payments.save(any(Payment.class))).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            if (p.getId() == null) p.setId(7L);
            return p;
        });
        when(refunds.save(any(Refund.class))).thenAnswer(i -> i.getArgument(0));
    }

    private AppointmentDto appointment(String status) {
        return new AppointmentDto(5L, 1L, 2L, "Asha", "Rao", LocalDateTime.now().plusDays(2), "Chest pain", status);
    }

    private DoctorDto doctor() {
        return new DoctorDto(2L, "Rao", "rao@mail.com", "Cardiology", 10, 500.0, true);
    }

    private Payment pendingPayment() {
        Payment p = new Payment();
        p.setId(7L);
        p.setAppointmentId(5L);
        p.setPatientId(1L);
        p.setDoctorId(2L);
        p.setPatientName("Asha");
        p.setDoctorName("Rao");
        p.setAmount(new BigDecimal("500.00"));
        p.setCurrency("INR");
        p.setStatus(PaymentStatus.PENDING);
        p.setMode("SIMULATION");
        p.setRazorpayOrderId("sim_order_1");
        return p;
    }

    @Test
    void initiate_takesFeeFromDoctorAndCreatesPendingPayment() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));
        when(doctorClient.getDoctor(2L)).thenReturn(doctor());

        InitiateResponse res = service.initiate(1L, new InitiateRequest(5L));

        assertThat(res.mode()).isEqualTo("SIMULATION");
        assertThat(res.status()).isEqualTo("PENDING");
        assertThat(res.amount()).isEqualByComparingTo("500");
        assertThat(res.amountInPaise()).isEqualTo(50000L);
        assertThat(res.razorpayOrderId()).startsWith("sim_order_");
    }

    @Test
    void initiate_someoneElsesAppointment_isForbidden() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));

        assertThatThrownBy(() -> service.initiate(99L, new InitiateRequest(5L)))
                .isInstanceOf(ApiException.class).hasMessageContaining("own appointments");
        verify(payments, never()).save(any());
    }

    @Test
    void initiate_cancelledAppointment_isRejected() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("CANCELLED"));

        assertThatThrownBy(() -> service.initiate(1L, new InitiateRequest(5L)))
                .isInstanceOf(ApiException.class).hasMessageContaining("BOOKED");
    }

    @Test
    void initiate_alreadyPaid_isConflict() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));
        when(payments.existsByAppointmentIdAndStatusAndRefundedFalse(5L, PaymentStatus.SUCCESS)).thenReturn(true);

        assertThatThrownBy(() -> service.initiate(1L, new InitiateRequest(5L)))
                .isInstanceOf(ApiException.class).hasMessageContaining("already paid");
    }

    @Test
    void simulate_success_marksSuccessAndCreatesInvoice() {
        when(payments.findById(7L)).thenReturn(Optional.of(pendingPayment()));
        when(invoices.findByPaymentId(7L)).thenReturn(Optional.empty());

        PaymentResponse res = service.simulate(1L, new SimulateRequest(7L, true));

        assertThat(res.status()).isEqualTo("SUCCESS");
        assertThat(res.razorpayPaymentId()).startsWith("sim_pay_");
        verify(invoices).save(any(Invoice.class));
    }

    @Test
    void simulate_decline_marksFailedWithoutInvoice() {
        when(payments.findById(7L)).thenReturn(Optional.of(pendingPayment()));

        PaymentResponse res = service.simulate(1L, new SimulateRequest(7L, false));

        assertThat(res.status()).isEqualTo("FAILED");
        verify(invoices, never()).save(any());
    }

    @Test
    void refund_byPatient_requiresCancelledAppointment() {
        Payment paid = pendingPayment();
        paid.setStatus(PaymentStatus.SUCCESS);
        when(payments.findById(7L)).thenReturn(Optional.of(paid));
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));

        assertThatThrownBy(() -> service.refund(7L, 1L, "PATIENT", new RefundRequest("changed my mind")))
                .isInstanceOf(ApiException.class).hasMessageContaining("cancelled");
        assertThat(paid.isRefunded()).isFalse();
    }

    @Test
    void refund_byPatient_afterCancellation_isProcessed() {
        Payment paid = pendingPayment();
        paid.setStatus(PaymentStatus.SUCCESS);
        when(payments.findById(7L)).thenReturn(Optional.of(paid));
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("CANCELLED"));

        RefundResponse res = service.refund(7L, 1L, "PATIENT", new RefundRequest("cancelled"));

        assertThat(res.status()).isEqualTo("PROCESSED");
        assertThat(paid.isRefunded()).isTrue();
    }

    @Test
    void refund_pendingPayment_isRejected() {
        when(payments.findById(7L)).thenReturn(Optional.of(pendingPayment()));

        assertThatThrownBy(() -> service.refund(7L, 2L, "DOCTOR", new RefundRequest("x")))
                .isInstanceOf(ApiException.class).hasMessageContaining("successful");
    }

    @Test
    void statusForAppointment_noPayment_isNotPaid() {
        PaymentStatusResponse res = service.statusForAppointment(5L, 1L, "PATIENT");
        assertThat(res.paid()).isFalse();
        assertThat(res.status()).isEqualTo("NOT_PAID");
    }
}
