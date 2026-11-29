package com.healthconnect.prescription.controller;

import java.util.List;

import com.healthconnect.prescription.dto.PrescriptionDtos.*;
import com.healthconnect.prescription.service.PrescriptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/prescriptions")
public class PrescriptionController {

    private final PrescriptionService service;

    public PrescriptionController(PrescriptionService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PrescriptionResponse create(@Valid @RequestBody CreateRequest request, Authentication auth) {
        return service.create(userId(auth), request);
    }

    @GetMapping("/{id}")
    public PrescriptionResponse getById(@PathVariable("id") Long id, Authentication auth) {
        return service.getById(id, userId(auth), role(auth));
    }

    @GetMapping("/appointment/{appointmentId}")
    public PrescriptionResponse byAppointment(@PathVariable("appointmentId") Long appointmentId, Authentication auth) {
        return service.getByAppointment(appointmentId, userId(auth), role(auth));
    }

    @GetMapping("/patient/{patientId}")
    public List<PrescriptionResponse> byPatient(@PathVariable("patientId") Long patientId, Authentication auth) {
        return service.getByPatient(patientId, userId(auth));
    }

    @GetMapping("/doctor/{doctorId}")
    public List<PrescriptionResponse> byDoctor(@PathVariable("doctorId") Long doctorId, Authentication auth) {
        return service.getByDoctor(doctorId, userId(auth));
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }

    private String role(Authentication auth) {
        return auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
    }
}
