package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for creating a question bank.
 */
public record BankCreateRequest(
	@NotBlank(message = "Bank name is required")
	@Size(max = 150, message = "Bank name must be at most 150 characters")
	String name,

	Long coeId,

	Long semesterId
) {
}
