package com.bridgelabz.nps_feedback_backend.dto;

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
public class UpdateSurveyFormRequest {

    @Size(max = 200, message = "Form name must not exceed 200 characters")
    private String name;

    private String description;
}
