package com.bridgelabz.nps_feedback_backend.mapper;

import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Shared mapper for converting {@link SurveyForm} entities into {@link SurveyFormResponse} DTOs.
 */
@Component
@RequiredArgsConstructor
public class SurveyFormMapper {

    private final SurveyAssignmentRepository surveyAssignmentRepository;

    public SurveyFormResponse toResponse(SurveyForm form) {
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
