package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.WaveStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurveyWaveResponse {
    private Long waveId;
    private Long formId;
    private String formName;
    private Long coeId;
    private Integer waveNo;
    private String name;
    private Instant startAt;
    private Instant endAt;
    private WaveStatus status;
    private Long releasedBy;
    private Instant releasedAt;
    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;
}
