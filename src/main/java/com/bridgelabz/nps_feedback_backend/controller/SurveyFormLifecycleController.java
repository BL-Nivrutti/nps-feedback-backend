package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/forms")
@RequiredArgsConstructor
@Tag(name = "Survey Forms", description = "Survey form lifecycle endpoints (publish and retire)")
public class SurveyFormLifecycleController {

    private final SurveyFormLifecycleService surveyFormLifecycleService;

    @PostMapping("/{formId}/publish")
    @Operation(
            summary = "Publish survey form",
            description = "Transitions a DRAFT survey form to ACTIVE (Survey Admin only; requires 1+ question and 1 NPS scale question by default; auto-retires any prior ACTIVE version in the same scope).")
    public ResponseEntity<CommonDto<SurveyFormResponse>> publishForm(
            @PathVariable Long formId,
            @Parameter(description = "Whether exactly one NPS LINEAR_SCALE question is required (default true)")
            @RequestParam(defaultValue = "true") boolean requireNps) {
        return ResponseEntity.ok(CommonDto.success(
                "Survey form published successfully",
                surveyFormLifecycleService.publishForm(formId, requireNps)));
    }

    @PostMapping("/{formId}/retire")
    @Operation(
            summary = "Retire survey form",
            description = "Transitions an ACTIVE survey form to RETIRED (Survey Admin only).")
    public ResponseEntity<CommonDto<SurveyFormResponse>> retireForm(@PathVariable Long formId) {
        return ResponseEntity.ok(CommonDto.success(
                "Survey form retired successfully",
                surveyFormLifecycleService.retireForm(formId)));
    }
}
