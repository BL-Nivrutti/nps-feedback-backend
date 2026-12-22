package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormQuestionItemRequest {

    @NotNull(message = "Question ID is required")
    private Long questionId;

    private Boolean isRequired;

    private String rewordedText;
}
