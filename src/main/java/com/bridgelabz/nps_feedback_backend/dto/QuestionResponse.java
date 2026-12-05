package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import java.time.Instant;
import java.util.List;

/**
 * Response representation of a question with its configuration, options, lock status, and usage count.
 */
public record QuestionResponse(
	Long questionId,
	Long bankId,
	String code,
	String text,
	QuestionType type,
	ScaleConfigDto config,
	boolean nps,
	boolean archived,
	boolean locked,
	long inForms,
	List<QuestionOptionDto> options,
	Long createdBy,
	Long updatedBy,
	Instant createdAt,
	Instant updatedAt
) {
}
