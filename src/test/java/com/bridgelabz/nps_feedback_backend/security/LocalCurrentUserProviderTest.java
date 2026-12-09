package com.bridgelabz.nps_feedback_backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import com.bridgelabz.nps_feedback_backend.enums.UserRole;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class LocalCurrentUserProviderTest {

	private final LocalCurrentUserProvider provider = new LocalCurrentUserProvider();

	@AfterEach
	void tearDown() {
		RequestContextHolder.resetRequestAttributes();
	}

	@Test
	void defaultsToSuperAdminWhenNoRequestOrHeaders() {
		CurrentUser withoutRequest = provider.getCurrentUser();
		assertThat(withoutRequest.role()).isEqualTo(UserRole.SUPER_ADMIN);
		assertThat(withoutRequest.userId()).isEqualTo(1L);
		assertThat(withoutRequest.coeId()).isNull();

		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
		CurrentUser defaultUser = provider.getCurrentUser();
		assertThat(defaultUser.role()).isEqualTo(UserRole.SUPER_ADMIN);
	}

	@Test
	void honorsCoeAdminHeadersAndValidatesRequiredCoeId() {
		MockHttpServletRequest req = new MockHttpServletRequest();
		req.addHeader(QuestionBankConstants.HEADER_DEV_ROLE, "COE_ADMIN");
		req.addHeader(QuestionBankConstants.HEADER_DEV_COE_ID, "1001");
		req.addHeader(QuestionBankConstants.HEADER_DEV_USER_ID, "42");
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));

		CurrentUser user = provider.getCurrentUser();
		assertThat(user.role()).isEqualTo(UserRole.COE_ADMIN);
		assertThat(user.coeId()).isEqualTo(1001L);
		assertThat(user.userId()).isEqualTo(42L);

		MockHttpServletRequest missingCoe = new MockHttpServletRequest();
		missingCoe.addHeader(QuestionBankConstants.HEADER_DEV_ROLE, "COE_ADMIN");
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(missingCoe));

		assertThatThrownBy(provider::getCurrentUser).isInstanceOf(BusinessValidationException.class);
	}

	@Test
	void rejectsInvalidRoleOrUserIdHeaders() {
		MockHttpServletRequest badRole = new MockHttpServletRequest();
		badRole.addHeader(QuestionBankConstants.HEADER_DEV_ROLE, "HACKER");
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(badRole));
		assertThatThrownBy(provider::getCurrentUser).isInstanceOf(BusinessValidationException.class);

		MockHttpServletRequest badUserId = new MockHttpServletRequest();
		badUserId.addHeader(QuestionBankConstants.HEADER_DEV_USER_ID, "abc");
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(badUserId));
		assertThatThrownBy(provider::getCurrentUser).isInstanceOf(BusinessValidationException.class);
	}
}
