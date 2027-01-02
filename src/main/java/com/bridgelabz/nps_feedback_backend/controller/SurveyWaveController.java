package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.InvitationGenerationResponse;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveInvitationAdminResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveLabLinkAdminResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveLabResponse;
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
    @Operation(summary = "Release a SCHEDULED wave and generate lab & personal links",
            description = "Transitions a SCHEDULED wave to ACTIVE and atomically generates wave_lab tokens per assigned lab plus survey_invitation tokens per learner (Survey Admin only).")
    public ResponseEntity<CommonDto<WaveReleaseResponse>> releaseWave(@PathVariable Long waveId) {
        WaveReleaseResponse released = surveyWaveService.releaseWave(waveId);
        return ResponseEntity.ok(CommonDto.success("Survey wave released successfully", released));
    }

    @PostMapping("/waves/{waveId}/invitations/generate")
    @Operation(summary = "Generate missing personal invitations for late-joining learners",
            description = "Idempotently syncs learners from Master Data API for all labs in an ACTIVE or ON_HOLD wave, creating survey_invitation rows only for learners who do not already have one without modifying existing tokens (Survey Admin only).")
    public ResponseEntity<CommonDto<InvitationGenerationResponse>> generateInvitations(@PathVariable Long waveId) {
        InvitationGenerationResponse result = surveyWaveService.generateInvitations(waveId);
        return ResponseEntity.ok(CommonDto.success("Personal invitations synced successfully", result));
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

    @GetMapping("/waves/{waveId}/links")
    @Operation(summary = "List lab links with response counts for a wave",
            description = "Returns all wave_lab links along with grouped invited, responded, and response counts per lab (CoE-scoped for COE_ADMIN).")
    public ResponseEntity<CommonDto<List<WaveLabLinkAdminResponse>>> listWaveLabLinks(@PathVariable Long waveId) {
        return ResponseEntity.ok(CommonDto.success(
                "Wave lab links fetched successfully", surveyWaveService.listWaveLabLinks(waveId)));
    }

    @GetMapping("/waves/{waveId}/labs/{labId}/invitations")
    @Operation(summary = "List learner invitations for a lab in a wave",
            description = "Returns learners with computed status (NOT_SENT, SENT, DELIVERED, BOUNCED, RESPONDED). Raw personal tokens are returned only for SURVEY_ADMIN; masked for COE_ADMIN.")
    public ResponseEntity<CommonDto<List<WaveInvitationAdminResponse>>> listLabInvitations(
            @PathVariable Long waveId,
            @PathVariable Long labId) {
        return ResponseEntity.ok(CommonDto.success(
                "Lab invitations fetched successfully", surveyWaveService.listLabInvitations(waveId, labId)));
    }

    @PostMapping("/waves/{waveId}/labs/{labId}/link/regenerate")
    @Operation(summary = "Regenerate a lab link token",
            description = "Replaces the lab link token immediately (invalidating the previous token) and re-enables the link if disabled (Survey Admin only).")
    public ResponseEntity<CommonDto<WaveLabResponse>> regenerateLabLink(
            @PathVariable Long waveId,
            @PathVariable Long labId) {
        return ResponseEntity.ok(CommonDto.success(
                "Lab link regenerated successfully", surveyWaveService.regenerateLabLink(waveId, labId)));
    }

    @PostMapping("/waves/{waveId}/labs/{labId}/link/disable")
    @Operation(summary = "Disable a lab link",
            description = "Marks the lab link inactive and records disabledAt (Survey Admin only).")
    public ResponseEntity<CommonDto<WaveLabResponse>> disableLabLink(
            @PathVariable Long waveId,
            @PathVariable Long labId) {
        return ResponseEntity.ok(CommonDto.success(
                "Lab link disabled successfully", surveyWaveService.disableLabLink(waveId, labId)));
    }

    @PostMapping("/waves/{waveId}/invitations/{invitationId}/regenerate")
    @Operation(summary = "Regenerate a learner personal invitation token",
            description = "Atomically replaces token & token_hash (invalidating the previous link) only if the invitation has not yet been responded to (Survey Admin only).")
    public ResponseEntity<CommonDto<WaveInvitationAdminResponse>> regenerateInvitationLink(
            @PathVariable Long waveId,
            @PathVariable Long invitationId) {
        return ResponseEntity.ok(CommonDto.success(
                "Invitation link regenerated successfully",
                surveyWaveService.regenerateInvitationLink(waveId, invitationId)));
    }

    @PostMapping("/waves/{waveId}/invitations/{invitationId}/disable")
    @Operation(summary = "Disable a learner personal invitation link",
            description = "Atomically marks the invitation inactive and sets disabledAt only if not yet responded to (Survey Admin only).")
    public ResponseEntity<CommonDto<WaveInvitationAdminResponse>> disableInvitationLink(
            @PathVariable Long waveId,
            @PathVariable Long invitationId) {
        return ResponseEntity.ok(CommonDto.success(
                "Invitation link disabled successfully",
                surveyWaveService.disableInvitationLink(waveId, invitationId)));
    }
}
