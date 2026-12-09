package com.bridgelabz.nps_feedback_backend.serviceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bridgelabz.nps_feedback_backend.dto.BankCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.BankResponse;
import com.bridgelabz.nps_feedback_backend.dto.BankUpdateRequest;
import com.bridgelabz.nps_feedback_backend.entity.DefaultQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.enums.UserRole;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import com.bridgelabz.nps_feedback_backend.exception.DuplicateResourceException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenActionException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.QuestionBankMapper;
import com.bridgelabz.nps_feedback_backend.repository.DefaultQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionBankRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.security.CurrentUser;
import com.bridgelabz.nps_feedback_backend.security.CurrentUserProvider;
import com.bridgelabz.nps_feedback_backend.service.QuestionUsageLookup;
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
class QuestionBankServiceImplTest {

	@Mock
	private QuestionBankRepository bankRepository;

	@Mock
	private QuestionRepository questionRepository;

	@Mock
	private DefaultQuestionRepository defaultQuestionRepository;

	@Mock
	private CurrentUserProvider currentUserProvider;

	@Mock
	private QuestionUsageLookup questionUsageLookup;

	private QuestionBankServiceImpl service;

	private static final CurrentUser SUPER_ADMIN =
		new CurrentUser(1L, UserRole.SUPER_ADMIN, null, "super@nps.test");
	private static final CurrentUser COE_10_ADMIN =
		new CurrentUser(2L, UserRole.COE_ADMIN, 10L, "coe10@nps.test");

	@BeforeEach
	void setUp() {
		service = new QuestionBankServiceImpl(
			bankRepository,
			questionRepository,
			defaultQuestionRepository,
			new QuestionBankMapper(),
			currentUserProvider,
			questionUsageLookup
		);
	}

	@Test
	void getBanksReturnsAllBanksWithBatchCountsForSuperAdmin() {
		when(currentUserProvider.getCurrentUser()).thenReturn(SUPER_ADMIN);
		QuestionBank b1 = bank(1L, "Shared Sem 3", null, 3L);
		QuestionBank b2 = bank(2L, "PCCOE Bank", 10L, null);
		when(bankRepository.findAllFiltered(null, null, false)).thenReturn(List.of(b1, b2));
		when(questionRepository.countActiveByBankIds(List.of(1L, 2L)))
			.thenReturn(List.<Object[]>of(new Object[] { 1L, 8L }, new Object[] { 2L, 3L }));
		when(questionUsageLookup.countSurveysUsingBanks(List.of(1L, 2L)))
			.thenReturn(Map.of(1L, 2L, 2L, 1L));

		List<BankResponse> result = service.getBanks(null, null, false);

		assertThat(result).hasSize(2);
		assertThat(result.get(0).questionCount()).isEqualTo(8L);
		assertThat(result.get(0).usedInSurveys()).isEqualTo(2L);
		assertThat(result.get(1).questionCount()).isEqualTo(3L);
		assertThat(result.get(1).usedInSurveys()).isEqualTo(1L);
	}

	@Test
	void getBanksForCoeAdminWithoutFilterReturnsSharedPlusOwnCoe() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		QuestionBank shared = bank(1L, "Shared Sem 3", null, 3L);
		QuestionBank own = bank(2L, "PCCOE Bank", 10L, null);
		when(bankRepository.findVisibleForCoe(10L, null, false)).thenReturn(List.of(shared, own));
		when(questionRepository.countActiveByBankIds(List.of(1L, 2L))).thenReturn(List.of());

		List<BankResponse> result = service.getBanks(null, null, false);

