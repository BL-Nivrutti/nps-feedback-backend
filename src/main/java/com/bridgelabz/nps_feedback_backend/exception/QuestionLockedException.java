package com.bridgelabz.nps_feedback_backend.exception;

/**
 * Thrown when attempting a structural change or hard delete on a locked question (maps to HTTP 409).
 */
public class QuestionLockedException extends RuntimeException {

	public QuestionLockedException(String message) {
		super(message);
	}
}
