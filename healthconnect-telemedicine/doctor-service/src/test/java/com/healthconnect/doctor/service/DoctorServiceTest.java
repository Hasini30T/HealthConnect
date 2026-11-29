package com.healthconnect.doctor.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.healthconnect.doctor.dto.DoctorDtos.*;
import com.healthconnect.doctor.entity.Doctor;
import com.healthconnect.doctor.exception.ApiException;
import com.healthconnect.doctor.repository.DoctorRepository;
import com.healthconnect.doctor.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class DoctorServiceTest {

    @Mock DoctorRepository repository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtUtil jwtUtil;
    @InjectMocks DoctorService service;

    private Doctor doctor() {
        Doctor d = new Doctor();
        d.setId(1L);
        d.setName("Dr. Rao");
        d.setEmail("rao@mail.com");
        d.setPassword("HASH");
        d.setSpecialization("Cardiology");
        d.setExperienceYears(10);
        d.setConsultationFee(500.0);
        d.setAvailable(true);
        return d;
    }

    @Test
    void register_newDoctor_isAvailableByDefault() {
        when(repository.existsByEmail("rao@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("secret1")).thenReturn("HASH");
        when(repository.save(any(Doctor.class))).thenAnswer(inv -> {
            Doctor d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        DoctorResponse response = service.register(
                new RegisterRequest("Dr. Rao", "rao@mail.com", "secret1", "Cardiology", 10, 500.0));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.available()).isTrue();
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        when(repository.existsByEmail("rao@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(
                new RegisterRequest("Dr. Rao", "rao@mail.com", "secret1", "Cardiology", 10, 500.0)))
                .isInstanceOf(ApiException.class)
                .hasMessage("Email already registered");
    }

    @Test
    void list_withSpecialization_filtersByIt() {
        when(repository.findBySpecializationIgnoreCase("cardiology")).thenReturn(List.of(doctor()));

        assertThat(service.list("cardiology")).hasSize(1);
        verify(repository).findBySpecializationIgnoreCase("cardiology");
    }

    @Test
    void setAvailability_ownProfile_updatesFlag() {
        when(repository.findById(1L)).thenReturn(Optional.of(doctor()));
        when(repository.save(any(Doctor.class))).thenAnswer(inv -> inv.getArgument(0));

        DoctorResponse response = service.setAvailability(1L, false, 1L);

        assertThat(response.available()).isFalse();
    }

    @Test
    void setAvailability_otherDoctor_throwsForbidden() {
        assertThatThrownBy(() -> service.setAvailability(1L, false, 2L))
                .isInstanceOf(ApiException.class)
                .hasMessage("You can change only your own availability");
    }
}
