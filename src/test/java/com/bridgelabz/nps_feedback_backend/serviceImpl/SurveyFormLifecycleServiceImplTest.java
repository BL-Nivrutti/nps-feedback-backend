package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.SurveyFormResponse;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.event.SurveyFormChangedEvent;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.mapper.SurveyFormMapper;
import com.bridgelabz.nps_feedback_backend.repository.FormQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurveyFormLifecycleServiceImplTest {

    @Mock
    private SurveyFormRepository surveyFormRepository;

    @Mock
    private FormQuestionRepository formQuestionRepository;

    @Mock
    private QuestionRepository questionRepository;

    @Mock
    private SurveyAssignmentRepository surveyAssignmentRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private CoeScopeGuard coeScopeGuard;

    private SurveyFormLifecycleServiceImpl lifecycleService;

    @BeforeEach
    void setUp() {
        SurveyFormMapper mapper = new SurveyFormMapper(surveyAssignmentRepository);
        lifecycleService = new SurveyFormLifecycleServiceImpl(
                surveyFormRepository,
                formQuestionRepository,
                questionRepository,
                mapper,
                eventPublisher,
                coeScopeGuard);
    }

    @Test
    void publishFormTransitionsDraftToActiveAndRetiresPriorActiveVersionInScope() {
        SurveyForm v1Active = form(1L, 104L, 1, FormStatus.ACTIVE);
        SurveyForm v2Draft = form(2L, 104L, 2, FormStatus.DRAFT);

        when(surveyFormRepository.findById(2L)).thenReturn(Optional.of(v2Draft));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(2L)).thenReturn(List.of(
                FormQuestion.builder().formQuestionId(10L).form(v2Draft).questionId(100L).sortOrder(1).build(),
                FormQuestion.builder().formQuestionId(11L).form(v2Draft).questionId(101L).sortOrder(2).build()
        ));
        when(questionRepository.findAllById(any())).thenReturn(List.of(
                Question.builder().questionId(100L).type(QuestionType.LINEAR_SCALE).nps(true).build(),
                Question.builder().questionId(101L).type(QuestionType.PARAGRAPH).nps(false).build()
        ));
        when(surveyFormRepository.findAllByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterIdAndStatus(
                104L, 1L, 3L, 3L, FormStatus.ACTIVE)).thenReturn(List.of(v1Active));
        when(surveyFormRepository.save(any(SurveyForm.class))).thenAnswer(inv -> inv.getArgument(0));
        when(surveyAssignmentRepository.countByIdFormId(2L)).thenReturn(0L);

        SurveyFormResponse response = lifecycleService.publishForm(2L, true);

        assertThat(response.getStatus()).isEqualTo(FormStatus.ACTIVE);
        assertThat(v1Active.getStatus()).isEqualTo(FormStatus.RETIRED);
        verify(eventPublisher).publishEvent(new SurveyFormChangedEvent(1L));
        verify(eventPublisher).publishEvent(new SurveyFormChangedEvent(2L));
    }

    @Test
    void publishFormRejectsEmptyForm() {
        SurveyForm draft = form(1L, 104L, 1, FormStatus.DRAFT);
        when(surveyFormRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> lifecycleService.publishForm(1L, true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("at least one question");
    }

    @Test
    void publishFormRejectsMissingOrMultipleNpsWhenRequired() {
        SurveyForm draft = form(1L, 104L, 1, FormStatus.DRAFT);
        when(surveyFormRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(1L)).thenReturn(List.of(
                FormQuestion.builder().formQuestionId(10L).form(draft).questionId(100L).sortOrder(1).build()
        ));
        when(questionRepository.findAllById(any())).thenReturn(List.of(
                Question.builder().questionId(100L).type(QuestionType.PARAGRAPH).nps(false).build()
        ));

        assertThatThrownBy(() -> lifecycleService.publishForm(1L, true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("exactly one NPS");
    }

    @Test
    void publishFormAllowsNoNpsWhenOverrideIsFalse() {
        SurveyForm draft = form(1L, 104L, 1, FormStatus.DRAFT);
        when(surveyFormRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(1L)).thenReturn(List.of(
                FormQuestion.builder().formQuestionId(10L).form(draft).questionId(100L).sortOrder(1).build()
        ));
        when(questionRepository.findAllById(any())).thenReturn(List.of(
                Question.builder().questionId(100L).type(QuestionType.PARAGRAPH).nps(false).build()
        ));
        when(surveyFormRepository.findAllByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterIdAndStatus(
                104L, 1L, 3L, 3L, FormStatus.ACTIVE)).thenReturn(List.of());
        when(surveyFormRepository.save(any(SurveyForm.class))).thenAnswer(inv -> inv.getArgument(0));

        SurveyFormResponse response = lifecycleService.publishForm(1L, false);

        assertThat(response.getStatus()).isEqualTo(FormStatus.ACTIVE);
    }

    @Test
    void retireFormTransitionsActiveToRetiredAndBlocksDraft() {
        SurveyForm active = form(1L, 104L, 1, FormStatus.ACTIVE);
        when(surveyFormRepository.findById(1L)).thenReturn(Optional.of(active));
        when(surveyFormRepository.save(any(SurveyForm.class))).thenAnswer(inv -> inv.getArgument(0));

        SurveyFormResponse response = lifecycleService.retireForm(1L);
        assertThat(response.getStatus()).isEqualTo(FormStatus.RETIRED);
        verify(eventPublisher).publishEvent(new SurveyFormChangedEvent(1L));

        SurveyForm draft = form(2L, 104L, 1, FormStatus.DRAFT);
        when(surveyFormRepository.findById(2L)).thenReturn(Optional.of(draft));
        assertThatThrownBy(() -> lifecycleService.retireForm(2L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only ACTIVE");
    }

    @Test
    void publishFormEnforcesCoeScope() {
        SurveyForm draft = form(1L, 101L, 1, FormStatus.DRAFT);
        when(surveyFormRepository.findById(1L)).thenReturn(Optional.of(draft));
        doThrow(new ForbiddenAccessException("Access denied")).when(coeScopeGuard).assertCanAccessCoe(101L);

        assertThatThrownBy(() -> lifecycleService.publishForm(1L, true))
                .isInstanceOf(ForbiddenAccessException.class);
    }

    private SurveyForm form(Long formId, Long coeId, int version, FormStatus status) {
        return SurveyForm.builder()
                .formId(formId)
                .name("STEP Form")
                .coeId(coeId)
                .labTypeId(1L)
                .academicYearId(3L)
                .semesterId(3L)
                .version(version)
                .status(status)
                .build();
    }
}
