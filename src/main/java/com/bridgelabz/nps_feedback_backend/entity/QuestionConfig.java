package com.bridgelabz.nps_feedback_backend.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Structured configuration stored in {@code question.config_json}, primarily for linear scales.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode
public class QuestionConfig {

	private Integer min;
	private Integer max;
	private String minLabel;
	private String maxLabel;
}
