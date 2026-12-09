package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionUpdateRequest;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import com.bridgelabz.nps_feedback_backend.service.QuestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST endpoints for managing, searching, and archiving questions ({@code QB-BE-03} to {@code QB-BE-06}).
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Questions", description = "Add, search, update, and archive questions inside question banks")
public class QuestionController {

	private final QuestionService questionService;

	@GetMapping(QuestionBankConstants.QUESTIONS_BASE_PATH)
	@Operation(
		summary = "Search questions across visible banks",
		description = "Searches all banks visible to the admin; supports filtering by bankId, type, NPS flag, search text, and archived status."
	)
	public ResponseEntity<List<QuestionResponse>> searchQuestions(
		@Parameter(description = "Optional bank ID filter") @RequestParam(required = false) Long bankId,
		@Parameter(description = "Optional question type filter") @RequestParam(required = false) QuestionType type,
		@Parameter(description = "Optional NPS flag filter") @RequestParam(required = false) Boolean nps,
		@Parameter(description = "Optional case-insensitive text/code search")
		@RequestParam(required = false) String search,
		@Parameter(description = "Include archived questions (default false)")
		@RequestParam(defaultValue = "false") boolean includeArchived
	) {
		return ResponseEntity.ok(questionService.searchQuestions(bankId, type, nps, search, includeArchived));
	}

	@GetMapping(QuestionBankConstants.BANKS_BASE_PATH + "/{bankId}/questions")
	@Operation(
		summary = "List questions in a bank",
		description = "Supports filtering by question type, NPS flag, and search text across code or question text."
	)
	public ResponseEntity<List<QuestionResponse>> getQuestionsByBank(
		@PathVariable Long bankId,
		@Parameter(description = "Optional question type filter") @RequestParam(required = false) QuestionType type,
		@Parameter(description = "Optional NPS flag filter") @RequestParam(required = false) Boolean nps,
		@Parameter(description = "Optional case-insensitive text/code search")
		@RequestParam(required = false) String search,
		@Parameter(description = "Include archived questions (default false)")
		@RequestParam(defaultValue = "false") boolean includeArchived
	) {
		return ResponseEntity.ok(questionService.getQuestionsByBank(bankId, type, nps, search, includeArchived));
	}

	@PostMapping(QuestionBankConstants.BANKS_BASE_PATH + "/{bankId}/questions")
	@Operation(
		summary = "Add a question to a bank",
		description = "Validates per-type rules and saves the question and its options atomically."
	)
	public ResponseEntity<QuestionResponse> createQuestion(
		@PathVariable Long bankId,
		@Valid @RequestBody QuestionCreateRequest request
	) {
		QuestionResponse created = questionService.createQuestion(bankId, request);
		URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
			.path(QuestionBankConstants.QUESTIONS_BASE_PATH + "/{id}")
			.buildAndExpand(created.questionId())
			.toUri();
		return ResponseEntity.created(location).body(created);
	}

	@GetMapping(QuestionBankConstants.QUESTIONS_BASE_PATH + "/{questionId}")
	@Operation(summary = "Get a question by ID")
	public ResponseEntity<QuestionResponse> getQuestionById(@PathVariable Long questionId) {
		return ResponseEntity.ok(questionService.getQuestionById(questionId));
	}

	@PatchMapping(QuestionBankConstants.QUESTIONS_BASE_PATH + "/{questionId}")
	@Operation(
		summary = "Update a question",
		description = "Validates per-type rules; enforces lock rules if the question is used in a released wave."
	)
	public ResponseEntity<QuestionResponse> updateQuestion(
		@PathVariable Long questionId,
		@Valid @RequestBody QuestionUpdateRequest request
	) {
		return ResponseEntity.ok(questionService.updateQuestion(questionId, request));
	}

	@PatchMapping(QuestionBankConstants.QUESTIONS_BASE_PATH + "/{questionId}/archive")
	@Operation(
		summary = "Archive a question (soft delete)",
		description = "Questions cannot be hard-deleted; archiving hides them from active lists while keeping historical form mappings intact."
	)
	public ResponseEntity<QuestionResponse> archiveQuestion(@PathVariable Long questionId) {
		return ResponseEntity.ok(questionService.archiveQuestion(questionId));
	}

	@PatchMapping(QuestionBankConstants.QUESTIONS_BASE_PATH + "/{questionId}/restore")
	@Operation(summary = "Restore an archived question")
	public ResponseEntity<QuestionResponse> restoreQuestion(@PathVariable Long questionId) {
		return ResponseEntity.ok(questionService.restoreQuestion(questionId));
	}

	@PostMapping(
		value = QuestionBankConstants.BANKS_BASE_PATH + "/{bankId}/questions/import",
		consumes = MediaType.APPLICATION_JSON_VALUE
	)
	@Operation(
		summary = "Bulk import questions from JSON",
		description = "Validates each question row individually and returns a row-level error report. Set dryRun=true to preview without saving."
	)
	public ResponseEntity<QuestionBulkImportResponse> importQuestionsJson(
		@PathVariable Long bankId,
		@Valid @RequestBody QuestionBulkImportRequest request,
		@Parameter(description = "Validate only without persisting (default false)")
		@RequestParam(defaultValue = "false") boolean dryRun
	) {
		return ResponseEntity.ok(questionService.importQuestionsJson(bankId, request, dryRun));
	}

	@PostMapping(
		value = QuestionBankConstants.BANKS_BASE_PATH + "/{bankId}/questions/import/csv",
		consumes = MediaType.MULTIPART_FORM_DATA_VALUE
	)
	@Operation(
		summary = "Bulk import questions from a CSV file",
		description = "Expected columns: code,text,type plus optional nps,min,max,minLabel,maxLabel,options,gridRows,gridColumns (pipe-separated). Set dryRun=true for preview."
	)
	public ResponseEntity<QuestionBulkImportResponse> importQuestionsCsv(
		@PathVariable Long bankId,
		@RequestParam("file") MultipartFile file,
		@Parameter(description = "Validate only without persisting (default false)")
		@RequestParam(defaultValue = "false") boolean dryRun
	) {
		if (file == null || file.isEmpty()) {
			throw new BusinessValidationException("CSV file must not be empty");
		}
		if (file.getSize() > 2 * 1024 * 1024L) {
			throw new BusinessValidationException("CSV file exceeds maximum size of 2 MB");
		}
		try {
			return ResponseEntity.ok(questionService.importQuestionsCsv(bankId, file.getInputStream(), dryRun));
		} catch (IOException ex) {
			throw new BusinessValidationException("Failed to read uploaded CSV file");
		}
	}
}
