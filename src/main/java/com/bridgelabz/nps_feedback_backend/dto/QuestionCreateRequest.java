package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request body for creating a question inside a bank.
 */
public record QuestionCreateRequest(
	@NotBlank(message = "Question code is required")
	@Size(max = 50, message = "Question code must be at most 50 characters")
	String code,

	@NotBlank(message = "Question text is required")
	String text,

	@NotNull(message = "Question type is required")
	QuestionType type,

	@Valid
	ScaleConfigDto config,

	Boolean nps,

	@Valid
	List<QuestionOptionDto> options
) {
}
