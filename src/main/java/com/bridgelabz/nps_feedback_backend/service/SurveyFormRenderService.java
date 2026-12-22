package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.SurveyFormRenderResponse;

/**
 * Builds and caches learner-ready survey form render payloads (FORM-BE-08).
 */
public interface SurveyFormRenderService {

    SurveyFormRenderResponse getRenderPayload(Long formId);

    /**
     * Internal render lookup without CoE admin auth checks, intended for public link resolution (LINK-BE-06).
     */
    SurveyFormRenderResponse getRenderPayloadForPublicLink(Long formId);

    void evictCache(Long formId);
}
