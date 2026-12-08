package com.bridgelabz.nps_feedback_backend.mapper;

import com.bridgelabz.nps_feedback_backend.dto.AdminUserResponse;
import com.bridgelabz.nps_feedback_backend.dto.UserSummaryResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import org.springframework.stereotype.Component;

@Component
public class AuthMapper {

    public UserSummaryResponse toUserSummary(AppUser user) {
        return UserSummaryResponse.builder()
                .userId(user.getUserId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .coeId(user.getCoeId())
                .build();
    }

    public AdminUserResponse toAdminUserResponse(AppUser user) {
        return AdminUserResponse.builder()
                .userId(user.getUserId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .coeId(user.getCoeId())
                .isActive(user.getIsActive())
                .build();
    }
}
