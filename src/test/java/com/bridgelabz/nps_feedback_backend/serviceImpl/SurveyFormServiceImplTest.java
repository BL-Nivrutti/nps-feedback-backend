package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.dto.UpdateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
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

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurveyFormServiceImplTest {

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

    private SurveyFormServiceImpl surveyFormService;

    @BeforeEach
    void setUp() {
        surveyFormService = new SurveyFormServiceImpl(
                surveyFormRepository,
                surveyAssignmentRepository,
                appUserRepository,
                masterDataClient,
                coeScopeGuard
        );
    }

    @Test
    void listFormsForSuperAdminFiltersByScopeAndStatus() {
        SurveyForm f1 = SurveyForm.builder()
                .formId(1L).name("PCCOE CodingClub").coeId(104L).labTypeId(1L)
                .academicYearId(3L).semesterId(3L).version(1).status(FormStatus.ACTIVE).build();
        SurveyForm f2 = SurveyForm.builder()
                .formId(2L).name("SRMIST Fellowship").coeId(101L).labTypeId(2L)
                .academicYearId(2L).semesterId(5L).version(1).status(FormStatus.DRAFT).build();

        when(coeScopeGuard.resolveEffectiveCoeId(null)).thenReturn(null);
        when(surveyFormRepository.findAllByOrderByFormIdDesc()).thenReturn(List.of(f1, f2));
        when(surveyAssignmentRepository.countByIdFormId(1L)).thenReturn(4L);

        List<SurveyFormResponse> result = surveyFormService.listForms(null, 1L, 3L, 3L, FormStatus.ACTIVE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getFormId()).isEqualTo(1L);
        assertThat(result.get(0).getAssignedLabCount()).isEqualTo(4L);
    }

    @Test
    void listFormsForCoeAdminForcesOwnCoe() {
        SurveyForm own = SurveyForm.builder()
                .formId(1L).name("PCCOE Form").coeId(104L).labTypeId(1L)
                .academicYearId(3L).semesterId(3L).version(1).status(FormStatus.DRAFT).build();

        when(coeScopeGuard.resolveEffectiveCoeId(null)).thenReturn(104L);
        when(surveyFormRepository.findByCoeIdOrderByFormIdDesc(104L)).thenReturn(List.of(own));
        when(surveyAssignmentRepository.countByIdFormId(1L)).thenReturn(0L);

        List<SurveyFormResponse> result = surveyFormService.listForms(null, null, null, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCoeId()).isEqualTo(104L);
    }

    @Test
    void listFormsRejectsCrossCoeForCoeAdmin() {
        when(coeScopeGuard.resolveEffectiveCoeId(101L))
                .thenThrow(new ForbiddenAccessException("Access denied for requested CoE"));

        assertThatThrownBy(() -> surveyFormService.listForms(101L, null, null, null, null))
                .isInstanceOf(ForbiddenAccessException.class);
    }

    @Test
    void createFormCreatesDraftV1WhenScopeValidAndHasLabs() {
        CreateSurveyFormRequest request = CreateSurveyFormRequest.builder()
                .name("  PCCOE Sem 3 Feedback ")
                .description("Share feedback")
                .coeId(104L).labTypeId(1L).academicYearId(3L).semesterId(3L)
                .build();

        when(masterDataClient.existsScopeEntities(104L, 1L, 3L, 3L)).thenReturn(true);
        when(masterDataClient.getLabsByScope(104L, 1L, 3L, 3L))
                .thenReturn(List.of(new LabDto(1001L, "B1P1", 104L, 1L, 3L, 3L, 16)));
        when(surveyFormRepository.existsByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterId(104L, 1L, 3L, 3L))
                .thenReturn(false);
        when(coeScopeGuard.getCurrentUser())
                .thenReturn(new CustomUserDetails(1L, "admin@nps.edu", null, Role.SUPER_ADMIN, null, true));
        when(appUserRepository.findById(1L))
                .thenReturn(Optional.of(AppUser.builder().userId(1L).build()));
        when(surveyFormRepository.save(any(SurveyForm.class))).thenAnswer(inv -> {
            SurveyForm saved = inv.getArgument(0);
            saved.setFormId(10L);
            return saved;
        });

        SurveyFormResponse response = surveyFormService.createForm(request);

        assertThat(response.getFormId()).isEqualTo(10L);
        assertThat(response.getName()).isEqualTo("PCCOE Sem 3 Feedback");
        assertThat(response.getVersion()).isEqualTo(1);
        assertThat(response.getStatus()).isEqualTo(FormStatus.DRAFT);
    }

    @Test
    void createFormRejectsWhenNoLabsInScopeOrDuplicateScope() {
        CreateSurveyFormRequest request = CreateSurveyFormRequest.builder()
                .name("Empty Scope").coeId(105L).labTypeId(3L).academicYearId(4L).semesterId(2L).build();

        when(masterDataClient.existsScopeEntities(105L, 3L, 4L, 2L)).thenReturn(true);
        when(masterDataClient.getLabsByScope(105L, 3L, 4L, 2L)).thenReturn(List.of());

        assertThatThrownBy(() -> surveyFormService.createForm(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("No labs found");

        when(masterDataClient.getLabsByScope(105L, 3L, 4L, 2L))
                .thenReturn(List.of(new LabDto(1001L, "B1P1", 105L, 3L, 4L, 2L, 10)));
        when(surveyFormRepository.existsByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterId(105L, 3L, 4L, 2L))
                .thenReturn(true);

        assertThatThrownBy(() -> surveyFormService.createForm(request))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void getAndUpdateFormEnforceNotFoundAndRetiredChecks() {
        when(surveyFormRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> surveyFormService.getForm(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        SurveyForm retired = SurveyForm.builder()
                .formId(5L).name("Old").coeId(104L).status(FormStatus.RETIRED).build();
        when(surveyFormRepository.findById(5L)).thenReturn(Optional.of(retired));

        assertThatThrownBy(() -> surveyFormService.updateForm(5L, new UpdateSurveyFormRequest("New", null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Retired");
    }
}
