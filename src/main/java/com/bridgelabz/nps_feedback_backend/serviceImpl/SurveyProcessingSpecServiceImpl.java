package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.repository.FormQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.service.SurveyProcessingSpecService;
import com.bridgelabz.nps_feedback_backend.util.SurveyProcessingSpecValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SurveyProcessingSpecServiceImpl implements SurveyProcessingSpecService {

    private final SurveyFormRepository surveyFormRepository;
    private final FormQuestionRepository formQuestionRepository;
    private final QuestionRepository questionRepository;
    private final SurveyProcessingSpecValidator specValidator;
    private final CoeScopeGuard coeScopeGuard;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public ProcessingSpecDto getProcessingSpec(Long formId) {
        SurveyForm form = findAccessibleForm(formId);
        if (!StringUtils.hasText(form.getProcessingSpecJson())) {
            return ProcessingSpecDto.builder().fields(List.of()).build();
        }
        try {
            return objectMapper.readValue(form.getProcessingSpecJson(), ProcessingSpecDto.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Failed to deserialize stored processing_spec_json for formId=" + formId, ex);
        }
    }

    @Override
    @Transactional
    public ProcessingSpecDto saveProcessingSpec(Long formId, ProcessingSpecDto spec) {
        coeScopeGuard.assertSurveyAdmin();
        SurveyForm form = findAccessibleForm(formId);
        if (form.getStatus() == FormStatus.RETIRED) {
            throw new BadRequestException("Cannot update processing spec on a RETIRED survey form");
        }

        List<FormQuestion> formQuestions = formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(formId);
        if (formQuestions.isEmpty()) {
            throw new BadRequestException("Survey form must have mapped questions before saving a processing spec");
        }

        Set<Long> questionIds = formQuestions.stream()
                .map(FormQuestion::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionsById = questionRepository.findAllByQuestionIdInWithOptions(questionIds).stream()
                .collect(Collectors.toMap(Question::getQuestionId, Function.identity()));

        ProcessingSpecDto normalized = specValidator.validateAndNormalize(spec, formQuestions, questionsById);

        try {
            form.setProcessingSpecJson(objectMapper.writeValueAsString(normalized));
        } catch (JacksonException ex) {
            throw new BadRequestException("Failed to serialize processing spec JSON");
        }

        surveyFormRepository.save(form);
        return normalized;
    }

    private SurveyForm findAccessibleForm(Long formId) {
        SurveyForm form = surveyFormRepository.findById(formId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey form not found with id: " + formId));
        coeScopeGuard.assertCanAccessCoe(form.getCoeId());
        return form;
    }
}
