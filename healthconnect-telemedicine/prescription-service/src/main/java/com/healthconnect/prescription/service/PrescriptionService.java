package com.healthconnect.prescription.service;

import java.util.List;

import com.healthconnect.prescription.client.AppointmentClient;
import com.healthconnect.prescription.dto.AppointmentDto;
import com.healthconnect.prescription.dto.PrescriptionDtos.*;
import com.healthconnect.prescription.entity.Prescription;
import com.healthconnect.prescription.exception.ApiException;
import com.healthconnect.prescription.repository.PrescriptionRepository;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PrescriptionService {

    private final PrescriptionRepository repository;
    private final AppointmentClient appointmentClient;

    public PrescriptionService(PrescriptionRepository repository, AppointmentClient appointmentClient) {
        this.repository = repository;
        this.appointmentClient = appointmentClient;
    }

    /**
     * Doctor writes a prescription for one of their own appointments.
     * After saving, appointment-service is called (Feign) to mark the appointment COMPLETED.
     */
    @Transactional
    public PrescriptionResponse create(Long doctorId, CreateRequest req) {
        AppointmentDto appointment = fetchAppointment(req.appointmentId());

        if (!appointment.doctorId().equals(doctorId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can prescribe only for your own appointments");
        }
        if ("CANCELLED".equals(appointment.status())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot prescribe for a cancelled appointment");
        }
        if (repository.existsByAppointmentId(req.appointmentId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Prescription already exists for this appointment");
        }

        Prescription p = new Prescription();
        p.setAppointmentId(appointment.id());
        p.setPatientId(appointment.patientId());
        p.setDoctorId(doctorId);
        p.setPatientName(appointment.patientName());
        p.setDoctorName(appointment.doctorName());
        p.setDiagnosis(req.diagnosis());
        p.setMedicines(req.medicines());
        p.setNotes(req.notes());
        Prescription saved = repository.save(p);

        if ("BOOKED".equals(appointment.status())) {
            appointmentClient.completeAppointment(appointment.id());
        }
        return toResponse(saved);
    }

    public PrescriptionResponse getById(Long id, Long callerId, String role) {
        Prescription p = repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Prescription not found"));
        checkAccess(p, callerId, role);
        return toResponse(p);
    }

    public PrescriptionResponse getByAppointment(Long appointmentId, Long callerId, String role) {
        Prescription p = repository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No prescription for this appointment"));
        checkAccess(p, callerId, role);
        return toResponse(p);
    }

    public List<PrescriptionResponse> getByPatient(Long patientId, Long callerId) {
        if (!patientId.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can view only your own prescriptions");
        }
        return repository.findByPatientIdOrderByCreatedAtDesc(patientId).stream().map(this::toResponse).toList();
    }

    public List<PrescriptionResponse> getByDoctor(Long doctorId, Long callerId) {
        if (!doctorId.equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can view only prescriptions written by you");
        }
        return repository.findByDoctorIdOrderByCreatedAtDesc(doctorId).stream().map(this::toResponse).toList();
    }

    private void checkAccess(Prescription p, Long callerId, String role) {
        boolean isPatient = "PATIENT".equals(role) && p.getPatientId().equals(callerId);
        boolean isDoctor = "DOCTOR".equals(role) && p.getDoctorId().equals(callerId);
        if (!isPatient && !isDoctor) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot view this prescription");
        }
    }

    private AppointmentDto fetchAppointment(Long id) {
        try {
            return appointmentClient.getAppointment(id);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Appointment not found");
        }
    }

    private PrescriptionResponse toResponse(Prescription p) {
        return new PrescriptionResponse(p.getId(), p.getAppointmentId(), p.getPatientId(), p.getDoctorId(),
                p.getPatientName(), p.getDoctorName(), p.getDiagnosis(), p.getMedicines(),
                p.getNotes(), p.getCreatedAt());
    }
}
