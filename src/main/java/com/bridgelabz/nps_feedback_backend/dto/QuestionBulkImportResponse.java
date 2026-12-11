package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.exception.ApiErrorResponse.FieldErrorDetail;
import java.util.List;

public record QuestionBulkImportResponse(
	Long bankId,
	boolean dryRun,
	int totalRows,
	int importedCount,
	int failedCount,
	List<QuestionResponse> importedQuestions,
	List<RowError> errors
) {
	public record RowError(
		int rowNumber,
		String code,
		String message,
		List<FieldErrorDetail> fieldErrors
	) {
	}
}
