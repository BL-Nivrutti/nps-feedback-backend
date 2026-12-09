package com.bridgelabz.nps_feedback_backend.exception;

/**
 * Thrown when creating or updating a resource violates uniqueness rules (maps to HTTP 409).
 */
public class DuplicateResourceException extends RuntimeException {

	public DuplicateResourceException(String message) {
		super(message);
	}
}
