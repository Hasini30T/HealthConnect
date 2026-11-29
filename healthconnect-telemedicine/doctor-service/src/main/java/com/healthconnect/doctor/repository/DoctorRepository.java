package com.healthconnect.doctor.repository;

import java.util.List;
import java.util.Optional;

import com.healthconnect.doctor.entity.Doctor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    Optional<Doctor> findByEmail(String email);
    boolean existsByEmail(String email);
    List<Doctor> findBySpecializationIgnoreCase(String specialization);
}
