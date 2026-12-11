package com.bridgelabz.nps_feedback_backend.dto;

import java.time.Instant;

public record BankResponse(
	Long bankId,
	String name,
	Long coeId,
	Long semesterId,
	Long createdBy,
	Long updatedBy,
	boolean archived,
	long questionCount,
	long usedInSurveys,
	Instant createdAt,
	Instant updatedAt
) {
}
