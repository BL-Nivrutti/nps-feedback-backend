package com.bridgelabz.nps_feedback_backend.service;

/**
 * Lookup hook to determine whether a survey form has at least one released wave.
 * The default implementation returns {@code false} until the Wave module registers a real bean.
 */
public interface FormWaveStatusLookup {

    boolean hasReleasedWave(Long formId);
}
