package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto;
import com.bridgelabz.nps_feedback_backend.service.SurveyProcessingSpecService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/forms")
@RequiredArgsConstructor
@Tag(name = "Survey Forms", description = "Survey form processing specification endpoints")
public class SurveyProcessingSpecController {

    private final SurveyProcessingSpecService processingSpecService;

    @GetMapping("/{formId}/processing-spec")
    @Operation(summary = "Get processing spec", description = "Returns the stored processing_spec_json for a survey form (SURVEY_ADMIN global; COE_ADMIN own CoE; SUPER_ADMIN denied).")
    public ResponseEntity<CommonDto<ProcessingSpecDto>> getProcessingSpec(@PathVariable Long formId) {
        return ResponseEntity.ok(CommonDto.success(
                "Processing spec fetched successfully",
                processingSpecService.getProcessingSpec(formId)));
    }

    @PutMapping("/{formId}/processing-spec")
    @Operation(
            summary = "Save processing spec",
            description = "Validates processing_spec_json (fields, compute types, AI summarize flag) against mapped questions and stores it on the survey form (Survey Admin only).")
    public ResponseEntity<CommonDto<ProcessingSpecDto>> saveProcessingSpec(
            @PathVariable Long formId,
            @Valid @RequestBody ProcessingSpecDto request) {
        return ResponseEntity.ok(CommonDto.success(
                "Processing spec saved successfully",
                processingSpecService.saveProcessingSpec(formId, request)));
    }
}
