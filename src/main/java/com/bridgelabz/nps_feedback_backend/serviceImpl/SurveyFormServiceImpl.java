package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.dto.UpdateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.InvalidCredentialsException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SurveyFormServiceImpl implements SurveyFormService {

    private final SurveyFormRepository surveyFormRepository;
    private final SurveyAssignmentRepository surveyAssignmentRepository;
    private final AppUserRepository appUserRepository;
    private final MasterDataClient masterDataClient;
    private final CoeScopeGuard coeScopeGuard;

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
        coeScopeGuard.assertCanAccessCoe(request.getCoeId());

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

        return toResponse(surveyFormRepository.save(form));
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
