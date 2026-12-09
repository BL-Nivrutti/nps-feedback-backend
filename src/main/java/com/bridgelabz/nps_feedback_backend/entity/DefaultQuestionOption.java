package com.bridgelabz.nps_feedback_backend.entity;

import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Choice, grid row, or grid column template option belonging to a {@link DefaultQuestion}.
 */
@Entity
@Table(
	name = "default_question_option",
	indexes = {
		@Index(name = "idx_default_question_option_q_id", columnList = "default_question_id")
	}
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DefaultQuestionOption {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "default_option_id")
	private Long defaultOptionId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "default_question_id", nullable = false)
	private DefaultQuestion defaultQuestion;

	@Column(name = "label", nullable = false, length = 255)
	private String label;

	@Column(name = "value", length = 50)
	private String value;

	@Enumerated(EnumType.STRING)
	@Column(name = "option_role", nullable = false, length = 20)
	private OptionRole optionRole;

	@Column(name = "sort_order", nullable = false)
	private Integer sortOrder;
}
