package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.dto.FormQuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.dto.UpdateFormQuestionsRequest;
import com.bridgelabz.nps_feedback_backend.dto.UpdateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
@Tag(name = "Survey Forms", description = "Survey form CRUD, questions, versioning, and lab assignment endpoints")
public class SurveyFormController {

    private final SurveyFormService surveyFormService;

    @GetMapping
    @Operation(summary = "List survey forms", description = "Lists survey forms filtered by scope/status. COE_ADMIN is restricted to their own CoE; SUPER_ADMIN is denied.")
    public ResponseEntity<CommonDto<List<SurveyFormResponse>>> listForms(
            @RequestParam(required = false) Long coeId,
            @RequestParam(required = false) Long labTypeId,
            @RequestParam(required = false) Long academicYearId,
            @RequestParam(required = false) Long semesterId,
            @RequestParam(required = false) FormStatus status) {
        List<SurveyFormResponse> forms = surveyFormService.listForms(coeId, labTypeId, academicYearId, semesterId, status);
        return ResponseEntity.ok(CommonDto.success("Survey forms fetched successfully", forms));
    }

    @PostMapping
    @Operation(summary = "Create survey form", description = "Creates a new DRAFT v1 survey form for a valid scope with labs (Survey Admin only).")
    public ResponseEntity<CommonDto<SurveyFormResponse>> createForm(@Valid @RequestBody CreateSurveyFormRequest request) {
        SurveyFormResponse created = surveyFormService.createForm(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(CommonDto.success("Survey form created successfully", created));
    }

    @GetMapping("/{formId}")
    @Operation(summary = "Get survey form", description = "Returns survey form details by ID (CoE-scoped for COE_ADMIN).")
    public ResponseEntity<CommonDto<SurveyFormResponse>> getForm(@PathVariable Long formId) {
        return ResponseEntity.ok(CommonDto.success("Survey form fetched successfully", surveyFormService.getForm(formId)));
    }

    @PatchMapping("/{formId}")
    @Operation(summary = "Update survey form", description = "Updates survey form name and/or description (Survey Admin only; blocked if RETIRED).")
    public ResponseEntity<CommonDto<SurveyFormResponse>> updateForm(
            @PathVariable Long formId,
            @Valid @RequestBody UpdateSurveyFormRequest request) {
        return ResponseEntity.ok(CommonDto.success("Survey form updated successfully", surveyFormService.updateForm(formId, request)));
    }

    @GetMapping("/{formId}/questions")
    @Operation(summary = "Get form questions", description = "Returns ordered questions mapped to the survey form.")
    public ResponseEntity<CommonDto<List<FormQuestionResponse>>> getFormQuestions(@PathVariable Long formId) {
        return ResponseEntity.ok(CommonDto.success(
                "Form questions fetched successfully", surveyFormService.getFormQuestions(formId)));
    }

    @PutMapping("/{formId}/questions")
    @Operation(summary = "Replace form questions", description = "Replaces ordered bank questions on a survey form with required flags and optional reworded text (Survey Admin only). Rejects questions from banks the user cannot see.")
    public ResponseEntity<CommonDto<List<FormQuestionResponse>>> updateFormQuestions(
            @PathVariable Long formId,
            @Valid @RequestBody UpdateFormQuestionsRequest request) {
        return ResponseEntity.ok(CommonDto.success(
                "Form questions updated successfully", surveyFormService.updateFormQuestions(formId, request)));
    }

    @PostMapping("/{formId}/versions")
    @Operation(summary = "Create new form version", description = "Creates a DRAFT v+1 copy of the form and its question mappings, preserving parentFormQuestionId lineage for wave comparison (Survey Admin only).")
    public ResponseEntity<CommonDto<SurveyFormResponse>> createNewVersion(@PathVariable Long formId) {
        SurveyFormResponse created = surveyFormService.createNewVersion(formId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(CommonDto.success("New survey form version created successfully", created));
    }

    @GetMapping("/{formId}/versions")
    @Operation(summary = "List form versions", description = "Lists all versions of the survey form within the same scope, newest first.")
    public ResponseEntity<CommonDto<List<SurveyFormResponse>>> listFormVersions(@PathVariable Long formId) {
        return ResponseEntity.ok(CommonDto.success(
                "Survey form versions fetched successfully", surveyFormService.listFormVersions(formId)));
    }
}
