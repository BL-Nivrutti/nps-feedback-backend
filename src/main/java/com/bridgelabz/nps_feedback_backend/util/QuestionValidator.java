package com.bridgelabz.nps_feedback_backend.util;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.ApiErrorResponse.FieldErrorDetail;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Validates and normalizes question payloads according to {@code QB-BE-04} per-type rules.
 */
@Component
public class QuestionValidator {

	private static final Pattern CODE_PATTERN = Pattern.compile(QuestionBankConstants.QUESTION_CODE_PATTERN);

	/**
	 * Assigns sequential {@code sortOrder} (1..N per {@link OptionRole}) when omitted by the caller.
	 */
	public List<QuestionOptionDto> normalizeOptions(List<QuestionOptionDto> options) {
		if (options == null || options.isEmpty()) {
			return List.of();
		}
		Map<OptionRole, Integer> nextOrderByRole = new EnumMap<>(OptionRole.class);
		List<QuestionOptionDto> normalized = new ArrayList<>(options.size());
		for (QuestionOptionDto opt : options) {
			int nextOrder = nextOrderByRole.getOrDefault(opt.optionRole(), 1);
			int assignedOrder = opt.sortOrder() != null ? opt.sortOrder() : nextOrder;
			nextOrderByRole.put(opt.optionRole(), Math.max(nextOrder, assignedOrder) + 1);
			normalized.add(
				new QuestionOptionDto(
					opt.optionId(),
					opt.label().trim(),
					opt.value() != null ? opt.value().trim() : null,
					opt.optionRole(),
					assignedOrder
				)
			);
		}
		return normalized;
	}

	public String normalizeAndValidateCode(String rawCode) {
		if (rawCode == null || rawCode.isBlank()) {
			throw new BusinessValidationException(
				"Question code is required",
				List.of(new FieldErrorDetail("code", "Question code is required"))
			);
		}
		String normalized = rawCode.trim();
		if (!CODE_PATTERN.matcher(normalized).matches()) {
			throw new BusinessValidationException(
				"Invalid question code format",
				List.of(
					new FieldErrorDetail(
						"code",
						"Code must start with an uppercase letter and use only A-Z, 0-9, or _ (2-50 chars, e.g. Q2_RECOMMEND)"
					)
				)
			);
		}
		return normalized;
	}

	public ScaleConfigDto validateAndNormalize(
		QuestionType type,
		ScaleConfigDto config,
		boolean nps,
		List<QuestionOptionDto> options
	) {
		List<FieldErrorDetail> errors = new ArrayList<>();
		List<QuestionOptionDto> safeOptions = normalizeOptions(options);

		if (nps && type != QuestionType.LINEAR_SCALE) {
			errors.add(new FieldErrorDetail("nps", "Only LINEAR_SCALE questions can be marked as NPS"));
		}

		ScaleConfigDto normalizedConfig = null;
		switch (type) {
			case EMAIL, SHORT_TEXT, PARAGRAPH -> validateTextType(config, safeOptions, errors);
			case MCQ, CHECKBOX, DROPDOWN -> validateChoiceType(type, config, safeOptions, errors);
			case LINEAR_SCALE -> normalizedConfig = validateLinearScale(config, nps, safeOptions, errors);
			case GRID -> validateGridType(config, safeOptions, errors);
		}

		if (!errors.isEmpty()) {
			throw new BusinessValidationException("Question validation failed for type " + type, errors);
		}
		return normalizedConfig;
	}

	private void validateTextType(
		ScaleConfigDto config,
		List<QuestionOptionDto> options,
		List<FieldErrorDetail> errors
	) {
		if (!options.isEmpty()) {
			errors.add(new FieldErrorDetail("options", "Text and email questions must not have options"));
		}
		if (config != null) {
			errors.add(new FieldErrorDetail("config", "Text and email questions must not have scale configuration"));
		}
	}

	private void validateChoiceType(
		QuestionType type,
		ScaleConfigDto config,
		List<QuestionOptionDto> options,
		List<FieldErrorDetail> errors
	) {
		if (config != null) {
			errors.add(new FieldErrorDetail("config", type + " questions must not have scale configuration"));
		}
		long choiceCount = options.stream().filter(o -> o.optionRole() == OptionRole.CHOICE).count();
		boolean hasNonChoice = options.stream().anyMatch(o -> o.optionRole() != OptionRole.CHOICE);
		if (hasNonChoice) {
			errors.add(new FieldErrorDetail("options", type + " options must all have optionRole=CHOICE"));
		}
		if (choiceCount < QuestionBankConstants.MIN_CHOICE_OPTIONS) {
			errors.add(
				new FieldErrorDetail(
					"options",
					type + " requires at least " + QuestionBankConstants.MIN_CHOICE_OPTIONS + " CHOICE options"
				)
			);
		}
		validateUniqueLabelsAndOrders(options, errors);
	}

