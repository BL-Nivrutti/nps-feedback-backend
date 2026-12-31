package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormRenderResponse;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormRenderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/forms")
@RequiredArgsConstructor
@Tag(name = "Survey Forms", description = "Learner-ready render payload endpoint")
public class SurveyFormRenderController {

    private final SurveyFormRenderService surveyFormRenderService;

    @GetMapping("/{formId}/render")
    @Operation(
            summary = "Get form render payload",
            description = "Returns learner-ready JSON (ordered questions, options, grid rows/columns, scale config, required flag), cached per published version (SURVEY_ADMIN global; COE_ADMIN own CoE; SUPER_ADMIN denied).")
    public ResponseEntity<CommonDto<SurveyFormRenderResponse>> getRenderPayload(@PathVariable Long formId) {
        return ResponseEntity.ok(CommonDto.success(
                "Survey form render payload fetched successfully",
                surveyFormRenderService.getRenderPayload(formId)));
    }
}
