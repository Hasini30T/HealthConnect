package com.healthconnect.payment.repository;

import java.util.List;
import java.util.Optional;

import com.healthconnect.payment.entity.Payment;
import com.healthconnect.payment.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByPatientIdOrderByCreatedAtDesc(Long patientId);
    List<Payment> findByDoctorIdOrderByCreatedAtDesc(Long doctorId);
    List<Payment> findByAppointmentIdOrderByIdDesc(Long appointmentId);
    Optional<Payment> findFirstByAppointmentIdAndStatusOrderByIdDesc(Long appointmentId, PaymentStatus status);
    boolean existsByAppointmentIdAndStatusAndRefundedFalse(Long appointmentId, PaymentStatus status);
}
