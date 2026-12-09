package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.BankCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.BankResponse;
import com.bridgelabz.nps_feedback_backend.dto.BankUpdateRequest;
import java.util.List;

/**
 * Business operations for managing {@code question_bank} records.
 */
public interface QuestionBankService {

	List<BankResponse> getBanks(Long coeId, Long semesterId, boolean includeArchived);

	BankResponse getBankById(Long bankId);

	BankResponse createBank(BankCreateRequest request);

	BankResponse updateBank(Long bankId, BankUpdateRequest request);

	BankResponse archiveBank(Long bankId);

	BankResponse restoreBank(Long bankId);
}
