package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyAssignmentResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignment;
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignmentId;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurveyAssignmentServiceImplTest {

    @Mock
    private SurveyFormRepository surveyFormRepository;

    @Mock
    private SurveyAssignmentRepository surveyAssignmentRepository;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private MasterDataClient masterDataClient;

    @Mock
    private CoeScopeGuard coeScopeGuard;

    private SurveyAssignmentServiceImpl assignmentService;

    @BeforeEach
    void setUp() {
        assignmentService = new SurveyAssignmentServiceImpl(
                surveyFormRepository,
                surveyAssignmentRepository,
                appUserRepository,
                masterDataClient,
                coeScopeGuard);
    }

    @Test
    void assignLabsSucceedsForSuperAdminWithMatchingScopeLabs() {
        SurveyForm active = activeForm(10L, 104L);
        AppUser superAdmin = AppUser.builder().userId(1L).name("Super").role(Role.SUPER_ADMIN).build();
        LabDto lab1 = new LabDto(1001L, "B1P1", 104L, 1L, 3L, 3L, 16);
        LabDto lab2 = new LabDto(1002L, "B1P2", 104L, 1L, 3L, 3L, 15);

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(active));
        when(masterDataClient.getLabsByScope(104L, 1L, 3L, 3L)).thenReturn(List.of(lab1, lab2));
        when(surveyAssignmentRepository.findConflictingActiveAssignments(any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        when(coeScopeGuard.getCurrentUser()).thenReturn(
                new CustomUserDetails(1L, "super@nps.edu", "x", Role.SUPER_ADMIN, null, true));
        when(appUserRepository.findById(1L)).thenReturn(Optional.of(superAdmin));
        when(surveyAssignmentRepository.existsByIdFormIdAndIdLabId(10L, 1001L)).thenReturn(false);
        when(surveyAssignmentRepository.existsByIdFormIdAndIdLabId(10L, 1002L)).thenReturn(false);
        when(surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(10L)).thenReturn(List.of(
                SurveyAssignment.builder().id(new SurveyAssignmentId(10L, 1001L)).form(active).assignedBy(superAdmin).assignedAt(Instant.now()).build(),
                SurveyAssignment.builder().id(new SurveyAssignmentId(10L, 1002L)).form(active).assignedBy(superAdmin).assignedAt(Instant.now()).build()
        ));

        List<SurveyAssignmentResponse> result = assignmentService.assignLabs(10L, List.of(1001L, 1002L));

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getLabCode()).isEqualTo("B1P1");
        verify(surveyAssignmentRepository).saveAll(any());
    }

    @Test
    void assignLabsRejectsNonSuperAdmin() {
        doThrow(new ForbiddenAccessException("Only Super Admin can perform this action"))
                .when(coeScopeGuard).assertCanManageSurveyAssignments();

        assertThatThrownBy(() -> assignmentService.assignLabs(10L, List.of(1001L)))
                .isInstanceOf(ForbiddenAccessException.class);
    }

    @Test
    void assignLabsRejectsDraftFormAndOutOfScopeLab() {
        SurveyForm draft = SurveyForm.builder()
                .formId(10L).coeId(104L).labTypeId(1L).academicYearId(3L).semesterId(3L).status(FormStatus.DRAFT)
                .build();
        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> assignmentService.assignLabs(10L, List.of(1001L)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only ACTIVE");

        SurveyForm active = activeForm(10L, 104L);
        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(active));
        when(masterDataClient.getLabsByScope(104L, 1L, 3L, 3L)).thenReturn(List.of(
                new LabDto(1001L, "B1P1", 104L, 1L, 3L, 3L, 16)
        ));

        assertThatThrownBy(() -> assignmentService.assignLabs(10L, List.of(9999L)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void assignLabsRejectsLabAlreadyAssignedToAnotherActiveFormInScope() {
        SurveyForm active = activeForm(10L, 104L);
        SurveyForm otherActive = activeForm(11L, 104L);
        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(active));
        when(masterDataClient.getLabsByScope(104L, 1L, 3L, 3L)).thenReturn(List.of(
                new LabDto(1001L, "B1P1", 104L, 1L, 3L, 3L, 16)
        ));
        when(surveyAssignmentRepository.findConflictingActiveAssignments(any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(SurveyAssignment.builder()
                        .id(new SurveyAssignmentId(11L, 1001L))
                        .form(otherActive)
                        .build()));

        assertThatThrownBy(() -> assignmentService.assignLabs(10L, List.of(1001L)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("1001");
    }

    @Test
    void getUnassignedLabsInScopeFiltersOutAssignedLabs() {
        LabDto lab1 = new LabDto(1001L, "B1P1", 104L, 1L, 3L, 3L, 16);
        LabDto lab2 = new LabDto(1002L, "B1P2", 104L, 1L, 3L, 3L, 15);
        when(masterDataClient.existsScopeEntities(104L, 1L, 3L, 3L)).thenReturn(true);
        when(masterDataClient.getLabsByScope(104L, 1L, 3L, 3L)).thenReturn(List.of(lab1, lab2));
        when(surveyAssignmentRepository.findAssignedLabIdsForActiveFormInScope(104L, 1L, 3L, 3L))
                .thenReturn(Set.of(1001L));

        List<LabDto> unassigned = assignmentService.getUnassignedLabsInScope(104L, 1L, 3L, 3L);

        assertThat(unassigned).containsExactly(lab2);
    }

    private SurveyForm activeForm(Long formId, Long coeId) {
        return SurveyForm.builder()
                .formId(formId)
                .name("Active Form")
                .coeId(coeId)
                .labTypeId(1L)
                .academicYearId(3L)
                .semesterId(3L)
                .version(1)
                .status(FormStatus.ACTIVE)
                .build();
    }
}
