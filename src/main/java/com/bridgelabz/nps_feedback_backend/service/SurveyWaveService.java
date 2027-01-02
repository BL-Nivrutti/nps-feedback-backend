package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.InvitationGenerationResponse;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveReleaseResponse;

import java.util.List;

public interface SurveyWaveService {

    SurveyWaveResponse createWave(Long formId, CreateSurveyWaveRequest request);

    WaveReleaseResponse releaseWave(Long waveId);

    InvitationGenerationResponse generateInvitations(Long waveId);

    List<SurveyWaveResponse> listWavesByForm(Long formId);

    SurveyWaveResponse getWave(Long waveId);
}
