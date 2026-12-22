package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto;

/**
 * Save and retrieve {@code processing_spec_json} for survey forms (FORM-BE-06).
 */
public interface SurveyProcessingSpecService {

    ProcessingSpecDto getProcessingSpec(Long formId);

    ProcessingSpecDto saveProcessingSpec(Long formId, ProcessingSpecDto spec);
}
