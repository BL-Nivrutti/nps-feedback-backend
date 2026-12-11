package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

public record QuestionUpdateRequest(
	@Size(max = 50, message = "Question code must be at most 50 characters")
	String code,

	String text,

	QuestionType type,

	@Valid
	ScaleConfigDto config,

	Boolean nps,

	@Valid
	List<QuestionOptionDto> options
) {
}
