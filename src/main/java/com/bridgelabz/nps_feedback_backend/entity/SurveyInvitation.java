package com.bridgelabz.nps_feedback_backend.entity;

import com.bridgelabz.nps_feedback_backend.enums.InvitationDeliveryStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(
        name = "survey_invitation",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_survey_invitation_wave_learner", columnNames = {"wave_id", "learner_id"}),
                @UniqueConstraint(name = "uk_survey_invitation_token", columnNames = {"token"}),
                @UniqueConstraint(name = "uk_survey_invitation_token_hash", columnNames = {"token_hash"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurveyInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invitation_id", nullable = false)
    private Long invitationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wave_id", nullable = false)
    private SurveyWave wave;

    @Column(name = "lab_id", nullable = false)
    private Long labId;

    @Column(name = "learner_id", nullable = false, length = 64)
    private String learnerId;

    @Column(name = "learner_name", length = 200)
    private String learnerName;

    @Column(name = "learner_email", nullable = false, length = 255)
    private String learnerEmail;

    @Column(name = "token", nullable = false, length = 64)
    private String token;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "disabled_at")
    private Instant disabledAt;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 20)
    private InvitationDeliveryStatus deliveryStatus = InvitationDeliveryStatus.NOT_SENT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sent_by")
    private AppUser sentBy;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
