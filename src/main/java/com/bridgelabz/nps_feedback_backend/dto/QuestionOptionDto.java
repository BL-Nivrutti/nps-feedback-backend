package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Choice, grid row, or grid column option DTO.
 */
public record QuestionOptionDto(
	Long optionId,

	@NotBlank(message = "Option label is required")
	@Size(max = 255, message = "Option label must be at most 255 characters")
	String label,

	@Size(max = 50, message = "Option value must be at most 50 characters")
	String value,

	@NotNull(message = "Option role is required")
	OptionRole optionRole,

	@NotNull(message = "Sort order is required")
	@Min(value = 0, message = "Sort order must be 0 or greater")
	Integer sortOrder
) {
}
