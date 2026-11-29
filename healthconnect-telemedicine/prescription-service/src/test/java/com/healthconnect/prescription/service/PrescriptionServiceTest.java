package com.healthconnect.prescription.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import com.healthconnect.prescription.client.AppointmentClient;
import com.healthconnect.prescription.dto.AppointmentDto;
import com.healthconnect.prescription.dto.PrescriptionDtos.*;
import com.healthconnect.prescription.entity.Prescription;
import com.healthconnect.prescription.exception.ApiException;
import com.healthconnect.prescription.repository.PrescriptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PrescriptionServiceTest {

    @Mock PrescriptionRepository repository;
    @Mock AppointmentClient appointmentClient;
    @InjectMocks PrescriptionService service;

    private AppointmentDto appointment(String status) {
        return new AppointmentDto(5L, 1L, 2L, "Asha", "Dr. Rao", LocalDateTime.now(), "Chest pain", status);
    }

    private CreateRequest request() {
        return new CreateRequest(5L, "Mild angina", "Aspirin 75mg", "Rest for a week");
    }

    @Test
    void create_forOwnBookedAppointment_savesAndCompletesAppointment() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));
        when(repository.existsByAppointmentId(5L)).thenReturn(false);
        when(repository.save(any(Prescription.class))).thenAnswer(inv -> {
            Prescription p = inv.getArgument(0);
            p.setId(9L);
            return p;
        });

        PrescriptionResponse response = service.create(2L, request());

        assertThat(response.id()).isEqualTo(9L);
        assertThat(response.patientId()).isEqualTo(1L);
        verify(appointmentClient).completeAppointment(5L); // Feign call to appointment-service
    }

    @Test
    void create_forAnotherDoctorsAppointment_throwsForbidden() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));

        assertThatThrownBy(() -> service.create(99L, request()))
                .isInstanceOf(ApiException.class)
                .hasMessage("You can prescribe only for your own appointments");
        verify(repository, never()).save(any());
    }

    @Test
    void create_forCancelledAppointment_throwsBadRequest() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("CANCELLED"));

        assertThatThrownBy(() -> service.create(2L, request()))
                .isInstanceOf(ApiException.class)
                .hasMessage("Cannot prescribe for a cancelled appointment");
    }

    @Test
    void create_whenPrescriptionAlreadyExists_throwsConflict() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("COMPLETED"));
        when(repository.existsByAppointmentId(5L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(2L, request()))
                .isInstanceOf(ApiException.class)
                .hasMessage("Prescription already exists for this appointment");
    }

    @Test
    void getByPatient_otherPatient_throwsForbidden() {
        assertThatThrownBy(() -> service.getByPatient(1L, 2L))
                .isInstanceOf(ApiException.class)
                .hasMessage("You can view only your own prescriptions");
    }
}
