package com.bridgelabz.nps_feedback_backend.exception;

import java.time.Instant;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;

/**
 * Translates Auth and Question Bank exceptions into consistent JSON error
 * responses without leaking internal stack traces.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(InvalidCredentialsException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(
			InvalidCredentialsException ex,
			HttpServletRequest request) {
		return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), request, List.of());
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleNotFound(
			ResourceNotFoundException ex,
			HttpServletRequest request) {
		return build(HttpStatus.NOT_FOUND, ex.getMessage(), request, List.of());
	}

	@ExceptionHandler({ AccessDeniedException.class, ForbiddenAccessException.class, ForbiddenActionException.class })
	public ResponseEntity<ApiErrorResponse> handleForbidden(
			RuntimeException ex,
			HttpServletRequest request) {
		String message = ex instanceof AccessDeniedException ? "Access denied" : ex.getMessage();
		return build(HttpStatus.FORBIDDEN, message, request, List.of());
	}

	@ExceptionHandler(TooManyRequestsException.class)
	public ResponseEntity<ApiErrorResponse> handleTooManyRequests(
			TooManyRequestsException ex,
			HttpServletRequest request) {
		return build(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), request, List.of());
	}

	@ExceptionHandler(BadRequestException.class)
	public ResponseEntity<ApiErrorResponse> handleBadRequest(
			BadRequestException ex,
			HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, ex.getMessage(), request, List.of());
	}

	@ExceptionHandler({ ConflictException.class, DuplicateResourceException.class, QuestionLockedException.class })
	public ResponseEntity<ApiErrorResponse> handleConflict(
			RuntimeException ex,
			HttpServletRequest request) {
		return build(HttpStatus.CONFLICT, ex.getMessage(), request, List.of());
	}

	@ExceptionHandler(BusinessValidationException.class)
	public ResponseEntity<ApiErrorResponse> handleBusinessValidation(
			BusinessValidationException ex,
			HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, ex.getMessage(), request, ex.getFieldErrors());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(
			MethodArgumentNotValidException ex,
			HttpServletRequest request) {
		List<ApiErrorResponse.FieldErrorDetail> details = ex.getBindingResult().getFieldErrors().stream()
				.map(err -> new ApiErrorResponse.FieldErrorDetail(err.getField(), err.getDefaultMessage()))
				.toList();
		return build(HttpStatus.BAD_REQUEST, "Request validation failed", request, details);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
			ConstraintViolationException ex,
			HttpServletRequest request) {
		List<ApiErrorResponse.FieldErrorDetail> details = ex.getConstraintViolations().stream()
				.map(v -> new ApiErrorResponse.FieldErrorDetail(v.getPropertyPath().toString(), v.getMessage()))
				.toList();
		return build(HttpStatus.BAD_REQUEST, "Constraint validation failed", request, details);
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class })
	public ResponseEntity<ApiErrorResponse> handleMalformedRequest(
			Exception ex,
			HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Malformed request payload or parameter", request, List.of());
	}

	@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
	public ResponseEntity<ApiErrorResponse> handleOptimisticLock(
			ObjectOptimisticLockingFailureException ex,
			HttpServletRequest request) {
		return build(
				HttpStatus.CONFLICT,
				"The record was modified by another user. Please refresh and try again.",
				request,
				List.of());
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ApiErrorResponse> handleDataIntegrity(
			DataIntegrityViolationException ex,
			HttpServletRequest request) {
		log.warn("Data integrity violation at {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
		return build(
				HttpStatus.CONFLICT,
				"Operation violates a database uniqueness or integrity constraint",
				request,
				List.of());
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
		log.error("Unhandled exception at {}", request.getRequestURI(), ex);
		return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request, List.of());
	}

	private ResponseEntity<ApiErrorResponse> build(
			HttpStatus status,
			String message,
			HttpServletRequest request,
			List<ApiErrorResponse.FieldErrorDetail> fieldErrors) {
		ApiErrorResponse body = new ApiErrorResponse(
				Instant.now(),
				status.value(),
				status.getReasonPhrase(),
				message,
				request.getRequestURI(),
				fieldErrors);
		return ResponseEntity.status(status).body(body);
	}
}
