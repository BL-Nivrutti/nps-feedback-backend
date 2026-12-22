package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFormQuestionsRequest {

    @NotNull(message = "Questions list is required")
    @Valid
    private List<@NotNull(message = "Question item cannot be null") FormQuestionItemRequest> questions;
}
