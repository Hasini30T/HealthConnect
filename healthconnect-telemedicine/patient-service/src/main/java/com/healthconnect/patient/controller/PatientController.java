package com.healthconnect.patient.controller;

import com.healthconnect.patient.dto.PatientDtos.*;
import com.healthconnect.patient.service.PatientService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public PatientResponse register(@Valid @RequestBody RegisterRequest request) {
        return service.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @GetMapping("/{id}")
    public PatientResponse getById(@PathVariable("id") Long id) {
        return service.getById(id);
    }
    @PutMapping("/{id}")
    public PatientResponse update(@PathVariable("id") Long id,
                                  @Valid @RequestBody UpdateRequest request,
                                  Authentication auth) {
        return service.update(id, request, (Long) auth.getPrincipal());
    }
}
