package com.bridgelabz.nps_feedback_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvitationGenerationResponse {
    private Long waveId;
    private int generatedInvitations;
    private int existingInvitations;
    private int skippedDuplicates;
    private int skippedInvalidLearners;
    private int totalInvitations;
}
