package com.healthconnect.video.controller;

import java.util.List;

import com.healthconnect.video.dto.VideoDtos.*;
import com.healthconnect.video.service.ConsultationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/consultations")
public class ConsultationController {

    private final ConsultationService service;

    public ConsultationController(ConsultationService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConsultationResponse create(@Valid @RequestBody CreateRequest request, Authentication auth) {
        return service.create(userId(auth), role(auth), request);
    }

    @GetMapping("/{id}")
    public ConsultationResponse getById(@PathVariable("id") Long id, Authentication auth) {
        return service.getById(id, userId(auth), role(auth));
    }

    @GetMapping("/appointment/{appointmentId}")
    public ConsultationResponse byAppointment(@PathVariable("appointmentId") Long appointmentId, Authentication auth) {
        return service.getByAppointment(appointmentId, userId(auth), role(auth));
    }

    @GetMapping("/patient/{patientId}")
    public List<ConsultationResponse> byPatient(@PathVariable("patientId") Long patientId, Authentication auth) {
        return service.getByPatient(patientId, userId(auth));
    }

    @GetMapping("/doctor/{doctorId}")
    public List<ConsultationResponse> byDoctor(@PathVariable("doctorId") Long doctorId, Authentication auth) {
        return service.getByDoctor(doctorId, userId(auth));
    }

    @PostMapping("/{id}/start")
    public JoinResponse start(@PathVariable("id") Long id, Authentication auth) {
        return service.start(id, userId(auth));
    }

    @PostMapping("/{id}/join")
    public JoinResponse join(@PathVariable("id") Long id, Authentication auth) {
        return service.join(id, userId(auth), role(auth));
    }

    @PostMapping("/{id}/end")
    public ConsultationResponse end(@PathVariable("id") Long id, Authentication auth) {
        return service.end(id, userId(auth));
    }

    @PostMapping("/{id}/cancel")
    public ConsultationResponse cancel(@PathVariable("id") Long id, Authentication auth) {
        return service.cancel(id, userId(auth), role(auth));
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }

    private String role(Authentication auth) {
        return auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
    }
}
