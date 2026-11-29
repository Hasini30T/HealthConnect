package com.healthconnect.video.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.healthconnect.video.client.AppointmentClient;
import com.healthconnect.video.client.PaymentClient;
import com.healthconnect.video.dto.AppointmentDto;
import com.healthconnect.video.dto.PaymentStatusDto;
import com.healthconnect.video.dto.VideoDtos.*;
import com.healthconnect.video.entity.Consultation;
import com.healthconnect.video.entity.ConsultationStatus;
import com.healthconnect.video.exception.ApiException;
import com.healthconnect.video.repository.ConsultationRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ConsultationService {

    private final ConsultationRepository repository;
    private final AppointmentClient appointmentClient;
    private final PaymentClient paymentClient;
    private final String jitsiDomain;
    private final boolean requirePayment;

    public ConsultationService(ConsultationRepository repository, AppointmentClient appointmentClient,
                               PaymentClient paymentClient,
                               @Value("${jitsi.domain:meet.jit.si}") String jitsiDomain,
                               @Value("${video.require-payment:true}") boolean requirePayment) {
        this.repository = repository;
        this.appointmentClient = appointmentClient;
        this.paymentClient = paymentClient;
        this.jitsiDomain = jitsiDomain;
        this.requirePayment = requirePayment;
    }

    /**
     * Creates the video room for an appointment (patient or doctor of that appointment can do it).
     * Safe to call again: the existing room is returned.
     */
    public ConsultationResponse create(Long callerId, String role, CreateRequest req) {
        Consultation existing = repository.findByAppointmentId(req.appointmentId()).orElse(null);
        if (existing != null) {
            checkParty(existing, callerId, role);
            return toResponse(existing);
        }

        AppointmentDto appointment = fetchAppointment(req.appointmentId());
        checkParty(appointment, callerId, role);
        requireBooked(appointment);
        ensurePaid(appointment.id());

        String roomName = "HealthConnect-" + appointment.id() + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 16);

        Consultation c = new Consultation();
        c.setAppointmentId(appointment.id());
        c.setPatientId(appointment.patientId());
        c.setDoctorId(appointment.doctorId());
        c.setPatientName(appointment.patientName());
        c.setDoctorName(appointment.doctorName());
        c.setAppointmentTime(appointment.appointmentTime());
        c.setRoomName(roomName);
        c.setMeetingLink("https://" + jitsiDomain + "/" + roomName);
        c.setStatus(ConsultationStatus.SCHEDULED);
        try {
            return toResponse(repository.save(c));
        } catch (DataIntegrityViolationException e) {
            // Two requests created the room at the same moment (appointmentId is unique). The other request
            // won, so return its room instead of failing - create() stays idempotent.
            Consultation winner = repository.findByAppointmentId(req.appointmentId()).orElseThrow(() -> e);
            checkParty(winner, callerId, role);
            return toResponse(winner);
        }
    }

    public ConsultationResponse getById(Long id, Long callerId, String role) {
        Consultation c = findOrThrow(id);
        checkParty(c, callerId, role);
        return toResponse(c);
    }

    public ConsultationResponse getByAppointment(Long appointmentId, Long callerId, String role) {
        Consultation c = repository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "No video consultation exists for this appointment yet"));
        checkParty(c, callerId, role);
        return toResponse(c);
    }

    public List<ConsultationResponse> getByPatient(Long patientId, Long callerId) {
        if (!patientId.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can view only your own consultations");
        }
        return repository.findByPatientIdOrderByCreatedAtDesc(patientId).stream().map(this::toResponse).toList();
    }

    public List<ConsultationResponse> getByDoctor(Long doctorId, Long callerId) {
        if (!doctorId.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can view only your own consultations");
        }
        return repository.findByDoctorIdOrderByCreatedAtDesc(doctorId).stream().map(this::toResponse).toList();
    }

    /** Doctor opens the consultation: SCHEDULED -> IN_PROGRESS. Calling it again just returns the join details. */
    public JoinResponse start(Long id, Long doctorId) {
        Consultation c = findOrThrow(id);
        checkParty(c, doctorId, "DOCTOR");
        if (c.getStatus() == ConsultationStatus.COMPLETED || c.getStatus() == ConsultationStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Consultation is already " + c.getStatus());
        }
        requireBooked(fetchAppointment(c.getAppointmentId()));
        ensurePaid(c.getAppointmentId());

        if (c.getStatus() == ConsultationStatus.SCHEDULED) {
            c.setStatus(ConsultationStatus.IN_PROGRESS);
            c.setStartedAt(LocalDateTime.now());
        }
        if (c.getDoctorJoinedAt() == null) {
            c.setDoctorJoinedAt(LocalDateTime.now());
        }
        return toJoinResponse(repository.save(c), "DOCTOR");
    }

    /** Patient (or doctor re-joining) enters a consultation that the doctor has started. */
    public JoinResponse join(Long id, Long callerId, String role) {
        Consultation c = findOrThrow(id);
        checkParty(c, callerId, role);
        if (c.getStatus() == ConsultationStatus.SCHEDULED) {
            throw new ApiException(HttpStatus.CONFLICT, "The doctor has not started the consultation yet. Please wait.");
        }
        if (c.getStatus() != ConsultationStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Consultation is " + c.getStatus() + " and cannot be joined");
        }
        requireBooked(fetchAppointment(c.getAppointmentId()));
        ensurePaid(c.getAppointmentId());

        if ("PATIENT".equals(role) && c.getPatientJoinedAt() == null) {
            c.setPatientJoinedAt(LocalDateTime.now());
        }
        if ("DOCTOR".equals(role) && c.getDoctorJoinedAt() == null) {
            c.setDoctorJoinedAt(LocalDateTime.now());
        }
        return toJoinResponse(repository.save(c), role);
    }

    /** Doctor ends the call: IN_PROGRESS -> COMPLETED. (The appointment itself is completed by the prescription.) */
    public ConsultationResponse end(Long id, Long doctorId) {
        Consultation c = findOrThrow(id);
        checkParty(c, doctorId, "DOCTOR");
        if (c.getStatus() != ConsultationStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only an IN_PROGRESS consultation can be ended");
        }
        c.setStatus(ConsultationStatus.COMPLETED);
        c.setEndedAt(LocalDateTime.now());
        return toResponse(repository.save(c));
    }

    /** Either party can cancel a consultation that has not started yet. */
    public ConsultationResponse cancel(Long id, Long callerId, String role) {
        Consultation c = findOrThrow(id);
        checkParty(c, callerId, role);
        if (c.getStatus() != ConsultationStatus.SCHEDULED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only a SCHEDULED consultation can be cancelled");
        }
        c.setStatus(ConsultationStatus.CANCELLED);
        return toResponse(repository.save(c));
    }

    // ------------------------------------------------------------------ helpers

    private void ensurePaid(Long appointmentId) {
        if (!requirePayment) {
            return;
        }
        PaymentStatusDto status;
        try {
            status = paymentClient.getPaymentStatus(appointmentId);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "Payment is required before the video consultation");
        }
        if (!status.paid()) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED,
                    "Payment is required before the video consultation (payment status: " + status.status() + ")");
        }
    }

    private void requireBooked(AppointmentDto appointment) {
        if (!"BOOKED".equals(appointment.status())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Appointment is " + appointment.status() + " - video consultation is available only for BOOKED appointments");
        }
    }

    private void checkParty(Consultation c, Long callerId, String role) {
        boolean patient = "PATIENT".equals(role) && c.getPatientId().equals(callerId);
        boolean doctor = "DOCTOR".equals(role) && c.getDoctorId().equals(callerId);
        if (!patient && !doctor) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not part of this consultation");
        }
    }

    private void checkParty(AppointmentDto a, Long callerId, String role) {
        boolean patient = "PATIENT".equals(role) && a.patientId().equals(callerId);
        boolean doctor = "DOCTOR".equals(role) && a.doctorId().equals(callerId);
        if (!patient && !doctor) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not part of this appointment");
        }
    }

    private Consultation findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Consultation not found"));
    }

    private AppointmentDto fetchAppointment(Long id) {
        try {
            return appointmentClient.getAppointment(id);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Appointment not found");
        }
    }

    private JoinResponse toJoinResponse(Consultation c, String role) {
        String displayName = "DOCTOR".equals(role) ? "Dr. " + c.getDoctorName() : c.getPatientName();
        return new JoinResponse(c.getId(), c.getRoomName(), c.getMeetingLink(), jitsiDomain, displayName, role,
                c.getStatus().name());
    }

    private ConsultationResponse toResponse(Consultation c) {
        return new ConsultationResponse(c.getId(), c.getAppointmentId(), c.getPatientId(), c.getDoctorId(),
                c.getPatientName(), c.getDoctorName(), c.getAppointmentTime(), c.getRoomName(), c.getMeetingLink(),
                c.getStatus().name(), c.getCreatedAt(), c.getStartedAt(), c.getEndedAt(),
                c.getPatientJoinedAt(), c.getDoctorJoinedAt());
    }
}
