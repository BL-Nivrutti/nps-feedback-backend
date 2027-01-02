package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;

import java.util.List;

public interface SurveyWaveService {

    SurveyWaveResponse createWave(Long formId, CreateSurveyWaveRequest request);

    List<SurveyWaveResponse> listWavesByForm(Long formId);

    SurveyWaveResponse getWave(Long waveId);
}
