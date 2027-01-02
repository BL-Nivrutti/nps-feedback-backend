package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.InvitationDeliveryStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaveInvitationAdminResponse {
    private Long invitationId;
    private Long waveId;
    private Long labId;
    private String labCode;
    private String learnerId;
    private String learnerName;
    private String learnerEmail;
    /** Populated only for SURVEY_ADMIN; masked (null) for COE_ADMIN per UC-05. */
    private String token;
    private boolean active;
    private Instant disabledAt;
    private InvitationDeliveryStatus deliveryStatus;
    /** Computed display status: RESPONDED if respondedAt != null, otherwise deliveryStatus name. */
    private String status;
    private Instant sentAt;
    private Instant respondedAt;
    private Instant createdAt;
}
