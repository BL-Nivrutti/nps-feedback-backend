package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;

/**
 * Lifecycle transitions for survey forms (FORM-BE-05: publish and retire).
 */
public interface SurveyFormLifecycleService {

    SurveyFormResponse publishForm(Long formId, boolean requireNps);

    SurveyFormResponse retireForm(Long formId);
}
