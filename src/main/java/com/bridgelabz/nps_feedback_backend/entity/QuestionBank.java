package com.bridgelabz.nps_feedback_backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Reusable question bank, either shared ({@code coeId == null}) or scoped to a CoE and/or semester.
 */
@Entity
@Table(
	name = "question_bank",
	indexes = {
		@Index(name = "idx_question_bank_coe_id", columnList = "coe_id"),
		@Index(name = "idx_question_bank_semester_id", columnList = "semester_id")
	}
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuestionBank {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "bank_id")
	private Long bankId;

	@Column(name = "name", nullable = false, length = 150)
	private String name;

	/**
	 * Nullable foreign key to {@code coe.coe_id}; {@code null} indicates a shared bank managed by Super Admin.
	 */
	@Column(name = "coe_id")
	private Long coeId;

	/**
	 * Optional reference to {@code semester.semester_id} for semester-wise banks.
	 */
	@Column(name = "semester_id")
	private Long semesterId;

	/**
	 * Reference to {@code app_user.user_id} of the admin who created this bank.
	 */
	@Column(name = "created_by", nullable = false)
	private Long createdBy;

	/**
	 * Reference to {@code app_user.user_id} of the admin who last updated this bank.
	 */
	@Column(name = "updated_by")
	private Long updatedBy;

	@Builder.Default
	@Column(name = "is_archived", nullable = false)
	private boolean archived = false;

	@Version
	@Column(name = "version", nullable = false)
	private Long version;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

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
