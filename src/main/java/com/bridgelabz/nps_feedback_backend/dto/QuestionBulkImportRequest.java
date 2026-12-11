package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record QuestionBulkImportRequest(
	@NotEmpty(message = "At least one question is required for bulk import")
	List<QuestionCreateRequest> questions
) {
}
