package com.bridgelabz.nps_feedback_backend.service;

import java.util.Collection;
import java.util.Map;

/**
 * Integration boundary for querying Survey Form / Wave usage of Question Bank questions.
 * Implemented by the Survey Form module once {@code form_question} and {@code survey_wave} exist.
 */
public interface QuestionUsageLookup {

	long countFormsUsingQuestion(Long questionId);

	Map<Long, Long> countFormsUsingQuestions(Collection<Long> questionIds);

	boolean isQuestionLockedByReleasedWave(Long questionId);
}
