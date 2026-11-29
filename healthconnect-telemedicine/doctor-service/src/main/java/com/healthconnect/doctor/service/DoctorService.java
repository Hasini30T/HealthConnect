package com.healthconnect.doctor.service;

import java.util.List;

import com.healthconnect.doctor.dto.DoctorDtos.*;
import com.healthconnect.doctor.entity.Doctor;
import com.healthconnect.doctor.exception.ApiException;
import com.healthconnect.doctor.repository.DoctorRepository;
import com.healthconnect.doctor.security.JwtUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class DoctorService {

    private final DoctorRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public DoctorService(DoctorRepository repository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public DoctorResponse register(RegisterRequest req) {
        if (repository.existsByEmail(req.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }
        Doctor doctor = new Doctor();
        doctor.setName(req.name());
        doctor.setEmail(req.email());
        doctor.setPassword(passwordEncoder.encode(req.password()));
        doctor.setSpecialization(req.specialization());
        doctor.setExperienceYears(req.experienceYears());
        doctor.setConsultationFee(req.consultationFee());
        doctor.setAvailable(true);
        return toResponse(repository.save(doctor));
    }

    public LoginResponse login(LoginRequest req) {
        Doctor doctor = repository.findByEmail(req.email())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(req.password(), doctor.getPassword())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        String token = jwtUtil.generateToken(doctor.getEmail(), doctor.getId(), "DOCTOR", doctor.getName());
        return new LoginResponse(token, doctor.getId(), doctor.getName(), "DOCTOR");
    }

    public List<DoctorResponse> list(String specialization) {
        List<Doctor> doctors = (specialization == null || specialization.isBlank())
                ? repository.findAll()
                : repository.findBySpecializationIgnoreCase(specialization);
        return doctors.stream().map(this::toResponse).toList();
    }

    public DoctorResponse getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    public DoctorResponse setAvailability(Long id, boolean available, Long callerId) {
        if (!id.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can change only your own availability");
        }
        Doctor doctor = findOrThrow(id);
        doctor.setAvailable(available);
        return toResponse(repository.save(doctor));
    }

    private Doctor findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Doctor not found"));
    }

    private DoctorResponse toResponse(Doctor d) {
        return new DoctorResponse(d.getId(), d.getName(), d.getEmail(), d.getSpecialization(),
                d.getExperienceYears(), d.getConsultationFee(), d.isAvailable());
    }
}