	private ScaleConfigDto validateLinearScale(
		ScaleConfigDto config,
		boolean nps,
		List<QuestionOptionDto> options,
		List<FieldErrorDetail> errors
	) {
		if (!options.isEmpty()) {
			errors.add(new FieldErrorDetail("options", "LINEAR_SCALE questions must not have options"));
		}

		Integer min = config != null && config.min() != null ? config.min() : QuestionBankConstants.DEFAULT_NPS_MIN;
		Integer max = config != null && config.max() != null ? config.max() : QuestionBankConstants.DEFAULT_NPS_MAX;
		String minLabel = config != null && config.minLabel() != null ? config.minLabel().trim() : null;
		String maxLabel = config != null && config.maxLabel() != null ? config.maxLabel().trim() : null;

		if (nps) {
			if (minLabel == null || minLabel.isEmpty()) {
				minLabel = QuestionBankConstants.DEFAULT_NPS_MIN_LABEL;
			}
			if (maxLabel == null || maxLabel.isEmpty()) {
				maxLabel = QuestionBankConstants.DEFAULT_NPS_MAX_LABEL;
			}
		}

		if (min < 0 || max > 10 || min >= max) {
			errors.add(new FieldErrorDetail("config", "Scale bounds must satisfy 0 <= min < max <= 10"));
		}
		if (minLabel == null || minLabel.isEmpty()) {
			errors.add(new FieldErrorDetail("config.minLabel", "Low-end scale label (minLabel) is required"));
		}
		if (maxLabel == null || maxLabel.isEmpty()) {
			errors.add(new FieldErrorDetail("config.maxLabel", "High-end scale label (maxLabel) is required"));
		}
		return new ScaleConfigDto(min, max, minLabel, maxLabel);
	}

	private void validateGridType(
		ScaleConfigDto config,
		List<QuestionOptionDto> options,
		List<FieldErrorDetail> errors
	) {
		if (config != null) {
			errors.add(new FieldErrorDetail("config", "GRID questions must not have scale configuration"));
		}
		long rowCount = options.stream().filter(o -> o.optionRole() == OptionRole.GRID_ROW).count();
		long colCount = options.stream().filter(o -> o.optionRole() == OptionRole.GRID_COLUMN).count();
		boolean hasChoice = options.stream().anyMatch(o -> o.optionRole() == OptionRole.CHOICE);

		if (hasChoice) {
			errors.add(new FieldErrorDetail("options", "GRID options must use GRID_ROW or GRID_COLUMN, not CHOICE"));
		}
		if (rowCount < QuestionBankConstants.MIN_GRID_ROWS) {
			errors.add(
				new FieldErrorDetail(
					"options",
					"GRID requires at least " + QuestionBankConstants.MIN_GRID_ROWS + " GRID_ROW"
				)
			);
		}
		if (colCount < QuestionBankConstants.MIN_GRID_COLUMNS) {
			errors.add(
				new FieldErrorDetail(
					"options",
					"GRID requires at least " + QuestionBankConstants.MIN_GRID_COLUMNS + " GRID_COLUMN options"
				)
			);
		}
		validateUniqueLabelsAndOrders(options, errors);
	}

	private void validateUniqueLabelsAndOrders(List<QuestionOptionDto> options, List<FieldErrorDetail> errors) {
		Set<String> seenLabels = new HashSet<>();
		Set<String> seenOrders = new HashSet<>();
		for (QuestionOptionDto option : options) {
			String labelKey = option.optionRole().name() + ":" + option.label().trim().toLowerCase(Locale.ROOT);
			if (!seenLabels.add(labelKey)) {
				errors.add(
					new FieldErrorDetail(
						"options",
						"Duplicate option label '" + option.label().trim() + "' for role " + option.optionRole()
					)
				);
			}
			String orderKey = option.optionRole().name() + ":" + option.sortOrder();
			if (!seenOrders.add(orderKey)) {
				errors.add(
					new FieldErrorDetail(
						"options",
						"Duplicate sortOrder " + option.sortOrder() + " for role " + option.optionRole()
					)
				);
			}
		}
	}
}
