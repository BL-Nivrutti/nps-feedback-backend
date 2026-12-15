package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateSurveyFormRequest {

    @NotBlank(message = "Form name is required")
    @Size(max = 200, message = "Form name must not exceed 200 characters")
    private String name;

    private String description;

    @NotNull(message = "CoE ID is required")
    private Long coeId;

    @NotNull(message = "Lab type ID is required")
    private Long labTypeId;

    @NotNull(message = "Academic year ID is required")
    private Long academicYearId;

    @NotNull(message = "Semester ID is required")
    private Long semesterId;
}
