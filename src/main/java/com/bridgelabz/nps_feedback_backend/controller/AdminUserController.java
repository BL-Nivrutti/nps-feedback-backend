package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.dto.AdminUserResponse;
import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.CreateAdminUserRequest;
import com.bridgelabz.nps_feedback_backend.dto.UpdateAdminUserRequest;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
import com.bridgelabz.nps_feedback_backend.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin User Management", description = "Super Admin endpoints to list, create, update, and deactivate admin users")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    @Operation(summary = "List admin users", description = "Returns all SUPER_ADMIN, SURVEY_ADMIN, and COE_ADMIN accounts.")
    public ResponseEntity<CommonDto<List<AdminUserResponse>>> listUsers() {
        return ResponseEntity.ok(CommonDto.success("Admin users fetched successfully", adminUserService.listUsers()));
    }

    @PostMapping
    @Operation(summary = "Create admin user", description = "Creates a SUPER_ADMIN (coeId must be null), SURVEY_ADMIN (coeId must be null), or COE_ADMIN (coeId required).")
    public ResponseEntity<CommonDto<AdminUserResponse>> createUser(@Valid @RequestBody CreateAdminUserRequest request) {
        AdminUserResponse created = adminUserService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(CommonDto.success("Admin user created successfully", created));
    }

    @PutMapping("/{userId}")
    @Operation(summary = "Update admin user", description = "Updates name, email, role, coeId and active status. Password changes are rejected.")
    public ResponseEntity<CommonDto<AdminUserResponse>> updateUser(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateAdminUserRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        AdminUserResponse updated = adminUserService.updateUser(userId, request, principal.getUserId());
        return ResponseEntity.ok(CommonDto.success("Admin user updated successfully", updated));
    }

    @PatchMapping("/{userId}/deactivate")
    @Operation(summary = "Deactivate admin user", description = "Deactivates an admin account and revokes all active refresh tokens.")
    public ResponseEntity<CommonDto<AdminUserResponse>> deactivateUser(
            @PathVariable Long userId,
            @AuthenticationPrincipal CustomUserDetails principal) {
        AdminUserResponse deactivated = adminUserService.deactivateUser(userId, principal.getUserId());
        return ResponseEntity.ok(CommonDto.success("Admin user deactivated successfully", deactivated));
    }
}
