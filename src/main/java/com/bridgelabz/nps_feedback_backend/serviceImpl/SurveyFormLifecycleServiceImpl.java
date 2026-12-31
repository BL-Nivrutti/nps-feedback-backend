package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.event.SurveyFormChangedEvent;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.SurveyFormMapper;
import com.bridgelabz.nps_feedback_backend.repository.FormQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormLifecycleService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SurveyFormLifecycleServiceImpl implements SurveyFormLifecycleService {

    private final SurveyFormRepository surveyFormRepository;
    private final FormQuestionRepository formQuestionRepository;
    private final QuestionRepository questionRepository;
    private final SurveyFormMapper surveyFormMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final CoeScopeGuard coeScopeGuard;

    @Override
    @Transactional
    public SurveyFormResponse publishForm(Long formId, boolean requireNps) {
        coeScopeGuard.assertSurveyAdmin();
        SurveyForm form = findAccessibleForm(formId);
        if (form.getStatus() != FormStatus.DRAFT) {
            throw new BadRequestException("Only DRAFT survey forms can be published");
        }

        List<FormQuestion> mappings = formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(formId);
        if (mappings.isEmpty()) {
            throw new BadRequestException("Survey form must contain at least one question before publishing");
        }

        Set<Long> questionIds = mappings.stream()
                .map(FormQuestion::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> questionById = questionRepository.findAllById(questionIds).stream()
                .collect(Collectors.toMap(Question::getQuestionId, Function.identity()));

        if (questionById.size() != questionIds.size()) {
            throw new BadRequestException("Survey form references one or more missing questions");
        }

        if (requireNps) {
            long npsScaleCount = mappings.stream()
                    .map(fq -> questionById.get(fq.getQuestionId()))
                    .filter(q -> q.isNps() && q.getType() == QuestionType.LINEAR_SCALE)
                    .count();
            if (npsScaleCount != 1) {
                throw new BadRequestException(
                        "Published survey form must include exactly one NPS LINEAR_SCALE question");
            }
        }

        // Enforce one ACTIVE version per scope by retiring any previously active version
        List<SurveyForm> activeFormsInScope = surveyFormRepository
                .findAllByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterIdAndStatus(
                        form.getCoeId(),
                        form.getLabTypeId(),
                        form.getAcademicYearId(),
                        form.getSemesterId(),
                        FormStatus.ACTIVE);
        for (SurveyForm activeForm : activeFormsInScope) {
            if (!activeForm.getFormId().equals(form.getFormId())) {
                activeForm.setStatus(FormStatus.RETIRED);
                surveyFormRepository.save(activeForm);
                eventPublisher.publishEvent(new SurveyFormChangedEvent(activeForm.getFormId()));
            }
        }

        form.setStatus(FormStatus.ACTIVE);
        SurveyForm saved = surveyFormRepository.save(form);
        eventPublisher.publishEvent(new SurveyFormChangedEvent(saved.getFormId()));
        return surveyFormMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public SurveyFormResponse retireForm(Long formId) {
        coeScopeGuard.assertSurveyAdmin();
        SurveyForm form = findAccessibleForm(formId);
        if (form.getStatus() != FormStatus.ACTIVE) {
            throw new BadRequestException("Only ACTIVE survey forms can be retired");
        }

        form.setStatus(FormStatus.RETIRED);
        SurveyForm saved = surveyFormRepository.save(form);
        eventPublisher.publishEvent(new SurveyFormChangedEvent(saved.getFormId()));
        return surveyFormMapper.toResponse(saved);
    }

    private SurveyForm findAccessibleForm(Long formId) {
        SurveyForm form = surveyFormRepository.findById(formId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey form not found with id: " + formId));
        coeScopeGuard.assertCanAccessCoe(form.getCoeId());
        return form;
    }
}
