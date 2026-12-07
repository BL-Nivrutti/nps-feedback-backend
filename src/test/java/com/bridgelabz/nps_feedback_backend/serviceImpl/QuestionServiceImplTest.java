package com.bridgelabz.nps_feedback_backend.serviceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionUpdateRequest;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.enums.UserRole;
import com.bridgelabz.nps_feedback_backend.exception.DuplicateResourceException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenActionException;
import com.bridgelabz.nps_feedback_backend.exception.QuestionLockedException;
import com.bridgelabz.nps_feedback_backend.mapper.QuestionMapper;
import com.bridgelabz.nps_feedback_backend.repository.QuestionBankRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.security.CurrentUser;
import com.bridgelabz.nps_feedback_backend.security.CurrentUserProvider;
import com.bridgelabz.nps_feedback_backend.service.QuestionUsageLookup;
import com.bridgelabz.nps_feedback_backend.util.QuestionValidator;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class QuestionServiceImplTest {

	@Mock
	private QuestionRepository questionRepository;

	@Mock
	private QuestionBankRepository bankRepository;

	@Mock
	private CurrentUserProvider currentUserProvider;

	@Mock
	private QuestionUsageLookup questionUsageLookup;

	private QuestionServiceImpl service;

	private static final CurrentUser SUPER_ADMIN =
		new CurrentUser(1L, UserRole.SUPER_ADMIN, null, "super@nps.test");
	private static final CurrentUser COE_10_ADMIN =
		new CurrentUser(2L, UserRole.COE_ADMIN, 10L, "coe10@nps.test");

	@BeforeEach
	void setUp() {
		service = new QuestionServiceImpl(
			questionRepository,
			bankRepository,
			new QuestionMapper(),
			new QuestionValidator(),
			currentUserProvider,
			questionUsageLookup
		);
	}

	@Test
	void createQuestionWithOptionsSavesAtomically() {
		QuestionBank bank = bank(1L, null);
		when(currentUserProvider.getCurrentUser()).thenReturn(SUPER_ADMIN);
		when(bankRepository.findById(1L)).thenReturn(Optional.of(bank));
		when(questionRepository.existsByBankBankIdAndCodeIgnoreCase(1L, "Q_PACE")).thenReturn(false);
		when(questionRepository.save(any(Question.class))).thenAnswer(inv -> {
			Question q = inv.getArgument(0);
			q.setQuestionId(55L);
			return q;
		});

		QuestionCreateRequest request = new QuestionCreateRequest(
			"Q_PACE",
			"How was the pace?",
			QuestionType.MCQ,
			null,
			false,
			List.of(
				new QuestionOptionDto(null, "Too slow", "SLOW", OptionRole.CHOICE, 1),
				new QuestionOptionDto(null, "Just right", "OK", OptionRole.CHOICE, 2)
			)
		);

		QuestionResponse response = service.createQuestion(1L, request);

		assertThat(response.questionId()).isEqualTo(55L);
		assertThat(response.options()).hasSize(2);
		assertThat(response.createdBy()).isEqualTo(1L);
	}

	@Test
	void createQuestionRejectsDuplicateCodeAndSharedBankByCoeAdmin() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(bankRepository.findById(1L)).thenReturn(Optional.of(bank(1L, null)));

		QuestionCreateRequest req = new QuestionCreateRequest("Q_EMAIL", "Email", QuestionType.EMAIL, null, false, null);
		assertThatThrownBy(() -> service.createQuestion(1L, req))
			.isInstanceOf(ForbiddenActionException.class);

		when(currentUserProvider.getCurrentUser()).thenReturn(SUPER_ADMIN);
		when(questionRepository.existsByBankBankIdAndCodeIgnoreCase(1L, "Q_EMAIL")).thenReturn(true);
		assertThatThrownBy(() -> service.createQuestion(1L, req))
			.isInstanceOf(DuplicateResourceException.class);
	}

	@Test
	void getQuestionsByBankIncludesUsageCountAndSearch() {
		QuestionBank bank = bank(1L, null);
		Question q = Question.builder()
			.questionId(10L)
			.bank(bank)
			.code("Q_RECOMMEND")
			.text("Recommend?")
			.type(QuestionType.LINEAR_SCALE)
			.nps(true)
			.config(QuestionConfig.builder().min(0).max(10).minLabel("No").maxLabel("Yes").build())
			.createdBy(1L)
			.updatedBy(1L)
			.createdAt(Instant.now())
			.updatedAt(Instant.now())
			.build();

		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(bankRepository.findById(1L)).thenReturn(Optional.of(bank));
		when(questionRepository.findByBankFiltered(1L, QuestionType.LINEAR_SCALE, true, "recommend", false))
			.thenReturn(List.of(q));
		when(questionUsageLookup.countFormsUsingQuestions(List.of(10L))).thenReturn(Map.of(10L, 3L));
		when(questionUsageLookup.isQuestionLockedByReleasedWave(10L)).thenReturn(true);

		List<QuestionResponse> responses = service.getQuestionsByBank(1L, QuestionType.LINEAR_SCALE, true, " recommend ", false);

		assertThat(responses).hasSize(1);
		assertThat(responses.get(0).inForms()).isEqualTo(3L);
		assertThat(responses.get(0).locked()).isTrue();
	}

	@Test
	void updateLockedQuestionAllowsRewordButBlocksTypeChange() {
		QuestionBank bank = bank(1L, 10L);
		Question existing = Question.builder()
			.questionId(10L)
			.bank(bank)
			.code("Q_RECOMMEND")
			.text("Old wording")
			.type(QuestionType.LINEAR_SCALE)
			.nps(true)
			.config(QuestionConfig.builder().min(0).max(10).minLabel("No").maxLabel("Yes").build())
			.createdBy(2L)
			.updatedBy(2L)
			.build();

		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(questionRepository.findByIdWithOptions(10L)).thenReturn(Optional.of(existing));
		when(questionUsageLookup.isQuestionLockedByReleasedWave(10L)).thenReturn(true);
		when(questionUsageLookup.countFormsUsingQuestion(10L)).thenReturn(2L);
		when(questionRepository.save(any(Question.class))).thenAnswer(inv -> inv.getArgument(0));

		QuestionResponse reworded = service.updateQuestion(
			10L,
			new QuestionUpdateRequest(null, "Updated wording", null, null, null, null)
		);
		assertThat(reworded.text()).isEqualTo("Updated wording");
		assertThat(reworded.locked()).isTrue();

		assertThatThrownBy(() -> service.updateQuestion(
			10L,
			new QuestionUpdateRequest(null, null, QuestionType.PARAGRAPH, null, null, null)
		)).isInstanceOf(QuestionLockedException.class);
	}

	@Test
	void updateUnlockedQuestionValidatesScaleConfig() {
		QuestionBank bank = bank(1L, 10L);
		Question existing = Question.builder()
			.questionId(10L)
			.bank(bank)
			.code("Q_RECOMMEND")
			.text("Recommend?")
			.type(QuestionType.LINEAR_SCALE)
			.nps(true)
			.config(QuestionConfig.builder().min(0).max(10).minLabel("No").maxLabel("Yes").build())
			.createdBy(2L)
			.updatedBy(2L)
			.build();

		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(questionRepository.findByIdWithOptions(10L)).thenReturn(Optional.of(existing));
		when(questionUsageLookup.isQuestionLockedByReleasedWave(10L)).thenReturn(false);
		when(questionRepository.save(any(Question.class))).thenAnswer(inv -> inv.getArgument(0));

		QuestionResponse updated = service.updateQuestion(
			10L,
			new QuestionUpdateRequest(null, null, null, new ScaleConfigDto(1, 10, "Low", "High"), null, null)
		);
		assertThat(updated.config().min()).isEqualTo(1);
		assertThat(updated.config().minLabel()).isEqualTo("Low");
	}

	private QuestionBank bank(Long id, Long coeId) {
		return QuestionBank.builder().bankId(id).name("Test Bank").coeId(coeId).createdBy(1L).build();
	}
}
