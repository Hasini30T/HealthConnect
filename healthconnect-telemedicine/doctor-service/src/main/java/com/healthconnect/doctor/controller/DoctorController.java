package com.healthconnect.doctor.controller;

import java.util.List;

import com.healthconnect.doctor.dto.DoctorDtos.*;
import com.healthconnect.doctor.service.DoctorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    private final DoctorService service;

    public DoctorController(DoctorService service) {
        this.service = service;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public DoctorResponse register(@Valid @RequestBody RegisterRequest request) {
        return service.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @GetMapping
    public List<DoctorResponse> list(@RequestParam(name = "specialization", required = false) String specialization) {
        return service.list(specialization);
    }

    @GetMapping("/{id}")
    public DoctorResponse getById(@PathVariable("id") Long id) {
        return service.getById(id);
    }

    @PutMapping("/{id}/availability")
    public DoctorResponse setAvailability(@PathVariable("id") Long id,
                                          @RequestParam("available") boolean available,
                                          Authentication auth) {
        return service.setAvailability(id, available, (Long) auth.getPrincipal());
    }
}
