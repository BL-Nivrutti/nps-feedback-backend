package com.bridgelabz.nps_feedback_backend.mapper;

import com.bridgelabz.nps_feedback_backend.dto.BankResponse;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import org.springframework.stereotype.Component;

/**
 * Maps {@link QuestionBank} entities to API response DTOs.
 */
@Component
public class QuestionBankMapper {

	public BankResponse toResponse(QuestionBank bank, long questionCount) {
		return new BankResponse(
			bank.getBankId(),
			bank.getName(),
			bank.getCoeId(),
			bank.getSemesterId(),
			bank.getCreatedBy(),
			bank.getUpdatedBy(),
			bank.isArchived(),
			questionCount,
			bank.getCreatedAt(),
			bank.getUpdatedAt()
		);
	}
}