		assertThat(result).hasSize(2);
		verify(bankRepository).findVisibleForCoe(10L, null, false);
	}

	@Test
	void getBanksForCoeAdminRejectsCrossCoeFilter() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);

		assertThatThrownBy(() -> service.getBanks(20L, null, false))
			.isInstanceOf(ForbiddenActionException.class);
	}

	@Test
	void getBankByIdRejectsOtherCoeForCoeAdmin() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(bankRepository.findById(5L)).thenReturn(Optional.of(bank(5L, "Other CoE", 20L, null)));

		assertThatThrownBy(() -> service.getBankById(5L))
			.isInstanceOf(ForbiddenActionException.class);
	}

	@Test
	void createSharedBankBySuperAdminSucceedsAndSeedsDefaultQuestionsFromDb() {
		when(currentUserProvider.getCurrentUser()).thenReturn(SUPER_ADMIN);
		when(bankRepository.existsDuplicateInScope("Semester 3 Common", null, 3L, null)).thenReturn(false);
		when(bankRepository.save(any(QuestionBank.class))).thenAnswer(inv -> {
			QuestionBank saved = inv.getArgument(0);
			saved.setBankId(100L);
			return saved;
		});
		List<DefaultQuestion> defaults = List.of(
			DefaultQuestion.builder()
				.code("Q_EMAIL")
				.text("Email")
				.type(QuestionType.EMAIL)
				.nps(false)
				.active(true)
				.sortOrder(1)
				.build(),
			DefaultQuestion.builder()
				.code("Q_RECOMMEND")
				.text("How likely are you to recommend the STEP session to a fellow student?")
				.type(QuestionType.LINEAR_SCALE)
				.config(new QuestionConfig(0, 10, "Definitely will not", "Definitely will"))
				.nps(true)
				.active(true)
				.sortOrder(2)
				.build()
		);
		when(defaultQuestionRepository.findAllActiveWithOptions()).thenReturn(defaults);

		BankResponse response = service.createBank(new BankCreateRequest("  Semester 3 Common  ", null, 3L));

		assertThat(response.bankId()).isEqualTo(100L);
		assertThat(response.name()).isEqualTo("Semester 3 Common");
		assertThat(response.createdBy()).isEqualTo(1L);
		assertThat(response.questionCount()).isEqualTo(2L);
		verify(questionRepository).saveAll(anyList());
	}

	@Test
	void createSharedBankByCoeAdminThrowsForbidden() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);

		assertThatThrownBy(() -> service.createBank(new BankCreateRequest("Shared", null, 3L)))
			.isInstanceOf(ForbiddenActionException.class);
		verify(bankRepository, never()).save(any());
	}

	@Test
	void createBankForOtherCoeByCoeAdminThrowsForbidden() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);

		assertThatThrownBy(() -> service.createBank(new BankCreateRequest("Other", 20L, null)))
			.isInstanceOf(ForbiddenActionException.class);
		verify(bankRepository, never()).save(any());
	}

	@Test
	void createDuplicateBankThrowsConflict() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(bankRepository.existsDuplicateInScope("PCCOE Bank", 10L, null, null)).thenReturn(true);

		assertThatThrownBy(() -> service.createBank(new BankCreateRequest("PCCOE Bank", 10L, null)))
			.isInstanceOf(DuplicateResourceException.class);
	}

	@Test
	void updateSharedBankByCoeAdminThrowsForbidden() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		when(bankRepository.findById(1L)).thenReturn(Optional.of(bank(1L, "Shared", null, 3L)));

		assertThatThrownBy(() -> service.updateBank(1L, new BankUpdateRequest("Edited", null)))
			.isInstanceOf(ForbiddenActionException.class);
	}

	@Test
	void updateBankRejectsBlankNameAndMissingId() {
		when(currentUserProvider.getCurrentUser()).thenReturn(SUPER_ADMIN);
		when(bankRepository.findById(99L)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.updateBank(99L, new BankUpdateRequest("X", null)))
			.isInstanceOf(ResourceNotFoundException.class);

		when(bankRepository.findById(1L)).thenReturn(Optional.of(bank(1L, "Shared", null, 3L)));
		assertThatThrownBy(() -> service.updateBank(1L, new BankUpdateRequest("   ", null)))
			.isInstanceOf(BusinessValidationException.class);
	}

	@Test
	void archiveAndRestoreBankWorkAndBlockArchivedUpdates() {
		when(currentUserProvider.getCurrentUser()).thenReturn(COE_10_ADMIN);
		QuestionBank bank = bank(2L, "PCCOE Bank", 10L, 3L);
		when(bankRepository.findById(2L)).thenReturn(Optional.of(bank));
		when(bankRepository.save(any(QuestionBank.class))).thenAnswer(inv -> inv.getArgument(0));
		when(questionRepository.countByBankBankIdAndArchivedFalse(2L)).thenReturn(3L);

		BankResponse archived = service.archiveBank(2L);
		assertThat(archived.archived()).isTrue();

		assertThatThrownBy(() -> service.updateBank(2L, new BankUpdateRequest("Rename", null)))
			.isInstanceOf(BusinessValidationException.class);

		BankResponse restored = service.restoreBank(2L);
		assertThat(restored.archived()).isFalse();
	}

	private QuestionBank bank(Long id, String name, Long coeId, Long semesterId) {
		Instant now = Instant.now();
		return QuestionBank.builder()
			.bankId(id)
			.name(name)
			.coeId(coeId)
			.semesterId(semesterId)
			.createdBy(1L)
			.updatedBy(1L)
			.createdAt(now)
			.updatedAt(now)
			.build();
	}
}
