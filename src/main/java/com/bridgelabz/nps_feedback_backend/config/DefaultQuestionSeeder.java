package com.bridgelabz.nps_feedback_backend.config;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import com.bridgelabz.nps_feedback_backend.entity.DefaultQuestion;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.repository.DefaultQuestionRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds the baseline starter question templates ({@code Q_EMAIL} and {@code Q_RECOMMEND} NPS) into
 * {@code default_question} when empty, without creating any pre-populated {@code question_bank} records.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DefaultQuestionSeeder implements CommandLineRunner {

	private final DefaultQuestionRepository defaultQuestionRepository;

	@Override
	@Transactional
	public void run(String... args) {
		if (defaultQuestionRepository.count() > 0) {
			log.debug("Default question templates already exist; skipping seed.");
			return;
		}

		List<DefaultQuestion> defaults = List.of(
			DefaultQuestion.builder()
				.code("Q_EMAIL")
				.text("Email")
				.type(QuestionType.EMAIL)
				.config(null)
				.nps(false)
				.active(true)
				.sortOrder(1)
				.build(),
			DefaultQuestion.builder()
				.code("Q_RECOMMEND")
				.text("How likely are you to recommend the STEP session to a fellow student?")
				.type(QuestionType.LINEAR_SCALE)
				.config(
					QuestionConfig.builder()
						.min(QuestionBankConstants.DEFAULT_NPS_MIN)
						.max(QuestionBankConstants.DEFAULT_NPS_MAX)
						.minLabel(QuestionBankConstants.DEFAULT_NPS_MIN_LABEL)
						.maxLabel(QuestionBankConstants.DEFAULT_NPS_MAX_LABEL)
						.build()
				)
				.nps(true)
				.active(true)
				.sortOrder(2)
				.build()
		);

		try {
			defaultQuestionRepository.saveAll(defaults);
			log.info("Seeded {} default question templates into default_question table", defaults.size());
		} catch (DataIntegrityViolationException ex) {
			log.warn("Default question seed skipped due to concurrent insert", ex);
		}
	}
}
