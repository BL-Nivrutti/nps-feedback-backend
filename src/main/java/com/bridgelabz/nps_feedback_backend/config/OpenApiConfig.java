package com.bridgelabz.nps_feedback_backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger UI metadata configuration.
 */
@Configuration
public class OpenApiConfig {

	@Bean
	public OpenAPI npsFeedbackOpenApi() {
		return new OpenAPI()
			.info(
				new Info()
					.title("NPS Feedback Backend API")
					.version("v1")
					.description(
						"REST APIs for the NPS Phase 2 application. "
							+ "In local profile without AUTH integrated, optional headers X-Dev-Role "
							+ "(SUPER_ADMIN | COE_ADMIN), X-Dev-Coe-Id, and X-Dev-User-Id simulate admin roles."
					)
			);
	}
}
