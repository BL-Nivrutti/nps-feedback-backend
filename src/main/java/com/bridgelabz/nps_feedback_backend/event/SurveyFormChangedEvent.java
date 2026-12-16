package com.bridgelabz.nps_feedback_backend.event;

/**
 * Domain event emitted when a survey form transitions lifecycle state so caches can react without tight coupling.
 */
public record SurveyFormChangedEvent(Long formId) {
}
