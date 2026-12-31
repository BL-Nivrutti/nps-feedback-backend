package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.AssignLabsRequest;
import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyAssignmentResponse;
import com.bridgelabz.nps_feedback_backend.service.SurveyAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/forms")
@RequiredArgsConstructor
@Tag(name = "Survey Forms", description = "Survey Admin lab assignment endpoints for survey forms")
public class SurveyAssignmentController {

    private final SurveyAssignmentService surveyAssignmentService;

    @GetMapping("/{formId}/assignments")
    @Operation(summary = "List assigned labs", description = "Returns labs assigned to the survey form.")
    public ResponseEntity<CommonDto<List<SurveyAssignmentResponse>>> getAssignments(@PathVariable Long formId) {
        return ResponseEntity.ok(CommonDto.success(
                "Survey assignments fetched successfully",
                surveyAssignmentService.getAssignments(formId)));
    }

    @PostMapping("/{formId}/assignments")
    @Operation(
            summary = "Assign form to labs (Survey Admin)",
            description = "Adds lab assignments to an ACTIVE survey form after validating scope and one-active-form-per-lab rules.")
    public ResponseEntity<CommonDto<List<SurveyAssignmentResponse>>> assignLabs(
            @PathVariable Long formId,
            @Valid @RequestBody AssignLabsRequest request) {
        return ResponseEntity.ok(CommonDto.success(
                "Labs assigned to survey form successfully",
                surveyAssignmentService.assignLabs(formId, request.getLabIds())));
    }

    @PutMapping("/{formId}/assignments")
    @Operation(
            summary = "Replace form lab assignments (Survey Admin)",
            description = "Replaces the full set of assigned labs on an ACTIVE survey form.")
    public ResponseEntity<CommonDto<List<SurveyAssignmentResponse>>> replaceAssignments(
            @PathVariable Long formId,
            @Valid @RequestBody AssignLabsRequest request) {
        return ResponseEntity.ok(CommonDto.success(
                "Survey form lab assignments updated successfully",
                surveyAssignmentService.replaceAssignments(formId, request.getLabIds())));
    }

    @DeleteMapping("/{formId}/assignments/{labId}")
    @Operation(
            summary = "Unassign a lab from form (Survey Admin)",
            description = "Removes a single lab assignment from the survey form.")
    public ResponseEntity<CommonDto<Void>> unassignLab(
            @PathVariable Long formId,
            @PathVariable Long labId) {
        surveyAssignmentService.unassignLab(formId, labId);
        return ResponseEntity.ok(CommonDto.success("Lab unassigned from survey form successfully"));
    }

    @GetMapping("/unassigned-labs")
    @Operation(
            summary = "List unassigned labs in scope",
            description = "Returns labs matching the scope that do not currently have an ACTIVE survey form assigned.")
    public ResponseEntity<CommonDto<List<LabDto>>> getUnassignedLabsInScope(
            @RequestParam Long coeId,
            @RequestParam Long labTypeId,
            @RequestParam Long academicYearId,
            @RequestParam Long semesterId) {
        return ResponseEntity.ok(CommonDto.success(
                "Unassigned labs fetched successfully",
                surveyAssignmentService.getUnassignedLabsInScope(coeId, labTypeId, academicYearId, semesterId)));
    }
}
