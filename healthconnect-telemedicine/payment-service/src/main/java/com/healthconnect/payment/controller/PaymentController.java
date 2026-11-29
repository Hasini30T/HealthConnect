package com.healthconnect.payment.controller;

import java.util.List;

import com.healthconnect.payment.dto.PaymentDtos.*;
import com.healthconnect.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @GetMapping("/config")
    public PaymentConfigResponse config() {
        return service.config();
    }

    @PostMapping("/initiate")
    @ResponseStatus(HttpStatus.CREATED)
    public InitiateResponse initiate(@Valid @RequestBody InitiateRequest request, Authentication auth) {
        return service.initiate(userId(auth), request);
    }

    @PostMapping("/verify")
    public PaymentResponse verify(@Valid @RequestBody VerifyRequest request, Authentication auth) {
        return service.verify(userId(auth), request);
    }

    @PostMapping("/simulate")
    public PaymentResponse simulate(@Valid @RequestBody SimulateRequest request, Authentication auth) {
        return service.simulate(userId(auth), request);
    }

    @PostMapping("/{id}/failed")
    public PaymentResponse failed(@PathVariable("id") Long id,
                                  @RequestBody(required = false) FailRequest request, Authentication auth) {
        return service.markFailed(userId(auth), id, request == null ? null : request.reason());
    }

    @GetMapping("/{id}")
    public PaymentResponse getById(@PathVariable("id") Long id, Authentication auth) {
        return service.getById(id, userId(auth), role(auth));
    }

    @GetMapping("/{id}/invoice")
    public InvoiceResponse invoice(@PathVariable("id") Long id, Authentication auth) {
        return service.getInvoice(id, userId(auth), role(auth));
    }

    @GetMapping("/appointment/{appointmentId}")
    public PaymentResponse byAppointment(@PathVariable("appointmentId") Long appointmentId, Authentication auth) {
        return service.getByAppointment(appointmentId, userId(auth), role(auth));
    }

    @GetMapping("/appointment/{appointmentId}/status")
    public PaymentStatusResponse statusByAppointment(@PathVariable("appointmentId") Long appointmentId,
                                                     Authentication auth) {
        return service.statusForAppointment(appointmentId, userId(auth), role(auth));
    }

    @GetMapping("/patient/{patientId}")
    public List<PaymentResponse> byPatient(@PathVariable("patientId") Long patientId, Authentication auth) {
        return service.getByPatient(patientId, userId(auth));
    }

    @GetMapping("/doctor/{doctorId}")
    public List<PaymentResponse> byDoctor(@PathVariable("doctorId") Long doctorId, Authentication auth) {
        return service.getByDoctor(doctorId, userId(auth));
    }

    @PostMapping("/{id}/refund")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundResponse refund(@PathVariable("id") Long id, @Valid @RequestBody RefundRequest request,
                                 Authentication auth) {
        return service.refund(id, userId(auth), role(auth), request);
    }

    @GetMapping("/{id}/refunds")
    public List<RefundResponse> refunds(@PathVariable("id") Long id, Authentication auth) {
        return service.getRefunds(id, userId(auth), role(auth));
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }

    private String role(Authentication auth) {
        return auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
    }
}
