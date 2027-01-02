package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyAssignmentResponse;

import java.util.List;

/**
 * Survey Admin lab assignment operations for survey forms (FORM-BE-07).
 */
public interface SurveyAssignmentService {

    List<SurveyAssignmentResponse> getAssignments(Long formId);

    List<SurveyAssignmentResponse> assignLabs(Long formId, List<Long> labIds);

    List<SurveyAssignmentResponse> replaceAssignments(Long formId, List<Long> labIds);

    void unassignLab(Long formId, Long labId);

    List<LabDto> getUnassignedLabsInScope(Long coeId, Long labTypeId, Long academicYearId, Long semesterId);
}
