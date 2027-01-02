package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.enums.WaveStatus;
import com.bridgelabz.nps_feedback_backend.repository.SurveyWaveRepository;
import com.bridgelabz.nps_feedback_backend.service.FormWaveStatusLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.EnumSet;
import java.util.Set;

/**
 * Real implementation of {@link FormWaveStatusLookup} backed by {@code survey_wave}.
 * Overrides {@link DefaultFormWaveStatusLookup} automatically once the Wave schema is active.
 */
@Service
@RequiredArgsConstructor
public class WaveFormWaveStatusLookup implements FormWaveStatusLookup {

    private static final Set<WaveStatus> RELEASED_STATUSES =
            EnumSet.of(WaveStatus.ACTIVE, WaveStatus.ON_HOLD, WaveStatus.CLOSED);

    private final SurveyWaveRepository surveyWaveRepository;

    @Override
    public boolean hasReleasedWave(Long formId) {
        return surveyWaveRepository.existsByFormFormIdAndStatusIn(formId, RELEASED_STATUSES);
    }
}
