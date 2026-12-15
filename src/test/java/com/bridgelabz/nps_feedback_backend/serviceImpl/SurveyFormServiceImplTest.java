package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurveyFormServiceImplTest {

    @Mock
    private SurveyFormRepository surveyFormRepository;

    @Mock
    private SurveyAssignmentRepository surveyAssignmentRepository;

    @Mock
    private CoeScopeGuard coeScopeGuard;

    private SurveyFormServiceImpl surveyFormService;

    @BeforeEach
    void setUp() {
        surveyFormService = new SurveyFormServiceImpl(
                surveyFormRepository,
                surveyAssignmentRepository,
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
}
