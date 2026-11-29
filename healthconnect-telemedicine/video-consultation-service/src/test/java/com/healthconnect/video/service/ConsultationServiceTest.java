package com.healthconnect.video.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import com.healthconnect.video.client.AppointmentClient;
import com.healthconnect.video.client.PaymentClient;
import com.healthconnect.video.dto.AppointmentDto;
import com.healthconnect.video.dto.PaymentStatusDto;
import com.healthconnect.video.dto.VideoDtos.*;
import com.healthconnect.video.entity.Consultation;
import com.healthconnect.video.entity.ConsultationStatus;
import com.healthconnect.video.exception.ApiException;
import com.healthconnect.video.repository.ConsultationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ConsultationServiceTest {

    @Mock ConsultationRepository repository;
    @Mock AppointmentClient appointmentClient;
    @Mock PaymentClient paymentClient;
    ConsultationService service;

    @BeforeEach
    void setUp() {
        service = new ConsultationService(repository, appointmentClient, paymentClient, "meet.jit.si", true);
        when(repository.save(any(Consultation.class))).thenAnswer(i -> {
            Consultation c = i.getArgument(0);
            if (c.getId() == null) c.setId(9L);
            return c;
        });
    }

    private AppointmentDto appointment(String status) {
        return new AppointmentDto(5L, 1L, 2L, "Asha", "Rao", LocalDateTime.now().plusDays(1), "Chest pain", status);
    }

    private Consultation consultation(ConsultationStatus status) {
        Consultation c = new Consultation();
        c.setId(9L);
        c.setAppointmentId(5L);
        c.setPatientId(1L);
        c.setDoctorId(2L);
        c.setPatientName("Asha");
        c.setDoctorName("Rao");
        c.setRoomName("HealthConnect-5-abc");
        c.setMeetingLink("https://meet.jit.si/HealthConnect-5-abc");
        c.setStatus(status);
        return c;
    }

    @Test
    void create_paidBookedAppointment_createsScheduledRoomWithJitsiLink() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));
        when(paymentClient.getPaymentStatus(5L)).thenReturn(new PaymentStatusDto(5L, true, "SUCCESS"));

        ConsultationResponse res = service.create(1L, "PATIENT", new CreateRequest(5L));

        assertThat(res.status()).isEqualTo("SCHEDULED");
        assertThat(res.meetingLink()).startsWith("https://meet.jit.si/HealthConnect-5-");
        assertThat(res.roomName()).startsWith("HealthConnect-5-");
    }

    @Test
    void create_unpaidAppointment_requiresPayment() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));
        when(paymentClient.getPaymentStatus(5L)).thenReturn(new PaymentStatusDto(5L, false, "NOT_PAID"));

        assertThatThrownBy(() -> service.create(1L, "PATIENT", new CreateRequest(5L)))
                .isInstanceOf(ApiException.class).hasMessageContaining("Payment is required");
        verify(repository, never()).save(any());
    }

    @Test
    void create_strangerIsForbidden() {
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));

        assertThatThrownBy(() -> service.create(77L, "PATIENT", new CreateRequest(5L)))
                .isInstanceOf(ApiException.class).hasMessageContaining("not part");
    }

    @Test
    void create_existingRoomIsReturnedAgain() {
        when(repository.findByAppointmentId(5L)).thenReturn(Optional.of(consultation(ConsultationStatus.SCHEDULED)));

        ConsultationResponse res = service.create(2L, "DOCTOR", new CreateRequest(5L));

        assertThat(res.id()).isEqualTo(9L);
        verify(repository, never()).save(any());
    }

    @Test
    void create_whenTwoRequestsRace_returnsTheExistingRoomInsteadOfFailing() {
        Consultation winner = consultation(ConsultationStatus.SCHEDULED);
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));
        when(paymentClient.getPaymentStatus(5L)).thenReturn(new PaymentStatusDto(5L, true, "SUCCESS"));
        // first lookup: no room yet; the insert then loses the race; second lookup: the winner's room
        when(repository.findByAppointmentId(5L)).thenReturn(Optional.empty(), Optional.of(winner));
        when(repository.save(any(Consultation.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        ConsultationResponse res = service.create(1L, "PATIENT", new CreateRequest(5L));

        assertThat(res.id()).isEqualTo(9L);
        assertThat(res.roomName()).isEqualTo("HealthConnect-5-abc");
    }

    @Test
    void patientCannotJoinBeforeDoctorStarts() {
        when(repository.findById(9L)).thenReturn(Optional.of(consultation(ConsultationStatus.SCHEDULED)));

        assertThatThrownBy(() -> service.join(9L, 1L, "PATIENT"))
                .isInstanceOf(ApiException.class).hasMessageContaining("not started");
    }

    @Test
    void doctorStart_thenPatientJoin_works() {
        Consultation c = consultation(ConsultationStatus.SCHEDULED);
        when(repository.findById(9L)).thenReturn(Optional.of(c));
        when(appointmentClient.getAppointment(5L)).thenReturn(appointment("BOOKED"));
        when(paymentClient.getPaymentStatus(5L)).thenReturn(new PaymentStatusDto(5L, true, "SUCCESS"));

        JoinResponse started = service.start(9L, 2L);
        assertThat(started.status()).isEqualTo("IN_PROGRESS");
        assertThat(started.displayName()).isEqualTo("Dr. Rao");

        JoinResponse joined = service.join(9L, 1L, "PATIENT");
        assertThat(joined.displayName()).isEqualTo("Asha");
        assertThat(c.getPatientJoinedAt()).isNotNull();
    }

    @Test
    void end_onlyWhenInProgress() {
        when(repository.findById(9L)).thenReturn(Optional.of(consultation(ConsultationStatus.SCHEDULED)));

        assertThatThrownBy(() -> service.end(9L, 2L)).isInstanceOf(ApiException.class);

        Consultation running = consultation(ConsultationStatus.IN_PROGRESS);
        when(repository.findById(9L)).thenReturn(Optional.of(running));
        assertThat(service.end(9L, 2L).status()).isEqualTo("COMPLETED");
        assertThat(running.getEndedAt()).isNotNull();
    }

    @Test
    void doctorCannotStartSomeoneElsesConsultation() {
        when(repository.findById(9L)).thenReturn(Optional.of(consultation(ConsultationStatus.SCHEDULED)));

        assertThatThrownBy(() -> service.start(9L, 99L)).isInstanceOf(ApiException.class);
    }
}
