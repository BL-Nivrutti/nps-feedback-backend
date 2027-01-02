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
public class WaveLabResponse {
    private Long waveLabId;
    private Long waveId;
    private Long labId;
    private String linkToken;
    private boolean active;
    private Instant disabledAt;
    private Instant createdAt;
}
