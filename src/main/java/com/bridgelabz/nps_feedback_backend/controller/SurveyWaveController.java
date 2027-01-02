package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveReleaseResponse;
import com.bridgelabz.nps_feedback_backend.service.SurveyWaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Survey Waves", description = "Minimal wave setup endpoints for learner form links (LINK-BE-01)")
public class SurveyWaveController {

    private final SurveyWaveService surveyWaveService;

    @PostMapping("/forms/{formId}/waves")
    @Operation(summary = "Create wave for an ACTIVE survey form",
            description = "Creates a new SCHEDULED wave with sequential waveNo for an ACTIVE survey form (Survey Admin only).")
    public ResponseEntity<CommonDto<SurveyWaveResponse>> createWave(
            @PathVariable Long formId,
            @Valid @RequestBody CreateSurveyWaveRequest request) {
        SurveyWaveResponse created = surveyWaveService.createWave(formId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(CommonDto.success("Survey wave created successfully", created));
    }

    @PostMapping("/waves/{waveId}/release")
    @Operation(summary = "Release a SCHEDULED wave and generate lab links",
            description = "Transitions a SCHEDULED wave to ACTIVE and generates one 128-bit base62 wave_lab token per assigned lab (Survey Admin only).")
    public ResponseEntity<CommonDto<WaveReleaseResponse>> releaseWave(@PathVariable Long waveId) {
        WaveReleaseResponse released = surveyWaveService.releaseWave(waveId);
        return ResponseEntity.ok(CommonDto.success("Survey wave released successfully", released));
    }

    @GetMapping("/forms/{formId}/waves")
    @Operation(summary = "List waves for a survey form",
            description = "Lists all waves belonging to the given survey form ordered by waveNo ascending.")
    public ResponseEntity<CommonDto<List<SurveyWaveResponse>>> listWavesByForm(@PathVariable Long formId) {
        return ResponseEntity.ok(CommonDto.success(
                "Survey waves fetched successfully", surveyWaveService.listWavesByForm(formId)));
    }

    @GetMapping("/waves/{waveId}")
    @Operation(summary = "Get survey wave by ID",
            description = "Returns wave details for a single wave (CoE-scoped for COE_ADMIN).")
    public ResponseEntity<CommonDto<SurveyWaveResponse>> getWave(@PathVariable Long waveId) {
        return ResponseEntity.ok(CommonDto.success(
                "Survey wave fetched successfully", surveyWaveService.getWave(waveId)));
    }
}
