package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import com.bridgelabz.nps_feedback_backend.dto.BankCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.BankResponse;
import com.bridgelabz.nps_feedback_backend.dto.BankUpdateRequest;
import com.bridgelabz.nps_feedback_backend.service.QuestionBankService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST endpoints for Question Bank management ({@code QB-BE-02}).
 */
@RestController
@RequestMapping(QuestionBankConstants.BANKS_BASE_PATH)
@RequiredArgsConstructor
@Tag(name = "Question Banks", description = "Create, list, and update shared or CoE-scoped question banks")
public class QuestionBankController {

	private final QuestionBankService bankService;

	@GetMapping
	@Operation(
		summary = "List visible question banks",
		description = "Super Admin sees all banks; CoE Admin sees shared banks (coeId=null) plus their own CoE banks."
	)
	public ResponseEntity<List<BankResponse>> getBanks(
		@Parameter(description = "Optional CoE ID filter") @RequestParam(required = false) Long coeId,
		@Parameter(description = "Optional semester ID filter") @RequestParam(required = false) Long semesterId,
		@Parameter(description = "Include archived banks (default false)")
		@RequestParam(defaultValue = "false") boolean includeArchived
	) {
		return ResponseEntity.ok(bankService.getBanks(coeId, semesterId, includeArchived));
	}

	@GetMapping("/{bankId}")
	@Operation(summary = "Get a question bank by ID")
	public ResponseEntity<BankResponse> getBankById(@PathVariable Long bankId) {
		return ResponseEntity.ok(bankService.getBankById(bankId));
	}

	@PostMapping
	@Operation(
		summary = "Create a question bank",
		description = "Shared banks (coeId=null) require SUPER_ADMIN; COE_ADMIN can create banks only for their own CoE."
	)
	public ResponseEntity<BankResponse> createBank(@Valid @RequestBody BankCreateRequest request) {
		BankResponse created = bankService.createBank(request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequest()
			.path("/{id}")
			.buildAndExpand(created.bankId())
			.toUri();
		return ResponseEntity.created(location).body(created);
	}

	@PatchMapping("/{bankId}")
	@Operation(summary = "Update question bank metadata")
	public ResponseEntity<BankResponse> updateBank(
		@PathVariable Long bankId,
		@Valid @RequestBody BankUpdateRequest request
	) {
		return ResponseEntity.ok(bankService.updateBank(bankId, request));
	}

	@PatchMapping("/{bankId}/archive")
	@Operation(summary = "Archive a question bank (soft delete)")
	public ResponseEntity<BankResponse> archiveBank(@PathVariable Long bankId) {
		return ResponseEntity.ok(bankService.archiveBank(bankId));
	}

	@PatchMapping("/{bankId}/restore")
	@Operation(summary = "Restore an archived question bank")
	public ResponseEntity<BankResponse> restoreBank(@PathVariable Long bankId) {
		return ResponseEntity.ok(bankService.restoreBank(bankId));
	}
}
