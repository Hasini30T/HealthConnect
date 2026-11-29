package com.healthconnect.payment.repository;

import java.util.List;

import com.healthconnect.payment.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByPaymentIdOrderByIdDesc(Long paymentId);
}
