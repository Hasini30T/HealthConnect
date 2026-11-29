package com.healthconnect.patient.service;

import com.healthconnect.patient.dto.PatientDtos.*;
import com.healthconnect.patient.entity.Patient;
import com.healthconnect.patient.exception.ApiException;
import com.healthconnect.patient.repository.PatientRepository;
import com.healthconnect.patient.security.JwtUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PatientService {

    private final PatientRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public PatientService(PatientRepository repository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public PatientResponse register(RegisterRequest req) {
        if (repository.existsByEmail(req.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }
        Patient patient = new Patient();
        patient.setName(req.name());
        patient.setEmail(req.email());
        patient.setPassword(passwordEncoder.encode(req.password())); // hash with BCrypt
        patient.setAge(req.age());
        patient.setGender(req.gender());
        patient.setPhone(req.phone());
        return toResponse(repository.save(patient));
    }

    public LoginResponse login(LoginRequest req) {
        Patient patient = repository.findByEmail(req.email())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(req.password(), patient.getPassword())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        String token = jwtUtil.generateToken(patient.getEmail(), patient.getId(), "PATIENT", patient.getName());
        return new LoginResponse(token, patient.getId(), patient.getName(), "PATIENT");
    }

    public PatientResponse getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    public PatientResponse update(Long id, UpdateRequest req, Long callerId) {
        if (!id.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can update only your own profile");
        }
        Patient patient = findOrThrow(id);
        patient.setName(req.name());
        patient.setAge(req.age());
        patient.setGender(req.gender());
        patient.setPhone(req.phone());
        return toResponse(repository.save(patient));
    }

    private Patient findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Patient not found"));
    }

    private PatientResponse toResponse(Patient p) {
        return new PatientResponse(p.getId(), p.getName(), p.getEmail(), p.getAge(), p.getGender(), p.getPhone());
    }
}
