package com.healthconnect.patient.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.healthconnect.patient.dto.PatientDtos.*;
import com.healthconnect.patient.entity.Patient;
import com.healthconnect.patient.exception.ApiException;
import com.healthconnect.patient.repository.PatientRepository;
import com.healthconnect.patient.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock PatientRepository repository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtUtil jwtUtil;
    @InjectMocks PatientService service;

    private RegisterRequest registerRequest() {
        return new RegisterRequest("Asha", "asha@mail.com", "secret1", 25, "F", "9876543210");
    }

    private Patient savedPatient() {
        Patient p = new Patient();
        p.setId(1L);
        p.setName("Asha");
        p.setEmail("asha@mail.com");
        p.setPassword("HASH");
        return p;
    }

    @Test
    void register_savesPatientWithHashedPassword() {
        when(repository.existsByEmail("asha@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("secret1")).thenReturn("HASH");
        when(repository.save(any(Patient.class))).thenAnswer(inv -> {
            Patient p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        PatientResponse response = service.register(registerRequest());

        ArgumentCaptor<Patient> captor = ArgumentCaptor.forClass(Patient.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getPassword()).isEqualTo("HASH");
        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("asha@mail.com");
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        when(repository.existsByEmail("asha@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(registerRequest()))
                .isInstanceOf(ApiException.class)
                .hasMessage("Email already registered");
        verify(repository, never()).save(any());
    }

    @Test
    void login_validCredentials_returnsToken() {
        when(repository.findByEmail("asha@mail.com")).thenReturn(Optional.of(savedPatient()));
        when(passwordEncoder.matches("secret1", "HASH")).thenReturn(true);
        when(jwtUtil.generateToken("asha@mail.com", 1L, "PATIENT", "Asha")).thenReturn("token123");

        LoginResponse response = service.login(new LoginRequest("asha@mail.com", "secret1"));

        assertThat(response.token()).isEqualTo("token123");
        assertThat(response.role()).isEqualTo("PATIENT");
    }

    @Test
    void login_wrongPassword_throwsUnauthorized() {
        when(repository.findByEmail("asha@mail.com")).thenReturn(Optional.of(savedPatient()));
        when(passwordEncoder.matches("wrong", "HASH")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("asha@mail.com", "wrong")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    void update_otherUsersProfile_throwsForbidden() {
        UpdateRequest req = new UpdateRequest("New", 30, "F", "9876543210");

        assertThatThrownBy(() -> service.update(1L, req, 2L))
                .isInstanceOf(ApiException.class)
                .hasMessage("You can update only your own profile");
    }
}
