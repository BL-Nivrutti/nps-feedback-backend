package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.service.QuestionUsageLookup;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Default {@link QuestionUsageLookup} used before {@code FORM-BE-01} and wave tables exist.
 */
public class DefaultQuestionUsageLookup implements QuestionUsageLookup {

	@Override
	public long countFormsUsingQuestion(Long questionId) {
		return 0L;
	}

	@Override
	public Map<Long, Long> countFormsUsingQuestions(Collection<Long> questionIds) {
		return Collections.emptyMap();
	}

	@Override
	public boolean isQuestionLockedByReleasedWave(Long questionId) {
		return false;
	}

	@Override
	public Set<Long> findLockedQuestionIds(Collection<Long> questionIds) {
		return Collections.emptySet();
	}

	@Override
	public long countSurveysUsingBank(Long bankId) {
		return 0L;
	}

	@Override
	public Map<Long, Long> countSurveysUsingBanks(Collection<Long> bankIds) {
		return Collections.emptyMap();
	}
}
