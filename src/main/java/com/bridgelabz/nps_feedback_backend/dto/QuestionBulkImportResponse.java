package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.exception.ApiErrorResponse.FieldErrorDetail;
import java.util.List;

/**
 * Summary and row-level error report for bulk CSV/JSON question imports ({@code QB-BE-07}).
 */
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
