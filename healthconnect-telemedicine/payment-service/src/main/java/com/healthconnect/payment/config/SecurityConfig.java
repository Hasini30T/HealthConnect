package com.healthconnect.payment.config;

import com.healthconnect.payment.security.JwtFilter;
import com.healthconnect.payment.security.JwtUtil;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtUtil jwtUtil) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/error").permitAll()
                // only the patient pays
                .requestMatchers(HttpMethod.POST, "/api/payments/initiate", "/api/payments/verify",
                        "/api/payments/simulate").hasRole("PATIENT")
                .requestMatchers(HttpMethod.POST, "/api/payments/*/failed").hasRole("PATIENT")
                .requestMatchers("/api/payments/patient/**").hasRole("PATIENT")
                .requestMatchers("/api/payments/doctor/**").hasRole("DOCTOR")
                // everything else (get one, invoice, refund, status, config) is checked in the service
                .anyRequest().authenticated())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .addFilterBefore(new JwtFilter(jwtUtil), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
