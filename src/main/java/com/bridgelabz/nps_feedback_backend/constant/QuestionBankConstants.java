package com.bridgelabz.nps_feedback_backend.constant;

/**
 * Shared constants and validation thresholds for the Question Bank module.
 */
public final class QuestionBankConstants {

	private QuestionBankConstants() {
	}

	public static final String BANKS_BASE_PATH = "/api/banks";
	public static final String QUESTIONS_BASE_PATH = "/api/questions";

	public static final String QUESTION_CODE_PATTERN = "^[A-Z][A-Z0-9_]{1,49}$";

	public static final int DEFAULT_NPS_MIN = 0;
	public static final int DEFAULT_NPS_MAX = 10;
	public static final String DEFAULT_NPS_MIN_LABEL = "Definitely will not";
	public static final String DEFAULT_NPS_MAX_LABEL = "Definitely will";

	public static final int MIN_CHOICE_OPTIONS = 2;
	public static final int MIN_GRID_ROWS = 1;
	public static final int MIN_GRID_COLUMNS = 2;

	public static final String HEADER_DEV_USER_ID = "X-Dev-User-Id";
	public static final String HEADER_DEV_ROLE = "X-Dev-Role";
	public static final String HEADER_DEV_COE_ID = "X-Dev-Coe-Id";
}
