package com.bridgelabz.nps_feedback_backend.exception;

import java.time.Instant;
import java.util.List;

/**
 * Standard error payload returned by {@link GlobalExceptionHandler}.
 */
public record ApiErrorResponse(
	Instant timestamp,
	int status,
	String error,
	String message,
	String path,
	List<FieldErrorDetail> fieldErrors
) {
	public record FieldErrorDetail(String field, String message) {
	}
}
