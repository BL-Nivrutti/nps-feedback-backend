package com.bridgelabz.nps_feedback_backend.config;

import com.bridgelabz.nps_feedback_backend.security.CurrentUserProvider;
import com.bridgelabz.nps_feedback_backend.security.LocalCurrentUserProvider;
import com.bridgelabz.nps_feedback_backend.service.QuestionUsageLookup;
import com.bridgelabz.nps_feedback_backend.serviceImpl.DefaultQuestionUsageLookup;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Registers fallback integration beans when AUTH or FORM module implementations are not yet present.
 */
@Configuration
public class QuestionBankIntegrationConfig {

	@Bean
	@Profile("local")
	@ConditionalOnMissingBean(CurrentUserProvider.class)
	public CurrentUserProvider localCurrentUserProvider() {
		return new LocalCurrentUserProvider();
	}

	@Bean
	@ConditionalOnMissingBean(QuestionUsageLookup.class)
	public QuestionUsageLookup defaultQuestionUsageLookup() {
		return new DefaultQuestionUsageLookup();
	}
}
