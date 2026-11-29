package com.healthconnect.appointment.client;

import com.healthconnect.appointment.dto.PatientDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "patient-service") // resolved through Eureka
public interface PatientClient {

    @GetMapping("/api/patients/{id}")
    PatientDto getPatient(@PathVariable("id") Long id);
}
