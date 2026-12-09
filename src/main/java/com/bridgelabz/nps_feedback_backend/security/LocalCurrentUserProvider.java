package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import com.bridgelabz.nps_feedback_backend.enums.UserRole;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Local-only fallback {@link CurrentUserProvider} used until {@code AUTH-BE-06} is integrated.
 * Defaults to a Super Admin user, and optionally honors {@code X-Dev-User-Id},
 * {@code X-Dev-Role}, and {@code X-Dev-Coe-Id} headers for Postman testing.
 */
public class LocalCurrentUserProvider implements CurrentUserProvider {

	private static final long DEFAULT_USER_ID = 1L;

	@Override
	public CurrentUser getCurrentUser() {
		HttpServletRequest request = currentRequest();
		if (request == null) {
			return new CurrentUser(DEFAULT_USER_ID, UserRole.SUPER_ADMIN, null, "superadmin@local.dev");
		}

		UserRole role = parseRole(request.getHeader(QuestionBankConstants.HEADER_DEV_ROLE));
		Long userId = parseOptionalLong(
			request.getHeader(QuestionBankConstants.HEADER_DEV_USER_ID),
			QuestionBankConstants.HEADER_DEV_USER_ID
		);
		Long coeId = parseOptionalLong(
			request.getHeader(QuestionBankConstants.HEADER_DEV_COE_ID),
			QuestionBankConstants.HEADER_DEV_COE_ID
		);

		if (role == UserRole.COE_ADMIN && coeId == null) {
			throw new BusinessValidationException(
				"Header " + QuestionBankConstants.HEADER_DEV_COE_ID + " is required when simulating COE_ADMIN"
			);
		}
		if (role == UserRole.SUPER_ADMIN) {
			coeId = null;
		}

		long resolvedUserId = userId != null ? userId : DEFAULT_USER_ID;
		String email = role == UserRole.SUPER_ADMIN ? "superadmin@local.dev" : "coeadmin." + coeId + "@local.dev";
		return new CurrentUser(resolvedUserId, role, coeId, email);
	}

	private HttpServletRequest currentRequest() {
		if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
			return attrs.getRequest();
		}
		return null;
	}

	private UserRole parseRole(String rawRole) {
		if (rawRole == null || rawRole.isBlank()) {
			return UserRole.SUPER_ADMIN;
		}
		try {
			return UserRole.valueOf(rawRole.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			throw new BusinessValidationException(
				"Invalid " + QuestionBankConstants.HEADER_DEV_ROLE + " header: " + rawRole
			);
		}
	}

	private Long parseOptionalLong(String rawValue, String headerName) {
		if (rawValue == null || rawValue.isBlank()) {
			return null;
		}
		try {
			return Long.parseLong(rawValue.trim());
		} catch (NumberFormatException ex) {
			throw new BusinessValidationException("Header " + headerName + " must be a valid number");
		}
	}
}
