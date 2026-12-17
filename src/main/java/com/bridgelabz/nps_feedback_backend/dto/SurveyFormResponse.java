package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurveyFormResponse {

    private Long formId;
    private String name;
    private String description;
    private Long coeId;
    private Long labTypeId;
    private Long academicYearId;
    private Long semesterId;
    private Integer version;
    private FormStatus status;
    private Instant createdAt;
    private long assignedLabCount;
}
