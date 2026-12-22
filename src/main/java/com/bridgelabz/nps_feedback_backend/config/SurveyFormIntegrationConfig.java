package com.bridgelabz.nps_feedback_backend.config;

import com.bridgelabz.nps_feedback_backend.service.FormWaveStatusLookup;
import com.bridgelabz.nps_feedback_backend.serviceImpl.DefaultFormWaveStatusLookup;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SurveyFormIntegrationConfig {

    @Bean
    @ConditionalOnMissingBean(FormWaveStatusLookup.class)
    public FormWaveStatusLookup defaultFormWaveStatusLookup() {
        return new DefaultFormWaveStatusLookup();
    }
}
