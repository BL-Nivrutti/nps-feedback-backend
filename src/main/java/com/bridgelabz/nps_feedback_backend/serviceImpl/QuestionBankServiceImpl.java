package com.bridgelabz.nps_feedback_backend.serviceImpl;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bridgelabz.nps_feedback_backend.dto.BankCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.BankResponse;
import com.bridgelabz.nps_feedback_backend.dto.BankUpdateRequest;
import com.bridgelabz.nps_feedback_backend.entity.DefaultQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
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
import com.bridgelabz.nps_feedback_backend.service.QuestionBankService;
import com.bridgelabz.nps_feedback_backend.service.QuestionUsageLookup;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionBankServiceImpl implements QuestionBankService {

	private final QuestionBankRepository bankRepository;
	private final QuestionRepository questionRepository;
	private final DefaultQuestionRepository defaultQuestionRepository;
	private final QuestionBankMapper bankMapper;
	private final CurrentUserProvider currentUserProvider;
	private final QuestionUsageLookup questionUsageLookup;

	@Override
	public List<BankResponse> getBanks(Long coeId, Long semesterId, boolean includeArchived) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		assertCanUseQuestionBanks(user);
		List<QuestionBank> banks;

		if (user.isSurveyAdmin()) {
			banks = bankRepository.findAllFiltered(coeId, semesterId, includeArchived);
		} else if (coeId != null) {
			if (!user.canAccessCoe(coeId)) {
				throw new ForbiddenActionException("CoE Admin cannot access banks belonging to another CoE");
			}
			banks = bankRepository.findAllFiltered(coeId, semesterId, includeArchived);
		} else {
			banks = bankRepository.findVisibleForCoe(user.coeId(), semesterId, includeArchived);
		}

		Map<Long, Long> countsByBankId = loadQuestionCounts(banks);
		Map<Long, Long> surveyCountsByBankId = banks.isEmpty()
				? Collections.emptyMap()
				: questionUsageLookup.countSurveysUsingBanks(banks.stream().map(QuestionBank::getBankId).toList());
		return banks.stream()
				.map(bank -> bankMapper.toResponse(
						bank,
						countsByBankId.getOrDefault(bank.getBankId(), 0L),
						surveyCountsByBankId.getOrDefault(bank.getBankId(), 0L)))
				.toList();
	}

	@Override
	public BankResponse getBankById(Long bankId) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		QuestionBank bank = findBankOrThrow(bankId);
		assertCanView(user, bank);
		long count = questionRepository.countByBankBankIdAndArchivedFalse(bankId);
		long usedInSurveys = questionUsageLookup.countSurveysUsingBank(bankId);
		return bankMapper.toResponse(bank, count, usedInSurveys);
	}

	@Override
	@Transactional
	public BankResponse createBank(BankCreateRequest request) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		assertCanManageScope(user, request.coeId());

		String trimmedName = request.name().trim();
		ensureUniqueBankName(trimmedName, request.coeId(), request.semesterId(), null);

		QuestionBank bank = QuestionBank.builder()
				.name(trimmedName)
				.coeId(request.coeId())
				.semesterId(request.semesterId())
				.createdBy(user.userId())
				.updatedBy(user.userId())
				.build();

		QuestionBank saved = bankRepository.save(bank);
		long seededCount = seedDefaultQuestions(saved, user.userId());
		return bankMapper.toResponse(saved, seededCount, 0L);
	}

	@Override
	@Transactional
	public BankResponse updateBank(Long bankId, BankUpdateRequest request) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		QuestionBank bank = findBankOrThrow(bankId);
		assertCanManageScope(user, bank.getCoeId());

		if (bank.isArchived()) {
			throw new BusinessValidationException("Cannot update an archived question bank; restore it first");
		}

		String targetName = bank.getName();
		if (request.name() != null) {
			targetName = request.name().trim();
			if (targetName.isEmpty()) {
				throw new BusinessValidationException("Bank name cannot be blank");
			}
		}

		Long targetSemesterId = request.semesterId() != null ? request.semesterId() : bank.getSemesterId();
		boolean nameOrSemesterChanged = !targetName.equalsIgnoreCase(bank.getName())
				|| !Objects.equals(targetSemesterId, bank.getSemesterId());

		if (nameOrSemesterChanged) {
			ensureUniqueBankName(targetName, bank.getCoeId(), targetSemesterId, bank.getBankId());
		}

		bank.setName(targetName);
		bank.setSemesterId(targetSemesterId);
		bank.setUpdatedBy(user.userId());

		QuestionBank saved = bankRepository.save(bank);
		long count = questionRepository.countByBankBankIdAndArchivedFalse(bankId);
		long usedInSurveys = questionUsageLookup.countSurveysUsingBank(bankId);
		return bankMapper.toResponse(saved, count, usedInSurveys);
	}

	@Override
	@Transactional
	public BankResponse archiveBank(Long bankId) {
		return setBankArchived(bankId, true);
	}

	@Override
	@Transactional
	public BankResponse restoreBank(Long bankId) {
		return setBankArchived(bankId, false);
	}

	private BankResponse setBankArchived(Long bankId, boolean archived) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		QuestionBank bank = findBankOrThrow(bankId);
		assertCanManageScope(user, bank.getCoeId());

		if (bank.isArchived() != archived) {
			bank.setArchived(archived);
			bank.setUpdatedBy(user.userId());
			bank = bankRepository.save(bank);
		}
		long count = questionRepository.countByBankBankIdAndArchivedFalse(bankId);
		long usedInSurveys = questionUsageLookup.countSurveysUsingBank(bankId);
		return bankMapper.toResponse(bank, count, usedInSurveys);
	}

	private QuestionBank findBankOrThrow(Long bankId) {
		return bankRepository.findById(bankId)
				.orElseThrow(() -> new ResourceNotFoundException("Question bank not found: " + bankId));
	}

	private void assertCanUseQuestionBanks(CurrentUser user) {
		if (!user.canAccessQuestionBanks()) {
			throw new ForbiddenActionException("Super Admin does not have access to question banks");
		}
	}

	private void assertCanView(CurrentUser user, QuestionBank bank) {
		assertCanUseQuestionBanks(user);
		// Shared banks (coeId == null) are visible to SURVEY_ADMIN and COE_ADMIN; CoE banks require
		// matching CoE or SURVEY_ADMIN.
		if (bank.getCoeId() != null && !user.canAccessCoe(bank.getCoeId())) {
			throw new ForbiddenActionException("You do not have access to this question bank");
		}
	}

	private void assertCanManageScope(CurrentUser user, Long targetCoeId) {
		assertCanUseQuestionBanks(user);
		if (user.isSurveyAdmin()) {
			return;
		}
		if (targetCoeId == null) {
			throw new ForbiddenActionException("Only Survey Admin can create or modify shared question banks");
		}
		if (!user.canAccessCoe(targetCoeId)) {
			throw new ForbiddenActionException("CoE Admin can only manage question banks within their assigned CoE");
		}
	}

	private void ensureUniqueBankName(String name, Long coeId, Long semesterId, Long excludeBankId) {
		if (bankRepository.existsDuplicateInScope(name, coeId, semesterId, excludeBankId)) {
			throw new DuplicateResourceException(
					"A question bank with name '" + name + "' already exists in this scope");
		}
	}

	private long seedDefaultQuestions(QuestionBank bank, Long userId) {
		List<DefaultQuestion> templates = defaultQuestionRepository.findAllActiveWithOptions();
		if (templates == null || templates.isEmpty()) {
			return 0L;
		}
		List<Question> starterQuestions = templates.stream()
				.map(template -> copyTemplateToBankQuestion(template, bank, userId))
				.toList();
		questionRepository.saveAll(starterQuestions);
		return starterQuestions.size();
	}

	private Question copyTemplateToBankQuestion(DefaultQuestion template, QuestionBank bank, Long userId) {
		Question question = Question.builder()
				.bank(bank)
				.code(template.getCode())
				.text(template.getText())
				.type(template.getType())
				.config(copyConfig(template.getConfig()))
				.nps(template.isNps())
				.archived(false)
				.createdBy(userId)
				.updatedBy(userId)
				.build();

		if (template.getOptions() != null && !template.getOptions().isEmpty()) {
			List<QuestionOption> copiedOptions = template.getOptions().stream()
					.map(opt -> QuestionOption.builder()
							.label(opt.getLabel())
							.value(opt.getValue())
							.optionRole(opt.getOptionRole())
							.sortOrder(opt.getSortOrder())
							.build())
					.toList();
			question.replaceOptions(copiedOptions);
		}
		return question;
	}

	private QuestionConfig copyConfig(QuestionConfig source) {
		if (source == null) {
			return null;
		}
		return QuestionConfig.builder()
				.min(source.getMin())
				.max(source.getMax())
				.minLabel(source.getMinLabel())
				.maxLabel(source.getMaxLabel())
				.build();
	}

	private Map<Long, Long> loadQuestionCounts(List<QuestionBank> banks) {
		if (banks.isEmpty()) {
			return Collections.emptyMap();
		}
		List<Long> bankIds = banks.stream().map(QuestionBank::getBankId).toList();
		Map<Long, Long> counts = new HashMap<>();
		for (Object[] row : questionRepository.countActiveByBankIds(bankIds)) {
			counts.put((Long) row[0], (Long) row[1]);
		}
		return counts;
	}
}
