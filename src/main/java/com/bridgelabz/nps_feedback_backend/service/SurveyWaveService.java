package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.InvitationGenerationResponse;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveInvitationAdminResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveLabLinkAdminResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveLabResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveReleaseResponse;

import java.util.List;

public interface SurveyWaveService {

    SurveyWaveResponse createWave(Long formId, CreateSurveyWaveRequest request);

    WaveReleaseResponse releaseWave(Long waveId);

    InvitationGenerationResponse generateInvitations(Long waveId);

    List<SurveyWaveResponse> listWavesByForm(Long formId);

    SurveyWaveResponse getWave(Long waveId);

    List<WaveLabLinkAdminResponse> listWaveLabLinks(Long waveId);

    List<WaveInvitationAdminResponse> listLabInvitations(Long waveId, Long labId);

    WaveLabResponse regenerateLabLink(Long waveId, Long labId);

    WaveLabResponse disableLabLink(Long waveId, Long labId);

    WaveInvitationAdminResponse regenerateInvitationLink(Long waveId, Long invitationId);

    WaveInvitationAdminResponse disableInvitationLink(Long waveId, Long invitationId);
}
