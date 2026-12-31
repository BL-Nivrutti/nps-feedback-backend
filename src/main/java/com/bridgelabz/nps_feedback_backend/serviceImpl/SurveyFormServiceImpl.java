package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.dto.FormQuestionItemRequest;
import com.bridgelabz.nps_feedback_backend.dto.FormQuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.dto.UpdateFormQuestionsRequest;
import com.bridgelabz.nps_feedback_backend.dto.UpdateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.event.SurveyFormChangedEvent;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.exception.InvalidCredentialsException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.FormQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
import com.bridgelabz.nps_feedback_backend.service.FormWaveStatusLookup;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SurveyFormServiceImpl implements SurveyFormService {

    private final SurveyFormRepository surveyFormRepository;
    private final FormQuestionRepository formQuestionRepository;
    private final QuestionRepository questionRepository;
    private final SurveyAssignmentRepository surveyAssignmentRepository;
    private final AppUserRepository appUserRepository;
    private final MasterDataClient masterDataClient;
    private final CoeScopeGuard coeScopeGuard;
    private final FormWaveStatusLookup formWaveStatusLookup;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<SurveyFormResponse> listForms(
            Long coeId,
            Long labTypeId,
            Long academicYearId,
            Long semesterId,
            FormStatus status) {
        Long effectiveCoeId = coeScopeGuard.resolveEffectiveCoeId(coeId);

        List<SurveyForm> forms = effectiveCoeId != null
                ? surveyFormRepository.findByCoeIdOrderByFormIdDesc(effectiveCoeId)
                : surveyFormRepository.findAllByOrderByFormIdDesc();

        return forms.stream()
                .filter(f -> labTypeId == null || f.getLabTypeId().equals(labTypeId))
                .filter(f -> academicYearId == null || f.getAcademicYearId().equals(academicYearId))
                .filter(f -> semesterId == null || f.getSemesterId().equals(semesterId))
                .filter(f -> status == null || f.getStatus() == status)
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public SurveyFormResponse createForm(CreateSurveyFormRequest request) {
        coeScopeGuard.assertSurveyAdmin();

        if (!masterDataClient.existsScopeEntities(
                request.getCoeId(),
                request.getLabTypeId(),
                request.getAcademicYearId(),
                request.getSemesterId())) {
            throw new BadRequestException("Invalid CoE, lab type, academic year, or semester ID");
        }

        if (masterDataClient.getLabsByScope(
                request.getCoeId(),
                request.getLabTypeId(),
                request.getAcademicYearId(),
                request.getSemesterId()).isEmpty()) {
            throw new BadRequestException("No labs found for this scope");
        }

        if (surveyFormRepository.existsByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterId(
                request.getCoeId(),
                request.getLabTypeId(),
                request.getAcademicYearId(),
                request.getSemesterId())) {
            throw new ConflictException("A survey form already exists for this scope");
        }

        Long currentUserId = coeScopeGuard.getCurrentUser().getUserId();
        AppUser creator = appUserRepository.findById(currentUserId)
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated user not found"));

        SurveyForm form = SurveyForm.builder()
                .name(request.getName().trim())
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .coeId(request.getCoeId())
                .labTypeId(request.getLabTypeId())
                .academicYearId(request.getAcademicYearId())
                .semesterId(request.getSemesterId())
                .version(1)
                .status(FormStatus.DRAFT)
                .createdBy(creator)
                .build();

        return toResponse(surveyFormRepository.save(form));
    }

    @Override
    @Transactional(readOnly = true)
    public SurveyFormResponse getForm(Long formId) {
        SurveyForm form = findAccessibleForm(formId);
        return toResponse(form);
    }

    @Override
    @Transactional
    public SurveyFormResponse updateForm(Long formId, UpdateSurveyFormRequest request) {
        coeScopeGuard.assertSurveyAdmin();
        SurveyForm form = findAccessibleForm(formId);

        if (form.getStatus() == FormStatus.RETIRED) {
            throw new BadRequestException("Retired survey form cannot be edited");
        }

        if (StringUtils.hasText(request.getName())) {
            form.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            form.setDescription(request.getDescription().trim());
        }

        SurveyForm saved = surveyFormRepository.save(form);
        eventPublisher.publishEvent(new SurveyFormChangedEvent(saved.getFormId()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FormQuestionResponse> getFormQuestions(Long formId) {
        SurveyForm form = findAccessibleForm(formId);
        List<FormQuestion> mappings = formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(form.getFormId());
        if (mappings.isEmpty()) {
            return List.of();
        }

        List<Long> questionIds = mappings.stream()
                .map(FormQuestion::getQuestionId)
                .distinct()
                .toList();
        Map<Long, Question> questionMap = questionRepository.findAllByIdWithBank(questionIds).stream()
                .collect(Collectors.toMap(Question::getQuestionId, Function.identity()));

        return mappings.stream()
                .map(fq -> toFormQuestionResponse(fq, questionMap.get(fq.getQuestionId())))
                .toList();
    }

    @Override
    @Transactional
    public List<FormQuestionResponse> updateFormQuestions(Long formId, UpdateFormQuestionsRequest request) {
        coeScopeGuard.assertSurveyAdmin();
        SurveyForm form = findAccessibleForm(formId);

        if (form.getStatus() == FormStatus.RETIRED) {
            throw new BadRequestException("Retired survey form cannot be edited");
        }

        List<FormQuestion> existingMappings = formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(form.getFormId());
        Map<Long, FormQuestion> existingByQuestionId = existingMappings.stream()
                .collect(Collectors.toMap(FormQuestion::getQuestionId, Function.identity(), (a, b) -> a));
        boolean hasReleasedWave = formWaveStatusLookup.hasReleasedWave(form.getFormId());

        List<FormQuestionItemRequest> items = request.getQuestions();
        if (items == null || items.isEmpty()) {
            if (hasReleasedWave && !existingMappings.isEmpty()) {
                throw new ConflictException(
                        "Cannot remove existing questions after a wave has been released. Create a new version instead.");
            }
            if (!existingMappings.isEmpty()) {
                formQuestionRepository.deleteAll(existingMappings);
                formQuestionRepository.flush();
            }
            eventPublisher.publishEvent(new SurveyFormChangedEvent(form.getFormId()));
            return List.of();
        }

        Set<Long> seenIds = new HashSet<>();
        List<Long> requestedIds = new ArrayList<>(items.size());
        for (FormQuestionItemRequest item : items) {
            if (!seenIds.add(item.getQuestionId())) {
                throw new BadRequestException("Duplicate questionId in request: " + item.getQuestionId());
            }
            requestedIds.add(item.getQuestionId());
        }

        if (hasReleasedWave) {
            List<Long> removedIds = existingByQuestionId.keySet().stream()
                    .filter(existingQId -> !seenIds.contains(existingQId))
                    .toList();
            if (!removedIds.isEmpty()) {
                throw new ConflictException(
                        "Cannot delete or replace existing questions after a wave has been released (missing questionIds: "
                                + removedIds + "). Only rewording, required/optional changes, reordering, and adding new questions are allowed.");
            }
        }

        Map<Long, Question> questionMap = questionRepository.findAllByIdWithBank(requestedIds).stream()
                .collect(Collectors.toMap(Question::getQuestionId, Function.identity()));

        CustomUserDetails currentUser = coeScopeGuard.getCurrentUser();
        boolean isSurveyAdmin = coeScopeGuard.isSurveyAdmin();

        for (Long qId : requestedIds) {
            Question question = questionMap.get(qId);
            if (question == null) {
                throw new BadRequestException("Question not found with id: " + qId);
            }
            QuestionBank bank = question.getBank();
            if (question.isArchived() || bank.isArchived()) {
                throw new BadRequestException("Archived question or bank cannot be added: " + qId);
            }
            if (!canUserSeeBank(isSurveyAdmin, currentUser.getCoeId(), bank)) {
                throw new ForbiddenAccessException(
                        "Access denied: question " + qId + " belongs to a bank you cannot access");
            }
        }

        List<FormQuestion> toRemove = existingMappings.stream()
                .filter(existing -> !seenIds.contains(existing.getQuestionId()))
                .toList();
        if (!toRemove.isEmpty()) {
            formQuestionRepository.deleteAll(toRemove);
            formQuestionRepository.flush();
        }

        List<FormQuestion> toSave = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            FormQuestionItemRequest item = items.get(i);
            String trimmedReword = StringUtils.hasText(item.getRewordedText())
                    ? item.getRewordedText().trim()
                    : null;
            Boolean required = item.getIsRequired() != null ? item.getIsRequired() : Boolean.TRUE;
            FormQuestion existing = existingByQuestionId.get(item.getQuestionId());
            if (existing != null) {
                existing.setSortOrder(i + 1);
                existing.setIsRequired(required);
                existing.setRewordedText(trimmedReword);
                toSave.add(existing);
            } else {
                toSave.add(FormQuestion.builder()
                        .form(form)
                        .questionId(item.getQuestionId())
                        .sortOrder(i + 1)
                        .isRequired(required)
                        .rewordedText(trimmedReword)
                        .build());
            }
        }

        List<FormQuestion> saved = formQuestionRepository.saveAll(toSave);
        eventPublisher.publishEvent(new SurveyFormChangedEvent(form.getFormId()));
        return saved.stream()
                .map(fq -> toFormQuestionResponse(fq, questionMap.get(fq.getQuestionId())))
                .toList();
    }

    @Override
    @Transactional
    public SurveyFormResponse createNewVersion(Long formId) {
        coeScopeGuard.assertSurveyAdmin();
        SurveyForm source = findAccessibleForm(formId);

        if (source.getStatus() == FormStatus.RETIRED) {
            throw new BadRequestException("Cannot create a new version from a retired survey form");
        }

        Long currentUserId = coeScopeGuard.getCurrentUser().getUserId();
        AppUser creator = appUserRepository.findById(currentUserId)
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated user not found"));

        int nextVersion = surveyFormRepository.findMaxVersionByScope(
                source.getCoeId(),
                source.getLabTypeId(),
                source.getAcademicYearId(),
                source.getSemesterId()) + 1;

        SurveyForm nextForm = SurveyForm.builder()
                .name(source.getName())
                .description(source.getDescription())
                .coeId(source.getCoeId())
                .labTypeId(source.getLabTypeId())
                .academicYearId(source.getAcademicYearId())
                .semesterId(source.getSemesterId())
                .version(nextVersion)
                .status(FormStatus.DRAFT)
                .processingSpecJson(source.getProcessingSpecJson())
                .createdBy(creator)
                .build();

        SurveyForm savedForm = surveyFormRepository.save(nextForm);

        List<FormQuestion> sourceMappings = formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(source.getFormId());
        if (!sourceMappings.isEmpty()) {
            List<FormQuestion> copiedMappings = sourceMappings.stream()
                    .map(sq -> FormQuestion.builder()
                            .form(savedForm)
                            .questionId(sq.getQuestionId())
                            .parentFormQuestionId(sq.getFormQuestionId())
                            .sortOrder(sq.getSortOrder())
                            .isRequired(sq.getIsRequired())
                            .rewordedText(sq.getRewordedText())
                            .build())
                    .toList();
            formQuestionRepository.saveAll(copiedMappings);
        }

        return toResponse(savedForm);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SurveyFormResponse> listFormVersions(Long formId) {
        SurveyForm form = findAccessibleForm(formId);
        return surveyFormRepository.findByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterIdOrderByVersionDesc(
                        form.getCoeId(),
                        form.getLabTypeId(),
                        form.getAcademicYearId(),
                        form.getSemesterId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private boolean canUserSeeBank(boolean hasGlobalAccess, Long userCoeId, QuestionBank bank) {
        if (hasGlobalAccess || bank.getCoeId() == null) {
            return true;
        }
        return userCoeId != null && bank.getCoeId().equals(userCoeId);
    }

    private FormQuestionResponse toFormQuestionResponse(FormQuestion fq, Question question) {
        String originalText = question != null ? question.getText() : null;
        String effectiveText = StringUtils.hasText(fq.getRewordedText()) ? fq.getRewordedText() : originalText;
        return FormQuestionResponse.builder()
                .formQuestionId(fq.getFormQuestionId())
                .formId(fq.getForm().getFormId())
                .questionId(fq.getQuestionId())
                .parentFormQuestionId(fq.getParentFormQuestionId())
                .bankId(question != null ? question.getBank().getBankId() : null)
                .code(question != null ? question.getCode() : null)
                .originalText(originalText)
                .rewordedText(fq.getRewordedText())
                .effectiveText(effectiveText)
                .type(question != null ? question.getType() : null)
                .nps(question != null && question.isNps())
                .sortOrder(fq.getSortOrder())
                .isRequired(fq.getIsRequired())
                .build();
    }

    private SurveyForm findAccessibleForm(Long formId) {
        SurveyForm form = surveyFormRepository.findById(formId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey form not found with id: " + formId));
        coeScopeGuard.assertCanAccessCoe(form.getCoeId());
        return form;
    }

    private SurveyFormResponse toResponse(SurveyForm form) {
        long assignedCount = surveyAssignmentRepository.countByIdFormId(form.getFormId());
        return SurveyFormResponse.builder()
                .formId(form.getFormId())
                .name(form.getName())
                .description(form.getDescription())
                .coeId(form.getCoeId())
                .labTypeId(form.getLabTypeId())
                .academicYearId(form.getAcademicYearId())
                .semesterId(form.getSemesterId())
                .version(form.getVersion())
                .status(form.getStatus())
                .createdAt(form.getCreatedAt())
                .assignedLabCount(assignedCount)
                .build();
    }
}
