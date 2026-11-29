package com.healthconnect.payment.client;

import com.healthconnect.payment.dto.AppointmentDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "appointment-service") // resolved through Eureka
public interface AppointmentClient {

    @GetMapping("/api/appointments/{id}")
    AppointmentDto getAppointment(@PathVariable("id") Long id);
}
