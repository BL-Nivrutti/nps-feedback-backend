package com.bridgelabz.nps_feedback_backend.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuestionValidatorTest {

	private final QuestionValidator validator = new QuestionValidator();

	@Test
	void validatesCodePattern() {
		assertThat(validator.normalizeAndValidateCode("  Q2_RECOMMEND ")).isEqualTo("Q2_RECOMMEND");

		assertThatThrownBy(() -> validator.normalizeAndValidateCode("q_lowercase"))
			.isInstanceOf(BusinessValidationException.class);
		assertThatThrownBy(() -> validator.normalizeAndValidateCode("1_START_NUM"))
			.isInstanceOf(BusinessValidationException.class);
		assertThatThrownBy(() -> validator.normalizeAndValidateCode("A"))
			.isInstanceOf(BusinessValidationException.class);
	}

	@Test
	void textAndEmailRejectOptionsAndConfig() {
		assertThat(validator.validateAndNormalize(QuestionType.EMAIL, null, false, List.of())).isNull();
		assertThat(validator.validateAndNormalize(QuestionType.SHORT_TEXT, null, false, List.of())).isNull();
		assertThat(validator.validateAndNormalize(QuestionType.PARAGRAPH, null, false, List.of())).isNull();

		List<QuestionOptionDto> opts = List.of(new QuestionOptionDto(null, "Yes", null, OptionRole.CHOICE, 1));
		assertThatThrownBy(() -> validator.validateAndNormalize(QuestionType.PARAGRAPH, null, false, opts))
			.isInstanceOf(BusinessValidationException.class);
		assertThatThrownBy(() -> validator.validateAndNormalize(QuestionType.EMAIL, new ScaleConfigDto(0, 10, "a", "b"), false, List.of()))
			.isInstanceOf(BusinessValidationException.class);
	}

	@Test
	void choiceTypesRequireAtLeastTwoChoiceOptions() {
		List<QuestionOptionDto> twoChoices = List.of(
			new QuestionOptionDto(null, "Slow", "SLOW", OptionRole.CHOICE, 1),
			new QuestionOptionDto(null, "Fast", "FAST", OptionRole.CHOICE, 2)
		);
		assertThat(validator.validateAndNormalize(QuestionType.MCQ, null, false, twoChoices)).isNull();
		assertThat(validator.validateAndNormalize(QuestionType.CHECKBOX, null, false, twoChoices)).isNull();
		assertThat(validator.validateAndNormalize(QuestionType.DROPDOWN, null, false, twoChoices)).isNull();

		List<QuestionOptionDto> oneChoice = List.of(new QuestionOptionDto(null, "Only", null, OptionRole.CHOICE, 1));
		assertThatThrownBy(() -> validator.validateAndNormalize(QuestionType.MCQ, null, false, oneChoice))
			.isInstanceOf(BusinessValidationException.class);

		List<QuestionOptionDto> gridRoleInMcq = List.of(
			new QuestionOptionDto(null, "Row 1", null, OptionRole.GRID_ROW, 1),
			new QuestionOptionDto(null, "Row 2", null, OptionRole.GRID_ROW, 2)
		);
		assertThatThrownBy(() -> validator.validateAndNormalize(QuestionType.DROPDOWN, null, false, gridRoleInMcq))
			.isInstanceOf(BusinessValidationException.class);
	}

	@Test
	void linearScaleDefaultsForNpsAndValidatesBounds() {
		ScaleConfigDto npsDefaulted = validator.validateAndNormalize(QuestionType.LINEAR_SCALE, null, true, List.of());
		assertThat(npsDefaulted.min()).isZero();
		assertThat(npsDefaulted.max()).isEqualTo(10);
		assertThat(npsDefaulted.minLabel()).isNotBlank();
		assertThat(npsDefaulted.maxLabel()).isNotBlank();

		assertThatThrownBy(() -> validator.validateAndNormalize(
			QuestionType.LINEAR_SCALE,
			new ScaleConfigDto(5, 5, "Low", "High"),
			false,
			List.of()
		)).isInstanceOf(BusinessValidationException.class);

		assertThatThrownBy(() -> validator.validateAndNormalize(
			QuestionType.LINEAR_SCALE,
			new ScaleConfigDto(1, 5, "", "High"),
			false,
			List.of()
		)).isInstanceOf(BusinessValidationException.class);
	}

	@Test
	void gridRequiresAtLeastOneRowAndTwoColumns() {
		List<QuestionOptionDto> validGrid = List.of(
			new QuestionOptionDto(null, "Practice review conducted", null, OptionRole.GRID_ROW, 1),
			new QuestionOptionDto(null, "Yes", "YES", OptionRole.GRID_COLUMN, 1),
			new QuestionOptionDto(null, "No", "NO", OptionRole.GRID_COLUMN, 2)
		);
		assertThat(validator.validateAndNormalize(QuestionType.GRID, null, false, validGrid)).isNull();

		List<QuestionOptionDto> missingSecondCol = List.of(
			new QuestionOptionDto(null, "Row 1", null, OptionRole.GRID_ROW, 1),
			new QuestionOptionDto(null, "Yes", null, OptionRole.GRID_COLUMN, 1)
		);
		assertThatThrownBy(() -> validator.validateAndNormalize(QuestionType.GRID, null, false, missingSecondCol))
			.isInstanceOf(BusinessValidationException.class);
	}

	@Test
	void normalizeOptionsAutoAssignsSortOrderPerRoleWhenOmitted() {
		List<QuestionOptionDto> normalized = validator.normalizeOptions(
			List.of(
				new QuestionOptionDto(null, "Row A", null, OptionRole.GRID_ROW, null),
				new QuestionOptionDto(null, "Row B", null, OptionRole.GRID_ROW, null),
				new QuestionOptionDto(null, "Yes", "YES", OptionRole.GRID_COLUMN, null),
				new QuestionOptionDto(null, "No", "NO", OptionRole.GRID_COLUMN, null)
			)
		);

		assertThat(normalized).extracting(QuestionOptionDto::sortOrder).containsExactly(1, 2, 1, 2);
	}
}
