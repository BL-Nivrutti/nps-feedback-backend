package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserResponse {

    private Long userId;
    private String name;
    private String email;
    private Role role;
    private Long coeId;
    private Boolean isActive;
}
