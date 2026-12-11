package com.bridgelabz.nps_feedback_backend.exception;

import java.util.List;
import lombok.Getter;

@Getter
public class BusinessValidationException extends RuntimeException {

	private final List<ApiErrorResponse.FieldErrorDetail> fieldErrors;

	public BusinessValidationException(String message) {
		super(message);
		this.fieldErrors = List.of();
	}

	public BusinessValidationException(String message, List<ApiErrorResponse.FieldErrorDetail> fieldErrors) {
		super(message);
		this.fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
	}
}
