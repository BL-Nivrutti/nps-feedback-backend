package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.AdminUserResponse;
import com.bridgelabz.nps_feedback_backend.dto.CreateAdminUserRequest;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.CoeDto;
import com.bridgelabz.nps_feedback_backend.dto.UpdateAdminUserRequest;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.AuthMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceImplTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private MasterDataClient masterDataClient;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private AdminUserServiceImpl adminUserService;

    @BeforeEach
    void setUp() {
        adminUserService = new AdminUserServiceImpl(
                appUserRepository,
                refreshTokenRepository,
                passwordEncoder,
                new AuthMapper(),
                masterDataClient
        );
    }

    @Test
    void createCoeAdminSucceedsWithCoeId() {
        CreateAdminUserRequest request = CreateAdminUserRequest.builder()
                .name("Anita Joshi")
                .email("  Anita@pccoe.edu ")
                .password("Secret#123")
                .role(Role.COE_ADMIN)
                .coeId(104L)
                .build();

        when(masterDataClient.getCoes()).thenReturn(List.of(
                new CoeDto(104L, "PCCOE", "PCCOE", "Head", "head@pccoe.edu")
        ));
        when(appUserRepository.existsByEmailIgnoreCase("anita@pccoe.edu")).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.setUserId(10L);
            return u;
        });

        AdminUserResponse response = adminUserService.createUser(request);

        assertThat(response.getUserId()).isEqualTo(10L);
        assertThat(response.getEmail()).isEqualTo("anita@pccoe.edu");
        assertThat(response.getRole()).isEqualTo(Role.COE_ADMIN);
        assertThat(response.getCoeId()).isEqualTo(104L);
        assertThat(response.getIsActive()).isTrue();

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(appUserRepository).save(captor.capture());
        assertThat(passwordEncoder.matches("Secret#123", captor.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void createCoeAdminWithoutCoeIdThrowsBadRequest() {
        CreateAdminUserRequest request = CreateAdminUserRequest.builder()
                .name("Anita Joshi")
                .email("anita@pccoe.edu")
                .password("Secret#123")
                .role(Role.COE_ADMIN)
                .coeId(null)
                .build();

        assertThatThrownBy(() -> adminUserService.createUser(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("coeId is required");

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void createSuperAdminWithCoeIdThrowsBadRequest() {
        CreateAdminUserRequest request = CreateAdminUserRequest.builder()
                .name("Second Super")
                .email("super2@nps.edu")
                .password("Secret#123")
                .role(Role.SUPER_ADMIN)
                .coeId(104L)
                .build();

        assertThatThrownBy(() -> adminUserService.createUser(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("coeId must not be set");

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void createSurveyAdminWithCoeIdThrowsBadRequest() {
        CreateAdminUserRequest request = CreateAdminUserRequest.builder()
                .name("Survey Admin")
                .email("survey@nps.edu")
                .password("Secret#123")
                .role(Role.SURVEY_ADMIN)
                .coeId(104L)
                .build();

        assertThatThrownBy(() -> adminUserService.createUser(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("coeId must not be set");

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void createUserWithDuplicateEmailThrowsConflict() {
        CreateAdminUserRequest request = CreateAdminUserRequest.builder()
                .name("Duplicate")
                .email("dup@nps.edu")
                .password("Secret#123")
                .role(Role.SUPER_ADMIN)
                .coeId(null)
                .build();

        when(appUserRepository.existsByEmailIgnoreCase("dup@nps.edu")).thenReturn(true);

        assertThatThrownBy(() -> adminUserService.createUser(request))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void updateRejectsPasswordEvenWhenUnknownFieldsAreIgnored() {
        var mapper = JsonMapper.builder().build();
        assertThatThrownBy(() -> mapper.readValue("""
                {"name":"Admin","password":"test-only-value"}
                """, UpdateAdminUserRequest.class))
                .hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Use Forgot Password");
    }

    @Test
    void updateUserRevokesTokensWhenDeactivated() {
        AppUser existing = AppUser.builder()
                .userId(5L)
                .name("Old Name")
                .email("old@pccoe.edu")
                .passwordHash("old-hash")
                .role(Role.COE_ADMIN)
                .coeId(104L)
                .isActive(true)
                .build();

        UpdateAdminUserRequest request = UpdateAdminUserRequest.builder()
                .name("New Name")
                .email("new@pccoe.edu")
                .role(Role.COE_ADMIN)
                .coeId(105L)
                .isActive(false)
                .build();

        when(masterDataClient.getCoes()).thenReturn(List.of(
                new CoeDto(105L, "PCCOER", "PCCOER", "Head", "head@pccoer.edu")
        ));
        when(appUserRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(appUserRepository.existsByEmailIgnoreCaseAndUserIdNot("new@pccoe.edu", 5L)).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminUserResponse response = adminUserService.updateUser(5L, request, 1L);

        assertThat(existing.getPasswordHash()).isEqualTo("old-hash");
        assertThat(response.getName()).isEqualTo("New Name");
        assertThat(response.getCoeId()).isEqualTo(105L);
        assertThat(response.getIsActive()).isFalse();
        verify(refreshTokenRepository).revokeAllActiveByUserId(5L);
    }

    @Test
    void deactivateUserPreventsSelfDeactivation() {
        assertThatThrownBy(() -> adminUserService.deactivateUser(1L, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("own account");
    }

    @Test
    void deactivateUserThrowsNotFoundWhenMissing() {
        when(appUserRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminUserService.deactivateUser(99L, 1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createCoeAdminWithInvalidCoeIdThrowsBadRequest() {
        CreateAdminUserRequest request = CreateAdminUserRequest.builder()
                .name("Invalid CoE")
                .email("invalidcoe@nps.edu")
                .password("Secret#123")
                .role(Role.COE_ADMIN)
                .coeId(999L)
                .build();

        when(masterDataClient.getCoes()).thenReturn(List.of(
                new CoeDto(104L, "PCCOE", "PCCOE", "Head", "head@pccoe.edu")
        ));

        assertThatThrownBy(() -> adminUserService.createUser(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid coeId");

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void onlyAccessChangesRevokeSessions() {
        var user = AppUser.builder().userId(5L).role(Role.COE_ADMIN).coeId(104L).isActive(true).build();
        when(appUserRepository.findById(5L)).thenReturn(Optional.of(user));
        when(appUserRepository.save(user)).thenReturn(user);
        when(masterDataClient.getCoes()).thenReturn(List.of(
                new CoeDto(104L,"A","A","Head","a@test.org"),
                new CoeDto(105L,"B","B","Head","b@test.org")));
        var request = UpdateAdminUserRequest.builder().name("Updated").email("test@test.org")
                .role(Role.COE_ADMIN).coeId(104L).build();
        adminUserService.updateUser(5L, request, 1L);
        verify(refreshTokenRepository, never()).revokeAllActiveByUserId(5L);
        request.setCoeId(105L);
        adminUserService.updateUser(5L, request, 1L);
        verify(refreshTokenRepository).revokeAllActiveByUserId(5L);
        request.setRole(Role.SURVEY_ADMIN);
        request.setCoeId(null);
        adminUserService.updateUser(5L, request, 1L);
        verify(refreshTokenRepository, org.mockito.Mockito.times(2)).revokeAllActiveByUserId(5L);
    }
}
