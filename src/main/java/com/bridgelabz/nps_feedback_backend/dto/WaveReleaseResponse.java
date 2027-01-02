package com.bridgelabz.nps_feedback_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaveReleaseResponse {
    private SurveyWaveResponse wave;
    private int generatedLabLinks;
    private int existingLabLinks;
    private int generatedInvitations;
    private int existingInvitations;
    private int skippedDuplicates;
    private int skippedInvalidLearners;
    private List<WaveLabResponse> labLinks;
}
