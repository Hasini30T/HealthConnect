package com.healthconnect.appointment.service;

import java.util.List;

import com.healthconnect.appointment.client.DoctorClient;
import com.healthconnect.appointment.client.PatientClient;
import com.healthconnect.appointment.dto.AppointmentDtos.*;
import com.healthconnect.appointment.dto.DoctorDto;
import com.healthconnect.appointment.dto.PatientDto;
import com.healthconnect.appointment.entity.Appointment;
import com.healthconnect.appointment.entity.AppointmentStatus;
import com.healthconnect.appointment.exception.ApiException;
import com.healthconnect.appointment.repository.AppointmentRepository;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AppointmentService {

    private final AppointmentRepository repository;
    private final PatientClient patientClient;
    private final DoctorClient doctorClient;

    public AppointmentService(AppointmentRepository repository, PatientClient patientClient,
                              DoctorClient doctorClient) {
        this.repository = repository;
        this.patientClient = patientClient;
        this.doctorClient = doctorClient;
    }

    /** Book an appointment: validates patient + doctor through Feign, then checks the time slot. */
    public AppointmentResponse book(Long patientId, BookRequest req) {
        PatientDto patient = fetchPatient(patientId);
        DoctorDto doctor = fetchDoctor(req.doctorId());

        if (!Boolean.TRUE.equals(doctor.available())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Doctor is currently not available");
        }
        if (repository.existsByDoctorIdAndAppointmentTimeAndStatus(
                req.doctorId(), req.appointmentTime(), AppointmentStatus.BOOKED)) {
            throw new ApiException(HttpStatus.CONFLICT, "Doctor already has an appointment at this time");
        }

        Appointment a = new Appointment();
        a.setPatientId(patientId);
        a.setPatientName(patient.name());
        a.setDoctorId(doctor.id());
        a.setDoctorName(doctor.name());
        a.setAppointmentTime(req.appointmentTime());
        a.setReason(req.reason());
        a.setStatus(AppointmentStatus.BOOKED);
        return toResponse(repository.save(a));
    }

    public AppointmentResponse getById(Long id, Long callerId, String role) {
        Appointment a = findOrThrow(id);
        boolean isOwnerPatient = "PATIENT".equals(role) && a.getPatientId().equals(callerId);
        boolean isOwnerDoctor = "DOCTOR".equals(role) && a.getDoctorId().equals(callerId);
        if (!isOwnerPatient && !isOwnerDoctor) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot view this appointment");
        }
        return toResponse(a);
    }

    public List<AppointmentResponse> getByPatient(Long patientId, Long callerId) {
        if (!patientId.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can view only your own appointments");
        }
        return repository.findByPatientIdOrderByAppointmentTimeDesc(patientId).stream().map(this::toResponse).toList();
    }

    public List<AppointmentResponse> getByDoctor(Long doctorId, Long callerId) {
        if (!doctorId.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can view only your own appointments");
        }
        return repository.findByDoctorIdOrderByAppointmentTimeDesc(doctorId).stream().map(this::toResponse).toList();
    }

    public AppointmentResponse cancel(Long id, Long patientId) {
        Appointment a = findOrThrow(id);
        if (!a.getPatientId().equals(patientId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can cancel only your own appointments");
        }
        if (a.getStatus() != AppointmentStatus.BOOKED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only BOOKED appointments can be cancelled");
        }
        a.setStatus(AppointmentStatus.CANCELLED);
        return toResponse(repository.save(a));
    }

    /** Called by the doctor, or by prescription-service (through Feign) after writing a prescription. */
    public AppointmentResponse complete(Long id, Long doctorId) {
        Appointment a = findOrThrow(id);
        if (!a.getDoctorId().equals(doctorId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can complete only your own appointments");
        }
        if (a.getStatus() != AppointmentStatus.BOOKED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only BOOKED appointments can be completed");
        }
        a.setStatus(AppointmentStatus.COMPLETED);
        return toResponse(repository.save(a));
    }

    private PatientDto fetchPatient(Long id) {
        try {
            return patientClient.getPatient(id);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Patient not found");
        }
    }

    private DoctorDto fetchDoctor(Long id) {
        try {
            return doctorClient.getDoctor(id);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Doctor not found");
        }
    }

    private Appointment findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
    }

    private AppointmentResponse toResponse(Appointment a) {
        return new AppointmentResponse(a.getId(), a.getPatientId(), a.getDoctorId(), a.getPatientName(),
                a.getDoctorName(), a.getAppointmentTime(), a.getReason(), a.getStatus().name());
    }
}
