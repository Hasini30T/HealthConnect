package com.healthconnect.video.client;

import com.healthconnect.video.dto.PaymentStatusDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "payment-service")
public interface PaymentClient {

    @GetMapping("/api/payments/appointment/{appointmentId}/status")
    PaymentStatusDto getPaymentStatus(@PathVariable("appointmentId") Long appointmentId);
}
