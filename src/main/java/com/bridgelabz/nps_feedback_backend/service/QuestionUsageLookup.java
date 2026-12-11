package com.bridgelabz.nps_feedback_backend.service;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

public interface QuestionUsageLookup {

	long countFormsUsingQuestion(Long questionId);

	Map<Long, Long> countFormsUsingQuestions(Collection<Long> questionIds);

	boolean isQuestionLockedByReleasedWave(Long questionId);

	Set<Long> findLockedQuestionIds(Collection<Long> questionIds);

	long countSurveysUsingBank(Long bankId);

	Map<Long, Long> countSurveysUsingBanks(Collection<Long> bankIds);
}
