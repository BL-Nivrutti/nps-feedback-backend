package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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
    @Operation(summary = "List survey forms", description = "Lists survey forms filtered by scope/status. COE_ADMIN is restricted to their own CoE.")
    public ResponseEntity<CommonDto<List<SurveyFormResponse>>> listForms(
            @RequestParam(required = false) Long coeId,
            @RequestParam(required = false) Long labTypeId,
            @RequestParam(required = false) Long academicYearId,
            @RequestParam(required = false) Long semesterId,
            @RequestParam(required = false) FormStatus status) {
        List<SurveyFormResponse> forms = surveyFormService.listForms(coeId, labTypeId, academicYearId, semesterId, status);
        return ResponseEntity.ok(CommonDto.success("Survey forms fetched successfully", forms));
    }
}
