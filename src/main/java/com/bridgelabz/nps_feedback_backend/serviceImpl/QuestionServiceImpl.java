package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportResponse.RowError;
import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionUpdateRequest;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.ApiErrorResponse.FieldErrorDetail;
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
import com.bridgelabz.nps_feedback_backend.util.QuestionCsvParser;
import com.bridgelabz.nps_feedback_backend.util.QuestionCsvParser.ParsedCsvRow;
import com.bridgelabz.nps_feedback_backend.util.QuestionValidator;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionServiceImpl implements QuestionService {

	private final QuestionRepository questionRepository;
	private final QuestionBankRepository bankRepository;
	private final QuestionMapper questionMapper;
	private final QuestionValidator questionValidator;
	private final QuestionCsvParser questionCsvParser;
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

		List<Question> questions = questionRepository.findByBankFiltered(
			bankId,
			type,
			nps,
			normalizeLikeSearch(search),
			includeArchived
		);
		return mapQuestionResponses(questions);
	}

	@Override
	public List<QuestionResponse> searchQuestions(
		Long bankId,
		QuestionType type,
		Boolean nps,
		String search,
		boolean includeArchived
	) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		assertCanUseQuestionBanks(user);
		if (bankId != null) {
			QuestionBank bank = findBankOrThrow(bankId);
			assertCanViewBank(user, bank);
		}

		List<Question> questions = questionRepository.searchVisibleQuestions(
			user.isSurveyAdmin(),
			user.coeId(),
			bankId,
			type,
			nps,
			normalizeLikeSearch(search),
			includeArchived
		);
		return mapQuestionResponses(questions);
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
		List<QuestionOptionDto> normalizedOptions = questionValidator.normalizeOptions(request.options());
		ScaleConfigDto validatedConfig = questionValidator.validateAndNormalize(
			request.type(),
			request.config(),
			isNps,
			normalizedOptions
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

		if (!normalizedOptions.isEmpty()) {
			List<QuestionOption> optionEntities = normalizedOptions.stream()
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

		if (question.isArchived()) {
			throw new BusinessValidationException("Cannot update an archived question; restore it first");
		}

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

		QuestionType existingType = question.getType();
		QuestionType targetType = request.type() != null ? request.type() : existingType;
		boolean typeChanged = targetType != existingType;

		// When switching to an incompatible type without explicit config/options, drop stale fields from the old type.
		boolean targetNps = request.nps() != null
			? request.nps()
			: (typeChanged && targetType != QuestionType.LINEAR_SCALE ? false : question.isNps());

		ScaleConfigDto targetConfig;
		if (request.config() != null) {
			targetConfig = request.config();
		} else if (typeChanged && targetType != QuestionType.LINEAR_SCALE) {
			targetConfig = null;
		} else {
			targetConfig = questionMapper.toScaleConfigDto(question.getConfig());
		}

		boolean replaceOptions = request.options() != null
			|| (typeChanged && !sharesOptionSchema(existingType, targetType));

		List<QuestionOptionDto> targetOptions;
		if (request.options() != null) {
			targetOptions = questionValidator.normalizeOptions(request.options());
		} else if (typeChanged && !sharesOptionSchema(existingType, targetType)) {
			targetOptions = List.of();
		} else {
			targetOptions = question.getOptions().stream().map(questionMapper::toOptionDto).toList();
		}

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

		if (replaceOptions) {
			List<QuestionOption> updatedOptions = targetOptions.stream()
				.map(questionMapper::toOptionEntity)
				.toList();
			question.replaceOptions(updatedOptions);
		}

		Question saved = questionRepository.save(question);
		long inForms = questionUsageLookup.countFormsUsingQuestion(questionId);
		return questionMapper.toResponse(saved, inForms, locked);
	}

	@Override
	@Transactional
	public QuestionResponse archiveQuestion(Long questionId) {
		return setQuestionArchived(questionId, true);
	}

	@Override
	@Transactional
	public QuestionResponse restoreQuestion(Long questionId) {
		return setQuestionArchived(questionId, false);
	}

	@Override
	@Transactional
	public QuestionBulkImportResponse importQuestionsJson(
		Long bankId,
		QuestionBulkImportRequest request,
		boolean dryRun
	) {
		List<QuestionCreateRequest> items = request.questions();
		if (items.size() > QuestionCsvParser.MAX_CSV_ROWS) {
			throw new BusinessValidationException(
				"Bulk import exceeds maximum allowed rows (" + QuestionCsvParser.MAX_CSV_ROWS + ")"
			);
		}
		List<ParsedCsvRow> candidates = new ArrayList<>(items.size());
		for (int i = 0; i < items.size(); i++) {
			QuestionCreateRequest item = items.get(i);
			candidates.add(new ParsedCsvRow(i + 1, item != null ? item.code() : null, item, null));
		}
		return processImportRows(bankId, candidates, dryRun);
	}

	@Override
	@Transactional
	public QuestionBulkImportResponse importQuestionsCsv(Long bankId, InputStream csvStream, boolean dryRun) {
		// Authorize and verify bank before parsing potentially large CSV payloads.
		CurrentUser user = currentUserProvider.getCurrentUser();
		QuestionBank bank = findBankOrThrow(bankId);
		assertCanManageBank(user, bank);
		if (bank.isArchived()) {
			throw new BusinessValidationException("Cannot import questions into an archived question bank");
		}
		List<ParsedCsvRow> parsedRows = questionCsvParser.parse(csvStream);
		return processImportRowsWithContext(user, bank, parsedRows, dryRun);
	}

	private QuestionBulkImportResponse processImportRows(
		Long bankId,
		List<ParsedCsvRow> candidates,
		boolean dryRun
	) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		QuestionBank bank = findBankOrThrow(bankId);
		assertCanManageBank(user, bank);
		if (bank.isArchived()) {
			throw new BusinessValidationException("Cannot import questions into an archived question bank");
		}
		return processImportRowsWithContext(user, bank, candidates, dryRun);
	}

	private QuestionBulkImportResponse processImportRowsWithContext(
		CurrentUser user,
		QuestionBank bank,
		List<ParsedCsvRow> candidates,
		boolean dryRun
	) {
		Set<String> existingCodes = new HashSet<>(questionRepository.findLowercaseCodesByBankId(bank.getBankId()));
		List<Question> validEntities = new ArrayList<>();
		List<RowError> errors = new ArrayList<>();

		for (ParsedCsvRow row : candidates) {
			if (row.parseError() != null) {
				errors.add(new RowError(row.rowNumber(), row.rawCode(), row.parseError(), List.of()));
				continue;
			}
			try {
				Question entity = buildValidatedQuestionEntity(row.request(), bank, user, existingCodes);
				validEntities.add(entity);
				existingCodes.add(entity.getCode().toLowerCase(Locale.ROOT));
			} catch (BusinessValidationException ex) {
				errors.add(new RowError(row.rowNumber(), row.rawCode(), ex.getMessage(), ex.getFieldErrors()));
			}
		}

		List<QuestionResponse> savedResponses = List.of();
		int importedCount = validEntities.size();
		if (!dryRun && !validEntities.isEmpty()) {
			List<Question> saved = questionRepository.saveAll(validEntities);
			savedResponses = saved.stream()
				.map(q -> questionMapper.toResponse(q, 0L, false))
				.toList();
		}

		return new QuestionBulkImportResponse(
			bank.getBankId(),
			dryRun,
			candidates.size(),
			importedCount,
			errors.size(),
			savedResponses,
			errors
		);
	}

	private Question buildValidatedQuestionEntity(
		QuestionCreateRequest item,
		QuestionBank bank,
		CurrentUser user,
		Set<String> existingCodes
	) {
		if (item == null) {
			throw new BusinessValidationException("Question row cannot be null");
		}
		String code = questionValidator.normalizeAndValidateCode(item.code());
		if (existingCodes.contains(code.toLowerCase(Locale.ROOT))) {
			throw new BusinessValidationException(
				"Duplicate question code '" + code + "' in bank or import file",
				List.of(new FieldErrorDetail("code", "Question code '" + code + "' already exists"))
			);
		}
		if (item.text() == null || item.text().isBlank()) {
			throw new BusinessValidationException(
				"Question text is required",
				List.of(new FieldErrorDetail("text", "Question text is required"))
			);
		}
		if (item.type() == null) {
			throw new BusinessValidationException(
				"Question type is required",
				List.of(new FieldErrorDetail("type", "Question type is required"))
			);
		}

		boolean isNps = Boolean.TRUE.equals(item.nps());
		List<QuestionOptionDto> normalizedOptions = questionValidator.normalizeOptions(item.options());
		ScaleConfigDto validatedConfig = questionValidator.validateAndNormalize(
			item.type(),
			item.config(),
			isNps,
			normalizedOptions
		);

		Question question = Question.builder()
			.bank(bank)
			.code(code)
			.text(item.text().trim())
			.type(item.type())
			.config(questionMapper.toEntityConfig(validatedConfig))
			.nps(isNps)
			.createdBy(user.userId())
			.updatedBy(user.userId())
			.build();

		if (!normalizedOptions.isEmpty()) {
			question.replaceOptions(normalizedOptions.stream().map(questionMapper::toOptionEntity).toList());
		}
		return question;
	}

	private QuestionResponse setQuestionArchived(Long questionId, boolean archived) {
		CurrentUser user = currentUserProvider.getCurrentUser();
		Question question = findQuestionOrThrow(questionId);
		assertCanManageBank(user, question.getBank());

		if (question.isArchived() != archived) {
			question.setArchived(archived);
			question.setUpdatedBy(user.userId());
			question = questionRepository.save(question);
		}
		long inForms = questionUsageLookup.countFormsUsingQuestion(questionId);
		boolean locked = questionUsageLookup.isQuestionLockedByReleasedWave(questionId);
		return questionMapper.toResponse(question, inForms, locked);
	}

	private List<QuestionResponse> mapQuestionResponses(List<Question> questions) {
		if (questions.isEmpty()) {
			return List.of();
		}
		List<Long> questionIds = questions.stream().map(Question::getQuestionId).toList();
		Map<Long, Long> inFormsByQuestionId = questionUsageLookup.countFormsUsingQuestions(questionIds);
		Set<Long> lockedQuestionIds = questionUsageLookup.findLockedQuestionIds(questionIds);

		return questions.stream()
			.map(q -> questionMapper.toResponse(
				q,
				inFormsByQuestionId.getOrDefault(q.getQuestionId(), 0L),
				lockedQuestionIds.contains(q.getQuestionId())
			))
			.toList();
	}

	private String normalizeLikeSearch(String rawSearch) {
		if (rawSearch == null || rawSearch.isBlank()) {
			return null;
		}
		return rawSearch.trim()
			.replace("!", "!!")
			.replace("%", "!%")
			.replace("_", "!_");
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
			ScaleConfigDto normalizedIncoming = normalizeScaleConfig(request.config());
			if (!Objects.equals(normalizedIncoming, currentConfig)) {
				throw new QuestionLockedException("Cannot change scale configuration after a wave has been released");
			}
		}
		if (request.options() != null) {
			List<QuestionOptionDto> currentOptions = existing.getOptions().stream()
				.map(questionMapper::toOptionDto)
				.toList();
			List<QuestionOptionDto> normalizedIncoming = questionValidator.normalizeOptions(request.options());
			if (!optionsMatch(currentOptions, normalizedIncoming)) {
				throw new QuestionLockedException("Cannot change question options after a wave has been released");
			}
		}
	}

	private boolean sharesOptionSchema(QuestionType from, QuestionType to) {
		return isChoiceType(from) && isChoiceType(to);
	}

	private boolean isChoiceType(QuestionType type) {
		return type == QuestionType.MCQ || type == QuestionType.CHECKBOX || type == QuestionType.DROPDOWN;
	}

	private ScaleConfigDto normalizeScaleConfig(ScaleConfigDto cfg) {
		return new ScaleConfigDto(
			cfg.min(),
			cfg.max(),
			cfg.minLabel() != null ? cfg.minLabel().trim() : null,
			cfg.maxLabel() != null ? cfg.maxLabel().trim() : null
		);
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

	private void assertCanUseQuestionBanks(CurrentUser user) {
		if (!user.canAccessQuestionBanks()) {
			throw new ForbiddenActionException("Super Admin does not have access to question banks");
		}
	}

	private void assertCanViewBank(CurrentUser user, QuestionBank bank) {
		assertCanUseQuestionBanks(user);
		if (bank.getCoeId() != null && !user.canAccessCoe(bank.getCoeId())) {
			throw new ForbiddenActionException("You do not have access to questions in this bank");
		}
	}

	private void assertCanManageBank(CurrentUser user, QuestionBank bank) {
		assertCanUseQuestionBanks(user);
		if (user.isSurveyAdmin()) {
			return;
		}
		if (bank.getCoeId() == null) {
			throw new ForbiddenActionException("Only Survey Admin can manage questions in a shared bank");
		}
		if (!user.canAccessCoe(bank.getCoeId())) {
			throw new ForbiddenActionException("CoE Admin can only manage questions in their assigned CoE's banks");
		}
	}
}
