package com.bridgelabz.nps_feedback_backend.exception;

public class ForbiddenActionException extends RuntimeException {

	public ForbiddenActionException(String message) {
		super(message);
	}
}
