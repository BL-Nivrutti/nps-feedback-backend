package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.dto.FormQuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.dto.UpdateFormQuestionsRequest;
import com.bridgelabz.nps_feedback_backend.dto.UpdateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;

import java.util.List;

public interface SurveyFormService {

    List<SurveyFormResponse> listForms(
            Long coeId,
            Long labTypeId,
            Long academicYearId,
            Long semesterId,
            FormStatus status);

    SurveyFormResponse createForm(CreateSurveyFormRequest request);

    SurveyFormResponse getForm(Long formId);

    SurveyFormResponse updateForm(Long formId, UpdateSurveyFormRequest request);

    List<FormQuestionResponse> getFormQuestions(Long formId);

    List<FormQuestionResponse> updateFormQuestions(Long formId, UpdateFormQuestionsRequest request);

    SurveyFormResponse createNewVersion(Long formId);

    List<SurveyFormResponse> listFormVersions(Long formId);
}
