package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.constraints.Size;

public record BankUpdateRequest(
	@Size(max = 150, message = "Bank name must be at most 150 characters")
	String name,

	Long semesterId
) {
}
