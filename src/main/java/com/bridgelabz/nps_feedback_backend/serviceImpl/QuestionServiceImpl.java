package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionUpdateRequest;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import com.bridgelabz.nps_feedback_backend.exception.DuplicateResourceException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenActionException;
import com.bridgelabz.nps_feedback_backend.exception.QuestionLockedException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.QuestionMapper;
import com.bridgelabz.nps_feedback_backend.repository.QuestionBankRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.security.CurrentUser;
import com.bridgelabz.nps_feedback_backend.security.CurrentUserProvider;
import com.bridgelabz.nps_feedback_backend.service.QuestionService;
import com.bridgelabz.nps_feedback_backend.service.QuestionUsageLookup;
import com.bridgelabz.nps_feedback_backend.util.QuestionValidator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementation of {@link QuestionService} handling question persistence, validation, and scope checks.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionServiceImpl implements QuestionService {

	private final QuestionRepository questionRepository;
	private final QuestionBankRepository bankRepository;
	private final QuestionMapper questionMapper;
	private final QuestionValidator questionValidator;
	private final CurrentUserProvider currentUserProvider;
	private final QuestionUsageLookup questionUsageLookup;

	@Override
	public List<QuestionResponse> getQuestionsByBank(
		Long bankId,
		QuestionType type,
		Boolean nps,
		String search,
		boolean includeArchived
	) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		QuestionBank bank = findBankOrThrow(bankId);
		assertCanViewBank(user, bank);

		String normalizedSearch = search != null && !search.isBlank() ? search.trim() : null;
		List<Question> questions = questionRepository.findByBankFiltered(
			bankId,
			type,
			nps,
			normalizedSearch,
			includeArchived
		);

		List<Long> questionIds = questions.stream().map(Question::getQuestionId).toList();
		Map<Long, Long> inFormsByQuestionId = questionUsageLookup.countFormsUsingQuestions(questionIds);

		return questions.stream()
			.map(q -> questionMapper.toResponse(
				q,
				inFormsByQuestionId.getOrDefault(q.getQuestionId(), 0L),
				questionUsageLookup.isQuestionLockedByReleasedWave(q.getQuestionId())
			))
			.toList();
	}

	@Override
	public QuestionResponse getQuestionById(Long questionId) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		Question question = findQuestionOrThrow(questionId);
		assertCanViewBank(user, question.getBank());

		long inForms = questionUsageLookup.countFormsUsingQuestion(questionId);
		boolean locked = questionUsageLookup.isQuestionLockedByReleasedWave(questionId);
		return questionMapper.toResponse(question, inForms, locked);
	}

	@Override
	@Transactional
	public QuestionResponse createQuestion(Long bankId, QuestionCreateRequest request) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		QuestionBank bank = findBankOrThrow(bankId);
		assertCanManageBank(user, bank);
		if (bank.isArchived()) {
			throw new BusinessValidationException("Cannot add questions to an archived question bank");
		}

		String code = questionValidator.normalizeAndValidateCode(request.code());
		if (questionRepository.existsByBankBankIdAndCodeIgnoreCase(bankId, code)) {
			throw new DuplicateResourceException("Question code '" + code + "' already exists in bank " + bankId);
		}

		String text = request.text().trim();
		boolean isNps = Boolean.TRUE.equals(request.nps());
		ScaleConfigDto validatedConfig = questionValidator.validateAndNormalize(
			request.type(),
			request.config(),
			isNps,
			request.options()
		);

		Question question = Question.builder()
			.bank(bank)
			.code(code)
			.text(text)
			.type(request.type())
			.config(questionMapper.toEntityConfig(validatedConfig))
			.nps(isNps)
			.createdBy(user.userId())
			.updatedBy(user.userId())
			.build();

		if (request.options() != null && !request.options().isEmpty()) {
			List<QuestionOption> optionEntities = request.options().stream()
				.map(questionMapper::toOptionEntity)
				.toList();
			question.replaceOptions(optionEntities);
		}

		Question saved = questionRepository.save(question);
		return questionMapper.toResponse(saved, 0L, false);
	}

	@Override
	@Transactional
	public QuestionResponse updateQuestion(Long questionId, QuestionUpdateRequest request) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		Question question = findQuestionOrThrow(questionId);
		QuestionBank bank = question.getBank();
		assertCanManageBank(user, bank);

		boolean locked = questionUsageLookup.isQuestionLockedByReleasedWave(questionId);
		if (locked) {
			assertNoLockedFieldChanges(question, request);
		}

		String targetCode = question.getCode();
		if (request.code() != null) {
			targetCode = questionValidator.normalizeAndValidateCode(request.code());
			if (!targetCode.equalsIgnoreCase(question.getCode())
				&& questionRepository.existsByBankBankIdAndCodeIgnoreCaseAndQuestionIdNot(
					bank.getBankId(),
					targetCode,
					questionId
				)) {
				throw new DuplicateResourceException(
					"Question code '" + targetCode + "' already exists in bank " + bank.getBankId()
				);
			}
		}

		String targetText = question.getText();
		if (request.text() != null) {
			targetText = request.text().trim();
			if (targetText.isEmpty()) {
				throw new BusinessValidationException("Question text cannot be blank");
			}
		}

		QuestionType targetType = request.type() != null ? request.type() : question.getType();
		boolean targetNps = request.nps() != null ? request.nps() : question.isNps();
		ScaleConfigDto targetConfig = request.config() != null
			? request.config()
			: questionMapper.toScaleConfigDto(question.getConfig());
		List<QuestionOptionDto> targetOptions = request.options() != null
			? request.options()
			: question.getOptions().stream().map(questionMapper::toOptionDto).toList();

		ScaleConfigDto validatedConfig = questionValidator.validateAndNormalize(
			targetType,
			targetConfig,
			targetNps,
			targetOptions
		);

		question.setCode(targetCode);
		question.setText(targetText);
		question.setType(targetType);
		question.setNps(targetNps);
		question.setConfig(questionMapper.toEntityConfig(validatedConfig));
		question.setUpdatedBy(user.userId());

		if (request.options() != null) {
			List<QuestionOption> updatedOptions = request.options().stream()
				.map(questionMapper::toOptionEntity)
				.toList();
			question.replaceOptions(updatedOptions);
		}

		Question saved = questionRepository.save(question);
		long inForms = questionUsageLookup.countFormsUsingQuestion(questionId);
		return questionMapper.toResponse(saved, inForms, locked);
	}

	private void assertNoLockedFieldChanges(Question existing, QuestionUpdateRequest request) {
		if (request.code() != null && !request.code().trim().equalsIgnoreCase(existing.getCode())) {
			throw new QuestionLockedException("Cannot change question code after a wave has been released");
		}
		if (request.type() != null && request.type() != existing.getType()) {
			throw new QuestionLockedException("Cannot change question type after a wave has been released");
		}
		if (request.nps() != null && request.nps() != existing.isNps()) {
			throw new QuestionLockedException("Cannot change NPS flag after a wave has been released");
		}
		if (request.config() != null) {
			ScaleConfigDto currentConfig = questionMapper.toScaleConfigDto(existing.getConfig());
			if (!Objects.equals(request.config(), currentConfig)) {
				throw new QuestionLockedException("Cannot change scale configuration after a wave has been released");
			}
		}
		if (request.options() != null) {
			List<QuestionOptionDto> currentOptions = existing.getOptions().stream()
				.map(questionMapper::toOptionDto)
				.toList();
			if (!optionsMatch(currentOptions, request.options())) {
				throw new QuestionLockedException("Cannot change question options after a wave has been released");
			}
		}
	}

	private boolean optionsMatch(List<QuestionOptionDto> current, List<QuestionOptionDto> incoming) {
		if (current.size() != incoming.size()) {
			return false;
		}
		for (int i = 0; i < current.size(); i++) {
			QuestionOptionDto a = current.get(i);
			QuestionOptionDto b = incoming.get(i);
			if (!Objects.equals(a.label(), b.label() != null ? b.label().trim() : null)
				|| !Objects.equals(a.value(), b.value() != null ? b.value().trim() : null)
				|| a.optionRole() != b.optionRole()
				|| !Objects.equals(a.sortOrder(), b.sortOrder())) {
				return false;
			}
		}
		return true;
	}

	private QuestionBank findBankOrThrow(Long bankId) {
		return bankRepository.findById(bankId)
			.orElseThrow(() -> new ResourceNotFoundException("Question bank not found: " + bankId));
	}

	private Question findQuestionOrThrow(Long questionId) {
		return questionRepository.findByIdWithOptions(questionId)
			.orElseThrow(() -> new ResourceNotFoundException("Question not found: " + questionId));
	}

	private void assertCanViewBank(CurrentUser user, QuestionBank bank) {
		if (bank.getCoeId() != null && !user.canAccessCoe(bank.getCoeId())) {
			throw new ForbiddenActionException("You do not have access to questions in this bank");
		}
	}

	private void assertCanManageBank(CurrentUser user, QuestionBank bank) {
		if (user.isSuperAdmin()) {
			return;
		}
		if (bank.getCoeId() == null) {
			throw new ForbiddenActionException("Only Super Admin can manage questions in a shared bank");
		}
		if (!user.canAccessCoe(bank.getCoeId())) {
			throw new ForbiddenActionException("CoE Admin can only manage questions in their assigned CoE's banks");
		}
	}
}
