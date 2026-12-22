package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.service.FormWaveStatusLookup;

public class DefaultFormWaveStatusLookup implements FormWaveStatusLookup {

    @Override
    public boolean hasReleasedWave(Long formId) {
        return false;
    }
}
