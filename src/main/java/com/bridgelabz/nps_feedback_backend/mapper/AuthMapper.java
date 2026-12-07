package com.bridgelabz.nps_feedback_backend.mapper;

import com.bridgelabz.nps_feedback_backend.dto.UserSummaryResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.Coe;
import org.springframework.stereotype.Component;

@Component
public class AuthMapper {

    public UserSummaryResponse toUserSummary(AppUser user) {
        Coe coe = user.getCoe();
        return UserSummaryResponse.builder()
                .userId(user.getUserId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .coeId(coe != null ? coe.getCoeId() : null)
                .coeCode(coe != null ? coe.getCode() : null)
                .coeName(coe != null ? coe.getName() : null)
                .build();
    }
}
