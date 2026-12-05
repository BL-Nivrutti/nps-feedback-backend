package com.bridgelabz.nps_feedback_backend.exception;

/**
 * Thrown when the authenticated admin lacks role or CoE scope permissions (maps to HTTP 403).
 */
public class ForbiddenActionException extends RuntimeException {

	public ForbiddenActionException(String message) {
		super(message);
	}
}
