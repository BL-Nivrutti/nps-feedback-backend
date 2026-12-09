package com.bridgelabz.nps_feedback_backend.entity;

import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Reusable database-backed template question automatically copied into every newly created {@link QuestionBank}.
 */
@Entity
@Table(
	name = "default_question",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_default_question_code", columnNames = { "code" })
	},
	indexes = {
		@Index(name = "idx_default_question_active_order", columnList = "is_active, sort_order")
	}
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DefaultQuestion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "default_question_id")
	private Long defaultQuestionId;

	@Column(name = "code", nullable = false, length = 50)
	private String code;

	@Column(name = "text", nullable = false, columnDefinition = "TEXT")
	private String text;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 20)
	private QuestionType type;

	@Convert(converter = QuestionConfigConverter.class)
	@Column(name = "config_json", columnDefinition = "json")
	private QuestionConfig config;

	@Builder.Default
	@Column(name = "is_nps", nullable = false)
	private boolean nps = false;

	@Builder.Default
	@Column(name = "is_active", nullable = false)
	private boolean active = true;

	@Column(name = "sort_order", nullable = false)
	private Integer sortOrder;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Builder.Default
	@OneToMany(mappedBy = "defaultQuestion", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sortOrder ASC")
	private List<DefaultQuestionOption> options = new ArrayList<>();

	/**
	 * Replaces all template options while keeping both sides of the JPA relation in sync.
	 */
	public void replaceOptions(List<DefaultQuestionOption> newOptions) {
		this.options.clear();
		if (newOptions == null) {
			return;
		}
		for (DefaultQuestionOption option : newOptions) {
			option.setDefaultQuestion(this);
			this.options.add(option);
		}
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
