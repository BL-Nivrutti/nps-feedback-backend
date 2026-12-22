package com.bridgelabz.nps_feedback_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurveyAssignmentResponse {

    private Long formId;
    private Long labId;
    private String labCode;
    private Integer learnerCount;
    private Long assignedByUserId;
    private String assignedByName;
    private Instant assignedAt;
}
