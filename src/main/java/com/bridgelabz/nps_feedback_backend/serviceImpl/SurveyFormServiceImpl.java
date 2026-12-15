package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SurveyFormServiceImpl implements SurveyFormService {

    private final SurveyFormRepository surveyFormRepository;
    private final SurveyAssignmentRepository surveyAssignmentRepository;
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
