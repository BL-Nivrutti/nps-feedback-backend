package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * Request body for bulk JSON question import ({@code QB-BE-07}).
 * Per-item validation is handled row-by-row so valid rows can import while invalid rows report errors.
 */
public record QuestionBulkImportRequest(
	@NotEmpty(message = "At least one question is required for bulk import")
	List<QuestionCreateRequest> questions
) {
}
