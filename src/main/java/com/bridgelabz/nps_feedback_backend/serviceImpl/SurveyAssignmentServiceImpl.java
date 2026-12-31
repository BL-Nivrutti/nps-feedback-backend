package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyAssignmentResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignment;
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignmentId;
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
import com.bridgelabz.nps_feedback_backend.service.SurveyAssignmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SurveyAssignmentServiceImpl implements SurveyAssignmentService {

    private final SurveyFormRepository surveyFormRepository;
    private final SurveyAssignmentRepository surveyAssignmentRepository;
    private final AppUserRepository appUserRepository;
    private final MasterDataClient masterDataClient;
    private final CoeScopeGuard coeScopeGuard;

    @Override
    @Transactional(readOnly = true)
    public List<SurveyAssignmentResponse> getAssignments(Long formId) {
        SurveyForm form = findForm(formId);
        coeScopeGuard.assertCanAccessCoe(form.getCoeId());

        Map<Long, LabDto> labsById = loadScopeLabsMap(form);
        return surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(formId).stream()
                .map(sa -> toResponse(sa, labsById.get(sa.getId().getLabId())))
                .toList();
    }

    @Override
    @Transactional
    public List<SurveyAssignmentResponse> assignLabs(Long formId, List<Long> labIds) {
        coeScopeGuard.assertCanManageSurveyAssignments();
        if (labIds == null || labIds.isEmpty()) {
            throw new BadRequestException("At least one labId must be provided");
        }

        SurveyForm form = findActiveAssignableForm(formId);
        Set<Long> uniqueLabIds = new LinkedHashSet<>(labIds);
        Map<Long, LabDto> scopeLabsById = loadScopeLabsMap(form);
        validateLabsInScopeAndAvailable(form, uniqueLabIds, scopeLabsById);

        AppUser assigner = getCurrentAppUser();
        List<SurveyAssignment> toSave = new ArrayList<>();
        for (Long labId : uniqueLabIds) {
            if (!surveyAssignmentRepository.existsByIdFormIdAndIdLabId(formId, labId)) {
                toSave.add(SurveyAssignment.builder()
                        .id(new SurveyAssignmentId(formId, labId))
                        .form(form)
                        .assignedBy(assigner)
                        .build());
            }
        }
        if (!toSave.isEmpty()) {
            surveyAssignmentRepository.saveAll(toSave);
        }

        return surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(formId).stream()
                .map(sa -> toResponse(sa, scopeLabsById.get(sa.getId().getLabId())))
                .toList();
    }

    @Override
    @Transactional
    public List<SurveyAssignmentResponse> replaceAssignments(Long formId, List<Long> labIds) {
        coeScopeGuard.assertCanManageSurveyAssignments();
        SurveyForm form = findActiveAssignableForm(formId);

        Set<Long> targetLabIds = labIds == null ? Set.of() : new LinkedHashSet<>(labIds);
        Map<Long, LabDto> scopeLabsById = loadScopeLabsMap(form);
        if (!targetLabIds.isEmpty()) {
            validateLabsInScopeAndAvailable(form, targetLabIds, scopeLabsById);
        }

        List<SurveyAssignment> existing = surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(formId);
        Set<Long> existingLabIds = existing.stream()
                .map(sa -> sa.getId().getLabId())
                .collect(Collectors.toSet());

        List<SurveyAssignment> toDelete = existing.stream()
                .filter(sa -> !targetLabIds.contains(sa.getId().getLabId()))
                .toList();
        if (!toDelete.isEmpty()) {
            surveyAssignmentRepository.deleteAll(toDelete);
        }

        AppUser assigner = getCurrentAppUser();
        List<SurveyAssignment> toInsert = new ArrayList<>();
        for (Long labId : targetLabIds) {
            if (!existingLabIds.contains(labId)) {
                toInsert.add(SurveyAssignment.builder()
                        .id(new SurveyAssignmentId(formId, labId))
                        .form(form)
                        .assignedBy(assigner)
                        .build());
            }
        }
        if (!toInsert.isEmpty()) {
            surveyAssignmentRepository.saveAll(toInsert);
        }

        return surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(formId).stream()
                .map(sa -> toResponse(sa, scopeLabsById.get(sa.getId().getLabId())))
                .toList();
    }

    @Override
    @Transactional
    public void unassignLab(Long formId, Long labId) {
        coeScopeGuard.assertCanManageSurveyAssignments();
        SurveyForm form = findForm(formId);
        if (form.getStatus() == FormStatus.RETIRED) {
            throw new BadRequestException("Cannot modify assignments of a RETIRED survey form");
        }
        if (!surveyAssignmentRepository.existsByIdFormIdAndIdLabId(formId, labId)) {
            throw new ResourceNotFoundException("Lab assignment not found for formId=" + formId + ", labId=" + labId);
        }
        surveyAssignmentRepository.deleteByIdFormIdAndIdLabId(formId, labId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LabDto> getUnassignedLabsInScope(
            Long coeId,
            Long labTypeId,
            Long academicYearId,
            Long semesterId) {
        coeScopeGuard.assertCanAccessCoe(coeId);

        if (!masterDataClient.existsScopeEntities(coeId, labTypeId, academicYearId, semesterId)) {
            throw new BadRequestException("Invalid CoE, lab type, academic year, or semester ID");
        }

        List<LabDto> scopeLabs = masterDataClient.getLabsByScope(coeId, labTypeId, academicYearId, semesterId);
        Set<Long> assignedLabIds = surveyAssignmentRepository.findAssignedLabIdsForActiveFormInScope(
                coeId, labTypeId, academicYearId, semesterId);

        return scopeLabs.stream()
                .filter(lab -> !assignedLabIds.contains(lab.labId()))
                .toList();
    }

    private SurveyForm findForm(Long formId) {
        return surveyFormRepository.findById(formId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey form not found with id: " + formId));
    }

    private SurveyForm findActiveAssignableForm(Long formId) {
        SurveyForm form = findForm(formId);
        if (form.getStatus() != FormStatus.ACTIVE) {
            throw new BadRequestException("Only ACTIVE survey forms can be assigned to labs");
        }
        return form;
    }

    private Map<Long, LabDto> loadScopeLabsMap(SurveyForm form) {
        return masterDataClient.getLabsByScope(
                form.getCoeId(),
                form.getLabTypeId(),
                form.getAcademicYearId(),
                form.getSemesterId()).stream()
                .collect(Collectors.toMap(LabDto::labId, Function.identity()));
    }

    private void validateLabsInScopeAndAvailable(
            SurveyForm form,
            Set<Long> labIds,
            Map<Long, LabDto> scopeLabsById) {
        for (Long labId : labIds) {
            if (!scopeLabsById.containsKey(labId)) {
                throw new BadRequestException(
                        "Lab " + labId + " does not exist or does not belong to this survey form's scope");
            }
        }

        List<SurveyAssignment> conflicts = surveyAssignmentRepository.findConflictingActiveAssignments(
                labIds,
                form.getCoeId(),
                form.getLabTypeId(),
                form.getAcademicYearId(),
                form.getSemesterId(),
                form.getFormId());
        if (!conflicts.isEmpty()) {
            String conflictingLabIds = conflicts.stream()
                    .map(c -> String.valueOf(c.getId().getLabId()))
                    .distinct()
                    .collect(Collectors.joining(", "));
            throw new ConflictException(
                    "One or more labs already have an ACTIVE survey form in this scope: " + conflictingLabIds);
        }
    }

    private AppUser getCurrentAppUser() {
        Long userId = coeScopeGuard.getCurrentUser().getUserId();
        return appUserRepository.findById(userId)
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated user not found"));
    }

    private SurveyAssignmentResponse toResponse(SurveyAssignment assignment, LabDto lab) {
        return SurveyAssignmentResponse.builder()
                .formId(assignment.getId().getFormId())
                .labId(assignment.getId().getLabId())
                .labCode(lab != null ? lab.code() : null)
                .learnerCount(lab != null ? lab.learnerCount() : null)
                .assignedByUserId(assignment.getAssignedBy() != null ? assignment.getAssignedBy().getUserId() : null)
                .assignedByName(assignment.getAssignedBy() != null ? assignment.getAssignedBy().getName() : null)
                .assignedAt(assignment.getAssignedAt())
                .build();
    }
}
