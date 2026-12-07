package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionUpdateRequest;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.service.QuestionService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST endpoints for managing questions within banks ({@code QB-BE-03}, {@code QB-BE-04}).
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Questions", description = "Add, list, search, and update questions inside a question bank")
public class QuestionController {

	private final QuestionService questionService;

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
}
