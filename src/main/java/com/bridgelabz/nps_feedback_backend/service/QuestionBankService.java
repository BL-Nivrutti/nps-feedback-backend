package com.bridgelabz.nps_feedback_backend.service;

import java.util.List;

import com.bridgelabz.nps_feedback_backend.dto.BankCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.BankResponse;
import com.bridgelabz.nps_feedback_backend.dto.BankUpdateRequest;

public interface QuestionBankService {

	List<BankResponse> getBanks(Long coeId, Long semesterId, boolean includeArchived);

	BankResponse getBankById(Long bankId);

	BankResponse createBank(BankCreateRequest request);

	BankResponse updateBank(Long bankId, BankUpdateRequest request);

	BankResponse archiveBank(Long bankId);

	BankResponse restoreBank(Long bankId);
}
