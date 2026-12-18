package com.bridgelabz.nps_feedback_backend.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignLabsRequest {

    @NotNull(message = "labIds is required")
    private List<@NotNull(message = "labId cannot be null") Long> labIds;
}
