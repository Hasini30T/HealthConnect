package com.healthconnect.appointment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import com.healthconnect.appointment.client.DoctorClient;
import com.healthconnect.appointment.client.PatientClient;
import com.healthconnect.appointment.dto.AppointmentDtos.*;
import com.healthconnect.appointment.dto.DoctorDto;
import com.healthconnect.appointment.dto.PatientDto;
import com.healthconnect.appointment.entity.Appointment;
import com.healthconnect.appointment.entity.AppointmentStatus;
import com.healthconnect.appointment.exception.ApiException;
import com.healthconnect.appointment.repository.AppointmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock AppointmentRepository repository;
    @Mock PatientClient patientClient;
    @Mock DoctorClient doctorClient;
    @InjectMocks AppointmentService service;

    private final LocalDateTime time = LocalDateTime.now().plusDays(2);

    private PatientDto patient() {
        return new PatientDto(1L, "Asha", "asha@mail.com", 25, "F", "9876543210");
    }

    private DoctorDto doctor(boolean available) {
        return new DoctorDto(2L, "Dr. Rao", "rao@mail.com", "Cardiology", 10, 500.0, available);
    }

    private Appointment bookedAppointment() {
        Appointment a = new Appointment();
        a.setId(5L);
        a.setPatientId(1L);
        a.setDoctorId(2L);
        a.setStatus(AppointmentStatus.BOOKED);
        a.setAppointmentTime(time);
        return a;
    }

    @Test
    void book_validRequest_savesBookedAppointment() {
        when(patientClient.getPatient(1L)).thenReturn(patient());
        when(doctorClient.getDoctor(2L)).thenReturn(doctor(true));
        when(repository.existsByDoctorIdAndAppointmentTimeAndStatus(eq(2L), eq(time), eq(AppointmentStatus.BOOKED)))
                .thenReturn(false);
        when(repository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(10L);
            return a;
        });

        AppointmentResponse response = service.book(1L, new BookRequest(2L, time, "Chest pain"));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.status()).isEqualTo("BOOKED");
        assertThat(response.doctorName()).isEqualTo("Dr. Rao");
        assertThat(response.patientName()).isEqualTo("Asha");
    }

    @Test
    void book_doctorNotAvailable_throwsBadRequest() {
        when(patientClient.getPatient(1L)).thenReturn(patient());
        when(doctorClient.getDoctor(2L)).thenReturn(doctor(false));

        assertThatThrownBy(() -> service.book(1L, new BookRequest(2L, time, "Fever")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Doctor is currently not available");
        verify(repository, never()).save(any());
    }

    @Test
    void book_slotAlreadyTaken_throwsConflict() {
        when(patientClient.getPatient(1L)).thenReturn(patient());
        when(doctorClient.getDoctor(2L)).thenReturn(doctor(true));
        when(repository.existsByDoctorIdAndAppointmentTimeAndStatus(eq(2L), eq(time), eq(AppointmentStatus.BOOKED)))
                .thenReturn(true);

        assertThatThrownBy(() -> service.book(1L, new BookRequest(2L, time, "Fever")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Doctor already has an appointment at this time");
    }

    @Test
    void cancel_ownBookedAppointment_setsCancelled() {
        when(repository.findById(5L)).thenReturn(Optional.of(bookedAppointment()));
        when(repository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponse response = service.cancel(5L, 1L);

        assertThat(response.status()).isEqualTo("CANCELLED");
    }

    @Test
    void cancel_otherPatient_throwsForbidden() {
        when(repository.findById(5L)).thenReturn(Optional.of(bookedAppointment()));

        assertThatThrownBy(() -> service.cancel(5L, 99L))
                .isInstanceOf(ApiException.class)
                .hasMessage("You can cancel only your own appointments");
    }

    @Test
    void complete_byAssignedDoctor_setsCompleted() {
        when(repository.findById(5L)).thenReturn(Optional.of(bookedAppointment()));
        when(repository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponse response = service.complete(5L, 2L);

        assertThat(response.status()).isEqualTo("COMPLETED");
    }
}
