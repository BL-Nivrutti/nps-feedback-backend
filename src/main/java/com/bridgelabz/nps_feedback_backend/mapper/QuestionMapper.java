package com.bridgelabz.nps_feedback_backend.mapper;

import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Maps {@link Question} entities and DTOs.
 */
@Component
public class QuestionMapper {

	public QuestionResponse toResponse(Question question, long inForms, boolean locked) {
		List<QuestionOptionDto> optionDtos = question.getOptions() == null
			? List.of()
			: question.getOptions().stream().map(this::toOptionDto).toList();

		return new QuestionResponse(
			question.getQuestionId(),
			question.getBank().getBankId(),
			question.getCode(),
			question.getText(),
			question.getType(),
			toScaleConfigDto(question.getConfig()),
			question.isNps(),
			question.isArchived(),
			locked,
			inForms,
			optionDtos,
			question.getCreatedBy(),
			question.getUpdatedBy(),
			question.getCreatedAt(),
			question.getUpdatedAt()
		);
	}

	public QuestionOptionDto toOptionDto(QuestionOption option) {
		return new QuestionOptionDto(
			option.getOptionId(),
			option.getLabel(),
			option.getValue(),
			option.getOptionRole(),
			option.getSortOrder()
		);
	}

	public QuestionOption toOptionEntity(QuestionOptionDto dto) {
		return QuestionOption.builder()
			.label(dto.label().trim())
			.value(dto.value() != null ? dto.value().trim() : null)
			.optionRole(dto.optionRole())
			.sortOrder(dto.sortOrder())
			.build();
	}

	public ScaleConfigDto toScaleConfigDto(QuestionConfig config) {
		if (config == null) {
			return null;
		}
		return new ScaleConfigDto(config.getMin(), config.getMax(), config.getMinLabel(), config.getMaxLabel());
	}

	public QuestionConfig toEntityConfig(ScaleConfigDto dto) {
		if (dto == null) {
			return null;
		}
		return QuestionConfig.builder()
			.min(dto.min())
			.max(dto.max())
			.minLabel(dto.minLabel() != null ? dto.minLabel().trim() : null)
			.maxLabel(dto.maxLabel() != null ? dto.maxLabel().trim() : null)
			.build();
	}
}
