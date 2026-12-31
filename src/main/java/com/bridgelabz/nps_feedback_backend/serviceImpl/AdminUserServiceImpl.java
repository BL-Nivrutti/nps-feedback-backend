package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.AdminUserResponse;
import com.bridgelabz.nps_feedback_backend.dto.CreateAdminUserRequest;
import com.bridgelabz.nps_feedback_backend.dto.UpdateAdminUserRequest;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.AuthMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.RefreshTokenRepository;
import com.bridgelabz.nps_feedback_backend.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminUserServiceImpl implements AdminUserService {

    private final AppUserRepository appUserRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthMapper authMapper;
    private final MasterDataClient masterDataClient;

    @Override
    @Transactional(readOnly = true)
    public List<AdminUserResponse> listUsers() {
        return appUserRepository.findAll(Sort.by(Sort.Direction.ASC, "userId"))
                .stream()
                .map(authMapper::toAdminUserResponse)
                .toList();
    }

    @Override
    @Transactional
    public AdminUserResponse createUser(CreateAdminUserRequest request) {
        validateRoleAndCoeId(request.getRole(), request.getCoeId());
        String normalizedEmail = normalizeEmail(request.getEmail());

        if (appUserRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Email is already registered");
        }

        AppUser user = AppUser.builder()
                .name(request.getName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .coeId(request.getCoeId())
                .isActive(true)
                .build();

        AppUser saved = appUserRepository.save(user);
        log.info("Created admin user userId={} role={} coeId={}", saved.getUserId(), saved.getRole(), saved.getCoeId());
        return authMapper.toAdminUserResponse(saved);
    }

    @Override
    @Transactional
    public AdminUserResponse updateUser(Long userId, UpdateAdminUserRequest request, Long currentAdminUserId) {
        validateRoleAndCoeId(request.getRole(), request.getCoeId());

        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        String normalizedEmail = normalizeEmail(request.getEmail());
        if (appUserRepository.existsByEmailIgnoreCaseAndUserIdNot(normalizedEmail, userId)) {
            throw new ConflictException("Email is already registered");
        }

        if (Boolean.FALSE.equals(request.getIsActive()) && userId.equals(currentAdminUserId)) {
            throw new BadRequestException("You cannot deactivate your own account");
        }

        user.setName(request.getName().trim());
        user.setEmail(normalizedEmail);
        user.setRole(request.getRole());
        user.setCoeId(request.getCoeId());

        if (request.getIsActive() != null) {
            user.setIsActive(request.getIsActive());
        }
        if (StringUtils.hasText(request.getPassword())) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }

        AppUser saved = appUserRepository.save(user);
        if (Boolean.FALSE.equals(saved.getIsActive())) {
            refreshTokenRepository.revokeAllActiveByUserId(saved.getUserId());
        }

        log.info("Updated admin user userId={} role={} coeId={} isActive={}",
                saved.getUserId(), saved.getRole(), saved.getCoeId(), saved.getIsActive());
        return authMapper.toAdminUserResponse(saved);
    }

    @Override
    @Transactional
    public AdminUserResponse deactivateUser(Long userId, Long currentAdminUserId) {
        if (userId.equals(currentAdminUserId)) {
            throw new BadRequestException("You cannot deactivate your own account");
        }

        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (Boolean.TRUE.equals(user.getIsActive())) {
            user.setIsActive(false);
            user = appUserRepository.save(user);
        }
        refreshTokenRepository.revokeAllActiveByUserId(userId);

        log.info("Deactivated admin user userId={}", userId);
        return authMapper.toAdminUserResponse(user);
    }

    private void validateRoleAndCoeId(Role role, Long coeId) {
        if (role == Role.COE_ADMIN) {
            if (coeId == null) {
                throw new BadRequestException("coeId is required for COE_ADMIN");
            }
            boolean validCoe = masterDataClient.getCoes().stream()
                    .anyMatch(coe -> coe.coeId().equals(coeId));
            if (!validCoe) {
                throw new BadRequestException("Invalid coeId: " + coeId);
            }
        }
        if ((role == Role.SUPER_ADMIN || role == Role.SURVEY_ADMIN) && coeId != null) {
            throw new BadRequestException("coeId must not be set for " + role);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
