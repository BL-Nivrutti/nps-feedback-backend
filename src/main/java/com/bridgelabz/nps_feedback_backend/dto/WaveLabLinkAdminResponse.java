package com.bridgelabz.nps_feedback_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaveLabLinkAdminResponse {
    private Long waveLabId;
    private Long waveId;
    private Long labId;
    private String labCode;
    private String linkToken;
    private boolean active;
    private Instant disabledAt;
    private long invitedCount;
    private long respondedCount;
    private long responseCount;
    private Instant createdAt;
}
