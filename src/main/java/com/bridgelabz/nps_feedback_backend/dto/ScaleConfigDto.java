package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.constraints.Size;

/**
 * Linear scale configuration DTO.
 */
public record ScaleConfigDto(
	Integer min,
	Integer max,

	@Size(max = 100, message = "Min label must be at most 100 characters")
	String minLabel,

	@Size(max = 100, message = "Max label must be at most 100 characters")
	String maxLabel
) {
}
