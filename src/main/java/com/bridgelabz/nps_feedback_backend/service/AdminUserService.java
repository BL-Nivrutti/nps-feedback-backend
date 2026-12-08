package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.AdminUserResponse;
import com.bridgelabz.nps_feedback_backend.dto.CreateAdminUserRequest;
import com.bridgelabz.nps_feedback_backend.dto.UpdateAdminUserRequest;

import java.util.List;

public interface AdminUserService {

    List<AdminUserResponse> listUsers();

    AdminUserResponse createUser(CreateAdminUserRequest request);

    AdminUserResponse updateUser(Long userId, UpdateAdminUserRequest request, Long currentAdminUserId);

    AdminUserResponse deactivateUser(Long userId, Long currentAdminUserId);
}
