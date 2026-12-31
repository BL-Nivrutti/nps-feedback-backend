package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.dto.FormQuestionItemRequest;
import com.bridgelabz.nps_feedback_backend.dto.FormQuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.dto.UpdateFormQuestionsRequest;
import com.bridgelabz.nps_feedback_backend.dto.UpdateSurveyFormRequest;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.FormQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
import com.bridgelabz.nps_feedback_backend.service.FormWaveStatusLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurveyFormServiceImplTest {

    @Mock
    private SurveyFormRepository surveyFormRepository;

    @Mock
    private FormQuestionRepository formQuestionRepository;

    @Mock
    private QuestionRepository questionRepository;

    @Mock
    private SurveyAssignmentRepository surveyAssignmentRepository;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private MasterDataClient masterDataClient;

    @Mock
    private CoeScopeGuard coeScopeGuard;

    @Mock
    private FormWaveStatusLookup formWaveStatusLookup;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SurveyFormServiceImpl surveyFormService;

    @BeforeEach
    void setUp() {
        surveyFormService = new SurveyFormServiceImpl(
                surveyFormRepository,
                formQuestionRepository,
                questionRepository,
                surveyAssignmentRepository,
                appUserRepository,
                masterDataClient,
                coeScopeGuard,
                formWaveStatusLookup,
                eventPublisher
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

    @Test
    void updateFormQuestionsSavesOrderedQuestionsWithRewordAndDefaultRequired() {
        SurveyForm form = SurveyForm.builder()
                .formId(10L).name("Sem 3").coeId(104L).status(FormStatus.DRAFT).build();
        QuestionBank sharedBank = QuestionBank.builder().bankId(1L).coeId(null).archived(false).build();
        QuestionBank ownBank = QuestionBank.builder().bankId(2L).coeId(104L).archived(false).build();
        Question q1 = Question.builder()
                .questionId(100L).bank(sharedBank).code("Q_NPS").text("Recommend?")
                .type(QuestionType.LINEAR_SCALE).nps(true).archived(false).build();
        Question q2 = Question.builder()
                .questionId(200L).bank(ownBank).code("Q_CMT").text("Comments?")
                .type(QuestionType.PARAGRAPH).nps(false).archived(false).build();

        UpdateFormQuestionsRequest request = UpdateFormQuestionsRequest.builder()
                .questions(List.of(
                        new FormQuestionItemRequest(200L, false, "  Any extra thoughts?  "),
                        new FormQuestionItemRequest(100L, null, "   ")
                ))
                .build();

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(form));
        when(questionRepository.findAllByIdWithBank(List.of(200L, 100L))).thenReturn(List.of(q1, q2));
        when(coeScopeGuard.getCurrentUser())
                .thenReturn(new CustomUserDetails(2L, "coe@nps.edu", null, Role.COE_ADMIN, 104L, true));
        when(coeScopeGuard.hasGlobalAccess()).thenReturn(false);
        when(formQuestionRepository.saveAll(any())).thenAnswer(inv -> {
            List<FormQuestion> list = inv.getArgument(0);
            for (int i = 0; i < list.size(); i++) {
                list.get(i).setFormQuestionId((long) (i + 1));
            }
            return list;
        });

        List<FormQuestionResponse> result = surveyFormService.updateFormQuestions(10L, request);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getQuestionId()).isEqualTo(200L);
        assertThat(result.get(0).getSortOrder()).isEqualTo(1);
        assertThat(result.get(0).getIsRequired()).isFalse();
        assertThat(result.get(0).getRewordedText()).isEqualTo("Any extra thoughts?");
        assertThat(result.get(0).getEffectiveText()).isEqualTo("Any extra thoughts?");

        assertThat(result.get(1).getQuestionId()).isEqualTo(100L);
        assertThat(result.get(1).getSortOrder()).isEqualTo(2);
        assertThat(result.get(1).getIsRequired()).isTrue();
        assertThat(result.get(1).getRewordedText()).isNull();
        assertThat(result.get(1).getEffectiveText()).isEqualTo("Recommend?");
    }

    @Test
    void updateFormQuestionsRejectsInaccessibleBankForCoeAdmin() {
        SurveyForm form = SurveyForm.builder()
                .formId(10L).name("Sem 3").coeId(104L).status(FormStatus.DRAFT).build();
        QuestionBank otherBank = QuestionBank.builder().bankId(3L).coeId(101L).archived(false).build();
        Question qOther = Question.builder()
                .questionId(300L).bank(otherBank).code("Q_OTHER").text("Other CoE")
                .type(QuestionType.SHORT_TEXT).archived(false).build();

        UpdateFormQuestionsRequest request = UpdateFormQuestionsRequest.builder()
                .questions(List.of(new FormQuestionItemRequest(300L, true, null)))
                .build();

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(form));
        when(questionRepository.findAllByIdWithBank(List.of(300L))).thenReturn(List.of(qOther));
        when(coeScopeGuard.getCurrentUser())
                .thenReturn(new CustomUserDetails(2L, "coe@nps.edu", null, Role.COE_ADMIN, 104L, true));
        when(coeScopeGuard.hasGlobalAccess()).thenReturn(false);

        assertThatThrownBy(() -> surveyFormService.updateFormQuestions(10L, request))
                .isInstanceOf(ForbiddenAccessException.class)
                .hasMessageContaining("300");
    }

    @Test
    void updateFormQuestionsRejectsDuplicateMissingArchivedAndRetired() {
        SurveyForm retired = SurveyForm.builder()
                .formId(5L).name("Old").coeId(104L).status(FormStatus.RETIRED).build();
        when(surveyFormRepository.findById(5L)).thenReturn(Optional.of(retired));

        assertThatThrownBy(() -> surveyFormService.updateFormQuestions(
                5L, new UpdateFormQuestionsRequest(List.of())))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Retired");

        SurveyForm draft = SurveyForm.builder()
                .formId(10L).name("Draft").coeId(104L).status(FormStatus.DRAFT).build();
        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> surveyFormService.updateFormQuestions(
                10L, new UpdateFormQuestionsRequest(List.of(
                        new FormQuestionItemRequest(100L, true, null),
                        new FormQuestionItemRequest(100L, false, null)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duplicate");

        when(questionRepository.findAllByIdWithBank(List.of(999L))).thenReturn(List.of());
        when(coeScopeGuard.getCurrentUser())
                .thenReturn(new CustomUserDetails(1L, "super@nps.edu", null, Role.SUPER_ADMIN, null, true));
        when(coeScopeGuard.hasGlobalAccess()).thenReturn(true);

        assertThatThrownBy(() -> surveyFormService.updateFormQuestions(
                10L, new UpdateFormQuestionsRequest(List.of(new FormQuestionItemRequest(999L, true, null)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not found");

        QuestionBank activeBank = QuestionBank.builder().bankId(1L).coeId(null).archived(false).build();
        Question archivedQ = Question.builder()
                .questionId(500L).bank(activeBank).code("Q_ARC").text("Old Q")
                .type(QuestionType.SHORT_TEXT).archived(true).build();
        when(questionRepository.findAllByIdWithBank(List.of(500L))).thenReturn(List.of(archivedQ));

        assertThatThrownBy(() -> surveyFormService.updateFormQuestions(
                10L, new UpdateFormQuestionsRequest(List.of(new FormQuestionItemRequest(500L, true, null)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Archived");
    }

    @Test
    void getFormQuestionsReturnsOrderedMappings() {
        SurveyForm form = SurveyForm.builder()
                .formId(10L).name("Sem 3").coeId(104L).status(FormStatus.DRAFT).build();
        QuestionBank sharedBank = QuestionBank.builder().bankId(1L).coeId(null).archived(false).build();
        Question q1 = Question.builder()
                .questionId(100L).bank(sharedBank).code("Q_NPS").text("Recommend?")
                .type(QuestionType.LINEAR_SCALE).nps(true).archived(false).build();
        FormQuestion fq1 = FormQuestion.builder()
                .formQuestionId(11L).form(form).questionId(100L).sortOrder(1).isRequired(true).rewordedText("Rate us").build();

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(form));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(10L)).thenReturn(List.of(fq1));
        when(questionRepository.findAllByIdWithBank(List.of(100L))).thenReturn(List.of(q1));

        List<FormQuestionResponse> result = surveyFormService.getFormQuestions(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getFormQuestionId()).isEqualTo(11L);
        assertThat(result.get(0).getOriginalText()).isEqualTo("Recommend?");
        assertThat(result.get(0).getEffectiveText()).isEqualTo("Rate us");
        assertThat(result.get(0).isNps()).isTrue();
    }

    @Test
    void updateFormQuestionsAfterReleasedWaveBlocksDeletionAndEmptyClear() {
        SurveyForm active = SurveyForm.builder()
                .formId(10L).name("Sem 3").coeId(104L).status(FormStatus.ACTIVE).build();
        FormQuestion existing1 = FormQuestion.builder()
                .formQuestionId(1L).form(active).questionId(100L).sortOrder(1).isRequired(true).build();
        FormQuestion existing2 = FormQuestion.builder()
                .formQuestionId(2L).form(active).questionId(200L).sortOrder(2).isRequired(true).build();

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(active));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(10L))
                .thenReturn(List.of(existing1, existing2));
        when(formWaveStatusLookup.hasReleasedWave(10L)).thenReturn(true);

        // Removing question 200L must be blocked with 409 Conflict
        assertThatThrownBy(() -> surveyFormService.updateFormQuestions(
                10L, new UpdateFormQuestionsRequest(List.of(new FormQuestionItemRequest(100L, true, null)))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("200");

        // Clearing all questions must also be blocked with 409 Conflict
        assertThatThrownBy(() -> surveyFormService.updateFormQuestions(
                10L, new UpdateFormQuestionsRequest(List.of())))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Cannot remove existing questions");
    }

    @Test
    void updateFormQuestionsAfterReleasedWaveAllowsRewordOptionalAddAndPreservesParentLineage() {
        SurveyForm v2 = SurveyForm.builder()
                .formId(20L).name("Sem 3 v2").coeId(104L).version(2).status(FormStatus.ACTIVE).build();
        FormQuestion existing1 = FormQuestion.builder()
                .formQuestionId(11L).form(v2).questionId(100L).parentFormQuestionId(1L)
                .sortOrder(1).isRequired(true).rewordedText("Old").build();

        QuestionBank sharedBank = QuestionBank.builder().bankId(1L).coeId(null).archived(false).build();
        Question q1 = Question.builder()
                .questionId(100L).bank(sharedBank).code("Q_NPS").text("Recommend?")
                .type(QuestionType.LINEAR_SCALE).nps(true).archived(false).build();
        Question qNew = Question.builder()
                .questionId(300L).bank(sharedBank).code("Q_NEW").text("New Q")
                .type(QuestionType.SHORT_TEXT).archived(false).build();

        when(surveyFormRepository.findById(20L)).thenReturn(Optional.of(v2));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(20L)).thenReturn(List.of(existing1));
        when(formWaveStatusLookup.hasReleasedWave(20L)).thenReturn(true);
        when(questionRepository.findAllByIdWithBank(List.of(100L, 300L))).thenReturn(List.of(q1, qNew));
        when(coeScopeGuard.getCurrentUser())
                .thenReturn(new CustomUserDetails(1L, "super@nps.edu", null, Role.SUPER_ADMIN, null, true));
        when(coeScopeGuard.hasGlobalAccess()).thenReturn(true);
        when(formQuestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        List<FormQuestionResponse> result = surveyFormService.updateFormQuestions(
                20L, new UpdateFormQuestionsRequest(List.of(
                        new FormQuestionItemRequest(100L, false, "Reworded question"),
                        new FormQuestionItemRequest(300L, true, null))));

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getFormQuestionId()).isEqualTo(11L);
        assertThat(result.get(0).getQuestionId()).isEqualTo(100L);
        assertThat(result.get(0).getParentFormQuestionId()).isEqualTo(1L);
        assertThat(result.get(0).getIsRequired()).isFalse();
        assertThat(result.get(0).getRewordedText()).isEqualTo("Reworded question");
        assertThat(result.get(1).getQuestionId()).isEqualTo(300L);
        assertThat(result.get(1).getParentFormQuestionId()).isNull();
        verify(formQuestionRepository, never()).deleteByFormFormId(any());
        verify(formQuestionRepository, never()).deleteAll(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void createNewVersionCopiesFormAndMappingsWithParentLineage() {
        SurveyForm source = SurveyForm.builder()
                .formId(10L).name("Sem 3 Feedback").description("Desc")
                .coeId(104L).labTypeId(1L).academicYearId(3L).semesterId(3L)
                .version(1).status(FormStatus.ACTIVE).processingSpecJson("{\"k\":\"v\"}").build();
        FormQuestion fq1 = FormQuestion.builder()
                .formQuestionId(51L).form(source).questionId(100L).sortOrder(1)
                .isRequired(true).rewordedText("Rate us").build();
        FormQuestion fq2 = FormQuestion.builder()
                .formQuestionId(52L).form(source).questionId(200L).sortOrder(2)
                .isRequired(false).rewordedText(null).build();

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(source));
        when(coeScopeGuard.getCurrentUser())
                .thenReturn(new CustomUserDetails(1L, "super@nps.edu", null, Role.SUPER_ADMIN, null, true));
        when(appUserRepository.findById(1L))
                .thenReturn(Optional.of(AppUser.builder().userId(1L).build()));
        when(surveyFormRepository.findMaxVersionByScope(104L, 1L, 3L, 3L)).thenReturn(1);
        when(surveyFormRepository.save(any(SurveyForm.class))).thenAnswer(inv -> {
            SurveyForm saved = inv.getArgument(0);
            saved.setFormId(11L);
            return saved;
        });
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(10L))
                .thenReturn(List.of(fq1, fq2));
        when(surveyAssignmentRepository.countByIdFormId(11L)).thenReturn(0L);

        SurveyFormResponse created = surveyFormService.createNewVersion(10L);

        assertThat(created.getFormId()).isEqualTo(11L);
        assertThat(created.getVersion()).isEqualTo(2);
        assertThat(created.getStatus()).isEqualTo(FormStatus.DRAFT);
        assertThat(created.getName()).isEqualTo("Sem 3 Feedback");

        ArgumentCaptor<List<FormQuestion>> captor = ArgumentCaptor.forClass(List.class);
        verify(formQuestionRepository).saveAll(captor.capture());
        List<FormQuestion> copied = captor.getValue();
        assertThat(copied).hasSize(2);
        assertThat(copied.get(0).getParentFormQuestionId()).isEqualTo(51L);
        assertThat(copied.get(0).getQuestionId()).isEqualTo(100L);
        assertThat(copied.get(0).getRewordedText()).isEqualTo("Rate us");
        assertThat(copied.get(1).getParentFormQuestionId()).isEqualTo(52L);
        assertThat(copied.get(1).getQuestionId()).isEqualTo(200L);
        assertThat(copied.get(1).getIsRequired()).isFalse();
    }

    @Test
    void createNewVersionRejectsRetiredFormAndListVersionsReturnsNewestFirst() {
        SurveyForm retired = SurveyForm.builder()
                .formId(5L).name("Old").coeId(104L).status(FormStatus.RETIRED).build();
        when(surveyFormRepository.findById(5L)).thenReturn(Optional.of(retired));

        assertThatThrownBy(() -> surveyFormService.createNewVersion(5L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("retired");

        SurveyForm v2 = SurveyForm.builder()
                .formId(11L).name("Sem 3").coeId(104L).labTypeId(1L)
                .academicYearId(3L).semesterId(3L).version(2).status(FormStatus.DRAFT).build();
        SurveyForm v1 = SurveyForm.builder()
                .formId(10L).name("Sem 3").coeId(104L).labTypeId(1L)
                .academicYearId(3L).semesterId(3L).version(1).status(FormStatus.ACTIVE).build();
        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(v1));
        when(surveyFormRepository.findByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterIdOrderByVersionDesc(
                104L, 1L, 3L, 3L)).thenReturn(List.of(v2, v1));

        List<SurveyFormResponse> versions = surveyFormService.listFormVersions(10L);
        assertThat(versions).extracting(SurveyFormResponse::getVersion).containsExactly(2, 1);
    }
}
