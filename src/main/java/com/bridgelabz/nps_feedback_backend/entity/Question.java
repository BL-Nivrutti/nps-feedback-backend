package com.bridgelabz.nps_feedback_backend.entity;

import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Individual question inside a {@link QuestionBank}.
 */
@Entity
@Table(
	name = "question",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_question_bank_code", columnNames = { "bank_id", "code" })
	},
	indexes = {
		@Index(name = "idx_question_bank_id", columnList = "bank_id"),
		@Index(name = "idx_question_type", columnList = "type")
	}
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Question {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "question_id")
	private Long questionId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "bank_id", nullable = false)
	private QuestionBank bank;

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
	@Column(name = "is_archived", nullable = false)
	private boolean archived = false;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "updated_by")
	private Long updatedBy;

	@Version
	@Column(name = "version", nullable = false)
	private Long version;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Builder.Default
	@OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sortOrder ASC")
	private List<QuestionOption> options = new ArrayList<>();

	/**
	 * Replaces all options on this question while keeping both sides of the JPA relation in sync.
	 */
	public void replaceOptions(List<QuestionOption> newOptions) {
		this.options.clear();
		if (newOptions == null) {
			return;
		}
		for (QuestionOption option : newOptions) {
			option.setQuestion(this);
			this.options.add(option);
		}
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
		if (this.updatedBy == null) {
			this.updatedBy = this.createdBy;
		}
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
