package com.bridgelabz.nps_feedback_backend.mapper;

import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.entity.SurveyWave;
import org.springframework.stereotype.Component;

@Component
public class SurveyWaveMapper {

    public SurveyWaveResponse toResponse(SurveyWave wave) {
        if (wave == null) {
            return null;
        }
        return SurveyWaveResponse.builder()
                .waveId(wave.getWaveId())
                .formId(wave.getForm().getFormId())
                .formName(wave.getForm().getName())
                .coeId(wave.getForm().getCoeId())
                .waveNo(wave.getWaveNo())
                .name(wave.getName())
                .startAt(wave.getStartAt())
                .endAt(wave.getEndAt())
                .status(wave.getStatus())
                .releasedBy(wave.getReleasedBy() != null ? wave.getReleasedBy().getUserId() : null)
                .releasedAt(wave.getReleasedAt())
                .createdBy(wave.getCreatedBy() != null ? wave.getCreatedBy().getUserId() : null)
                .createdAt(wave.getCreatedAt())
                .updatedAt(wave.getUpdatedAt())
                .build();
    }
}
