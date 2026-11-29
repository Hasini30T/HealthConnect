package com.healthconnect.video.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.*;

public class VideoDtos {

    public record CreateRequest(@NotNull Long appointmentId) {
    }

    public record ConsultationResponse(Long id, Long appointmentId, Long patientId, Long doctorId,
                                       String patientName, String doctorName, LocalDateTime appointmentTime,
                                       String roomName, String meetingLink, String status,
                                       LocalDateTime createdAt, LocalDateTime startedAt, LocalDateTime endedAt,
                                       LocalDateTime patientJoinedAt, LocalDateTime doctorJoinedAt) {
    }

    /** What the frontend needs to open the Jitsi Meet iframe (or the link in a new tab). */
    public record JoinResponse(Long consultationId, String roomName, String meetingLink, String jitsiDomain,
                               String displayName, String role, String status) {
    }
}
