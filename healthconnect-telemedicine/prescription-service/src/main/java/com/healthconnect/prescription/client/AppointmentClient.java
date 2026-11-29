package com.healthconnect.prescription.client;

import com.healthconnect.prescription.dto.AppointmentDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

@FeignClient(name = "appointment-service")
public interface AppointmentClient {

    @GetMapping("/api/appointments/{id}")
    AppointmentDto getAppointment(@PathVariable("id") Long id);

    @PutMapping("/api/appointments/{id}/complete")
    AppointmentDto completeAppointment(@PathVariable("id") Long id);
}
