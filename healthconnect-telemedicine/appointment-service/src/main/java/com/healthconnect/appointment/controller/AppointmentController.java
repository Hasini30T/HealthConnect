package com.healthconnect.appointment.controller;

import java.util.List;

import com.healthconnect.appointment.dto.AppointmentDtos.*;
import com.healthconnect.appointment.service.AppointmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(@Valid @RequestBody BookRequest request, Authentication auth) {
        return service.book(userId(auth), request);
    }

    @GetMapping("/{id}")
    public AppointmentResponse getById(@PathVariable("id") Long id, Authentication auth) {
        return service.getById(id, userId(auth), role(auth));
    }

    @GetMapping("/patient/{patientId}")
    public List<AppointmentResponse> byPatient(@PathVariable("patientId") Long patientId, Authentication auth) {
        return service.getByPatient(patientId, userId(auth));
    }

    @GetMapping("/doctor/{doctorId}")
    public List<AppointmentResponse> byDoctor(@PathVariable("doctorId") Long doctorId, Authentication auth) {
        return service.getByDoctor(doctorId, userId(auth));
    }

    @PutMapping("/{id}/cancel")
    public AppointmentResponse cancel(@PathVariable("id") Long id, Authentication auth) {
        return service.cancel(id, userId(auth));
    }

    @PutMapping("/{id}/complete")
    public AppointmentResponse complete(@PathVariable("id") Long id, Authentication auth) {
        return service.complete(id, userId(auth));
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }

    private String role(Authentication auth) {
        return auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
    }
}
