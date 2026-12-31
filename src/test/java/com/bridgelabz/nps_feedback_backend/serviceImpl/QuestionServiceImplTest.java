package com.bridgelabz.nps_feedback_backend.serviceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionUpdateRequest;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.enums.UserRole;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import com.bridgelabz.nps_feedback_backend.exception.DuplicateResourceException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenActionException;
import com.bridgelabz.nps_feedback_backend.exception.QuestionLockedException;
import com.bridgelabz.nps_feedback_backend.mapper.QuestionMapper;
import com.bridgelabz.nps_feedback_backend.repository.QuestionBankRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.security.CurrentUser;
import com.bridgelabz.nps_feedback_backend.security.CurrentUserProvider;
import com.bridgelabz.nps_feedback_backend.service.QuestionUsageLookup;
import com.bridgelabz.nps_feedback_backend.util.QuestionCsvParser;
import com.bridgelabz.nps_feedback_backend.util.QuestionValidator;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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
		new CurrentUser(1L, UserRole.SURVEY_ADMIN, null, "survey@nps.test");
	private static final CurrentUser COE_10_ADMIN =
		new CurrentUser(2L, UserRole.COE_ADMIN, 10L, "coe10@nps.test");

	@BeforeEach
	void setUp() {
		service = new QuestionServiceImpl(
			questionRepository,
			bankRepository,
			new QuestionMapper(),
			new QuestionValidator(),
			new QuestionCsvParser(),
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
		when(questionUsageLookup.findLockedQuestionIds(List.of(10L))).thenReturn(Set.of(10L));

		List<QuestionResponse> responses = service.getQuestionsByBank(1L, QuestionType.LINEAR_SCALE, true, " recommend ", false);

		assertThat(responses).hasSize(1);
		assertThat(responses.get(0).inForms()).isEqualTo(3L);
		assertThat(responses.get(0).locked()).isTrue();
	}

	@Test
	void searchQuestionsAcrossBanksEnforcesCoeScopeAndEscapesWildcards() {
		QuestionBank bank = bank(1L, null);
		Question q = Question.builder()
			.questionId(10L)
			.bank(bank)
			.code("Q_EMAIL")
			.text("Email")
			.type(QuestionType.EMAIL)
			.nps(false)
			.createdBy(1L)
			.updatedBy(1L)
			.build();

		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(questionRepository.searchVisibleQuestions(false, 10L, null, QuestionType.EMAIL, null, "Q!_EMAIL", false))
			.thenReturn(List.of(q));
		when(questionUsageLookup.countFormsUsingQuestions(List.of(10L))).thenReturn(Map.of(10L, 1L));
		when(questionUsageLookup.findLockedQuestionIds(List.of(10L))).thenReturn(Set.of());

		List<QuestionResponse> result = service.searchQuestions(null, QuestionType.EMAIL, null, "Q_EMAIL", false);

		assertThat(result).hasSize(1);
		assertThat(result.get(0).inForms()).isEqualTo(1L);
		assertThat(result.get(0).locked()).isFalse();
	}

	@Test
	void archiveLockedQuestionSucceedsAndBlocksUpdatesUntilRestored() {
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
		when(questionUsageLookup.isQuestionLockedByReleasedWave(10L)).thenReturn(true);
		when(questionUsageLookup.countFormsUsingQuestion(10L)).thenReturn(2L);
		when(questionRepository.save(any(Question.class))).thenAnswer(inv -> inv.getArgument(0));

		QuestionResponse archived = service.archiveQuestion(10L);
		assertThat(archived.archived()).isTrue();
		assertThat(archived.locked()).isTrue();

		assertThatThrownBy(() -> service.updateQuestion(
			10L,
			new QuestionUpdateRequest(null, "Reworded", null, null, null, null)
		)).isInstanceOf(BusinessValidationException.class);

		QuestionResponse restored = service.restoreQuestion(10L);
		assertThat(restored.archived()).isFalse();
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

	@Test
	void updateUnlockedQuestionCanSwitchIncompatibleAndCompatibleTypes() {
		QuestionBank bank = bank(1L, 10L);
		Question scaleQuestion = Question.builder()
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
		when(questionRepository.findByIdWithOptions(10L)).thenReturn(Optional.of(scaleQuestion));
		when(questionUsageLookup.isQuestionLockedByReleasedWave(10L)).thenReturn(false);
		when(questionRepository.save(any(Question.class))).thenAnswer(inv -> inv.getArgument(0));

		QuestionResponse switchedToParagraph = service.updateQuestion(
			10L,
			new QuestionUpdateRequest(null, null, QuestionType.PARAGRAPH, null, null, null)
		);
		assertThat(switchedToParagraph.type()).isEqualTo(QuestionType.PARAGRAPH);
		assertThat(switchedToParagraph.nps()).isFalse();
		assertThat(switchedToParagraph.config()).isNull();

		Question mcqQuestion = Question.builder()
			.questionId(11L)
			.bank(bank)
			.code("Q_PACE")
			.text("Pace?")
			.type(QuestionType.MCQ)
			.createdBy(2L)
			.updatedBy(2L)
			.build();
		mcqQuestion.replaceOptions(
			List.of(
				QuestionOption.builder().label("Slow").optionRole(OptionRole.CHOICE).sortOrder(1).build(),
				QuestionOption.builder().label("Fast").optionRole(OptionRole.CHOICE).sortOrder(2).build()
			)
		);

		when(questionRepository.findByIdWithOptions(11L)).thenReturn(Optional.of(mcqQuestion));

		QuestionResponse switchedToDropdown = service.updateQuestion(
			11L,
			new QuestionUpdateRequest(null, null, QuestionType.DROPDOWN, null, null, null)
		);
		assertThat(switchedToDropdown.type()).isEqualTo(QuestionType.DROPDOWN);
		assertThat(switchedToDropdown.options()).hasSize(2);

		QuestionResponse switchedToEmail = service.updateQuestion(
			11L,
			new QuestionUpdateRequest(null, null, QuestionType.EMAIL, null, null, null)
		);
		assertThat(switchedToEmail.type()).isEqualTo(QuestionType.EMAIL);
		assertThat(switchedToEmail.options()).isEmpty();
	}

	@Test
	void bulkImportJsonAndCsvReturnRowErrorsAndSupportDryRun() {
		QuestionBank bank = bank(1L, 10L);
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(bankRepository.findById(1L)).thenReturn(Optional.of(bank));
		when(questionRepository.findLowercaseCodesByBankId(1L)).thenReturn(List.of("q_existing"));
		when(questionRepository.saveAll(anyList())).thenAnswer(inv -> {
			List<Question> list = inv.getArgument(0);
			for (int i = 0; i < list.size(); i++) {
				list.get(i).setQuestionId(100L + i);
			}
			return list;
		});

		QuestionBulkImportRequest jsonReq = new QuestionBulkImportRequest(
			List.of(
				new QuestionCreateRequest("Q_LIKED", "What did you like?", QuestionType.PARAGRAPH, null, false, null),
				new QuestionCreateRequest("Q_EXISTING", "Duplicate", QuestionType.EMAIL, null, false, null),
				new QuestionCreateRequest("Q_LIKED", "Duplicate in batch", QuestionType.PARAGRAPH, null, false, null),
				new QuestionCreateRequest("Q_BAD_MCQ", "Only one", QuestionType.MCQ, null, false,
					List.of(new QuestionOptionDto(null, "One", null, OptionRole.CHOICE, 1)))
			)
		);

		QuestionBulkImportResponse jsonRes = service.importQuestionsJson(1L, jsonReq, false);
		assertThat(jsonRes.totalRows()).isEqualTo(4);
		assertThat(jsonRes.importedCount()).isEqualTo(1);
		assertThat(jsonRes.failedCount()).isEqualTo(3);
		assertThat(jsonRes.errors()).extracting(QuestionBulkImportResponse.RowError::rowNumber).containsExactly(2, 3, 4);

		String csv = "code,text,type\nQ_CSV_1,Valid question,SHORT_TEXT\n";
		QuestionBulkImportResponse dryRunRes = service.importQuestionsCsv(
			1L,
			new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)),
			true
		);
		assertThat(dryRunRes.dryRun()).isTrue();
		assertThat(dryRunRes.importedCount()).isEqualTo(1);
		assertThat(dryRunRes.importedQuestions()).isEmpty();
		verify(questionRepository, never()).save(any());
	}

	private QuestionBank bank(Long id, Long coeId) {
		return QuestionBank.builder().bankId(id).name("Test Bank").coeId(coeId).createdBy(1L).build();
	}
}
