package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionUpdateRequest;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import java.io.InputStream;
import java.util.List;

/**
 * Business operations for managing questions inside a question bank.
 */
public interface QuestionService {

	List<QuestionResponse> getQuestionsByBank(
		Long bankId,
		QuestionType type,
		Boolean nps,
		String search,
		boolean includeArchived
	);

	List<QuestionResponse> searchQuestions(
		Long bankId,
		QuestionType type,
		Boolean nps,
		String search,
		boolean includeArchived
	);

	QuestionResponse getQuestionById(Long questionId);

	QuestionResponse createQuestion(Long bankId, QuestionCreateRequest request);

	QuestionResponse updateQuestion(Long questionId, QuestionUpdateRequest request);

	QuestionResponse archiveQuestion(Long questionId);

	QuestionResponse restoreQuestion(Long questionId);

	QuestionBulkImportResponse importQuestionsJson(Long bankId, QuestionBulkImportRequest request, boolean dryRun);

	QuestionBulkImportResponse importQuestionsCsv(Long bankId, InputStream csvStream, boolean dryRun);
}
