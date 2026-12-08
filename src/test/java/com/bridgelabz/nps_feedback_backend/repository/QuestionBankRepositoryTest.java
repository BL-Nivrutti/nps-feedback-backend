package com.bridgelabz.nps_feedback_backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
class QuestionBankRepositoryTest {

	@Autowired
	private QuestionBankRepository bankRepository;

	@Autowired
	private QuestionRepository questionRepository;

	@Autowired
	private EntityManager entityManager;

	@Test
	void savesBankQuestionConfigAndOptionsInMysql() {
		String tag = String.valueOf(System.nanoTime());
		String sharedName = "Semester 3 common bank " + tag;
		String paceCode = "Q_PACE_" + tag;

		QuestionBank sharedBank = bankRepository.save(
			QuestionBank.builder()
				.name(sharedName)
				.coeId(null)
				.semesterId(3L)
				.createdBy(1L)
				.build()
		);

		QuestionBank coeBank = bankRepository.save(
			QuestionBank.builder()
				.name("PCCOE Custom Bank")
				.coeId(10L)
				.semesterId(null)
				.createdBy(2L)
				.build()
		);

		Question npsQuestion = Question.builder()
			.bank(sharedBank)
			.code("Q_RECOMMEND")
			.text("How likely are you to recommend the STEP session?")
			.type(QuestionType.LINEAR_SCALE)
			.nps(true)
			.createdBy(1L)
			.config(
				QuestionConfig.builder()
					.min(0)
					.max(10)
					.minLabel("Definitely will not")
					.maxLabel("Definitely will")
					.build()
			)
			.build();

		Question mcqQuestion = Question.builder()
			.bank(sharedBank)
			.code(paceCode)
			.text("How was the pace of this week's sessions?")
			.type(QuestionType.MCQ)
			.createdBy(1L)
			.build();
		mcqQuestion.replaceOptions(
			List.of(
				QuestionOption.builder().label("Too slow").value("SLOW").optionRole(OptionRole.CHOICE).sortOrder(1).build(),
				QuestionOption.builder().label("Just right").value("OK").optionRole(OptionRole.CHOICE).sortOrder(2).build()
			)
		);

		questionRepository.saveAll(List.of(npsQuestion, mcqQuestion));
		entityManager.flush();
		entityManager.clear();

		assertThat(bankRepository.findVisibleForCoe(10L, null, false))
			.extracting(QuestionBank::getBankId)
			.contains(sharedBank.getBankId(), coeBank.getBankId());

		assertThat(bankRepository.findVisibleForCoe(99L, null, false))
			.extracting(QuestionBank::getBankId)
			.contains(sharedBank.getBankId())
			.doesNotContain(coeBank.getBankId());

		List<Question> filtered = questionRepository.findByBankFiltered(
			sharedBank.getBankId(),
			QuestionType.LINEAR_SCALE,
			true,
			"recommend",
			false
		);
		assertThat(filtered).hasSize(1);
		assertThat(filtered.get(0).getConfig().getMax()).isEqualTo(10);

		Question reloadedMcq = questionRepository.findByIdWithOptions(mcqQuestion.getQuestionId()).orElseThrow();
		assertThat(reloadedMcq.getOptions()).hasSize(2);
		assertThat(reloadedMcq.getOptions().get(0).getLabel()).isEqualTo("Too slow");

		assertThat(bankRepository.existsDuplicateInScope(sharedName.toLowerCase(), null, 3L, null)).isTrue();
		assertThat(bankRepository.existsDuplicateInScope(sharedName.toLowerCase(), null, 3L, sharedBank.getBankId()))
			.isFalse();

		String isolatedBankName = "Isolated Scope Bank " + System.nanoTime();
		bankRepository.save(
			QuestionBank.builder()
				.name(isolatedBankName)
				.coeId(1001L)
				.semesterId(1L)
				.createdBy(1L)
				.build()
		);
		entityManager.flush();
		assertThat(bankRepository.existsDuplicateInScope(isolatedBankName, 1001L, 1L, null)).isTrue();
		assertThat(bankRepository.existsDuplicateInScope(isolatedBankName, 1002L, 1L, null)).isFalse();

		assertThat(questionRepository.countActiveByBankIds(List.of(sharedBank.getBankId()))).hasSize(1);

		List<Question> visibleForCoe10 = questionRepository.searchVisibleQuestions(
			false,
			10L,
			null,
			null,
			null,
			"Q!_PACE!_" + tag,
			false
		);
		assertThat(visibleForCoe10).extracting(Question::getCode).containsExactly(paceCode);
		assertThat(questionRepository.findLowercaseCodesByBankId(sharedBank.getBankId()))
			.containsExactlyInAnyOrder("q_recommend", paceCode.toLowerCase());
	}
}
