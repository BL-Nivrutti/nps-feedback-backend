package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.AcademicYearDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.CoeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabTypeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.SemesterDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormRenderResponse;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.mapper.QuestionMapper;
import com.bridgelabz.nps_feedback_backend.repository.FormQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurveyFormRenderServiceImplTest {

    @Mock
    private SurveyFormRepository surveyFormRepository;

    @Mock
    private FormQuestionRepository formQuestionRepository;

    @Mock
    private QuestionRepository questionRepository;

    @Mock
    private MasterDataClient masterDataClient;

    @Mock
    private CoeScopeGuard coeScopeGuard;

    private SurveyFormRenderServiceImpl renderService;

    @BeforeEach
    void setUp() {
        renderService = new SurveyFormRenderServiceImpl(
                surveyFormRepository,
                formQuestionRepository,
                questionRepository,
                new QuestionMapper(),
                masterDataClient,
                coeScopeGuard);
    }

    @Test
    void rendersOrderedQuestionsWithRewordedTextAndCachesPublishedVersions() {
        SurveyForm activeForm = SurveyForm.builder()
                .formId(5L)
                .name("STEP Feedback")
                .description("Share your feedback")
                .coeId(104L)
                .labTypeId(1L)
                .academicYearId(3L)
                .semesterId(3L)
                .version(1)
                .status(FormStatus.ACTIVE)
                .build();

        FormQuestion fq1 = FormQuestion.builder()
                .formQuestionId(50L).form(activeForm).questionId(100L).sortOrder(1).isRequired(true)
                .rewordedText("Reworded NPS prompt").build();
        FormQuestion fq2 = FormQuestion.builder()
                .formQuestionId(51L).form(activeForm).questionId(101L).sortOrder(2).isRequired(false).build();

        Question q1 = Question.builder()
                .questionId(100L).code("Q2_RECOMMEND").text("Original NPS prompt")
                .type(QuestionType.LINEAR_SCALE).nps(true)
                .config(new QuestionConfig(0, 10, "No", "Yes"))
                .build();
        Question q2 = Question.builder()
                .questionId(101L).code("Q5_COVERAGE").text("Checklist")
                .type(QuestionType.GRID).nps(false)
                .options(List.of(
                        QuestionOption.builder().optionId(2L).label("Row 2").optionRole(OptionRole.GRID_ROW).sortOrder(2).build(),
                        QuestionOption.builder().optionId(1L).label("Row 1").optionRole(OptionRole.GRID_ROW).sortOrder(1).build(),
                        QuestionOption.builder().optionId(3L).label("Yes").optionRole(OptionRole.GRID_COLUMN).sortOrder(1).build(),
                        QuestionOption.builder().optionId(4L).label("No").optionRole(OptionRole.GRID_COLUMN).sortOrder(2).build()
                ))
                .build();

        when(surveyFormRepository.findById(5L)).thenReturn(Optional.of(activeForm));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(5L)).thenReturn(List.of(fq1, fq2));
        when(questionRepository.findAllByQuestionIdInWithOptions(any())).thenReturn(List.of(q1, q2));
        when(masterDataClient.getCoes()).thenReturn(List.of(new CoeDto(104L, "PCCOE", "PCCOE", null, null)));
        when(masterDataClient.getLabTypes()).thenReturn(List.of(new LabTypeDto(1L, "CodingClub")));
        when(masterDataClient.getAcademicYears()).thenReturn(List.of(new AcademicYearDto(3L, "2025-29", 2025)));
        when(masterDataClient.getSemesters()).thenReturn(List.of(new SemesterDto(3L, 3, "Semester 3")));

        SurveyFormRenderResponse first = renderService.getRenderPayload(5L);
        SurveyFormRenderResponse second = renderService.getRenderPayload(5L);

        assertThat(first.getCoeName()).isEqualTo("PCCOE");
        assertThat(first.getQuestions()).hasSize(2);
        assertThat(first.getQuestions().get(0).getText()).isEqualTo("Reworded NPS prompt");
        assertThat(first.getQuestions().get(0).getScaleConfig().min()).isEqualTo(0);
        assertThat(first.getQuestions().get(1).getGridRows()).extracting("label").containsExactly("Row 1", "Row 2");
        assertThat(first.getQuestions().get(1).getGridColumns()).extracting("label").containsExactly("Yes", "No");
        assertThat(second).isSameAs(first);
        verify(formQuestionRepository, times(1)).findByFormFormIdOrderBySortOrderAsc(5L);

        renderService.evictCache(5L);
        renderService.getRenderPayload(5L);
        verify(formQuestionRepository, times(2)).findByFormFormIdOrderBySortOrderAsc(5L);
    }

    @Test
    void draftFormsAreNotCachedAndPublicLookupSkipsCoeGuard() {
        SurveyForm draftForm = SurveyForm.builder()
                .formId(6L).name("Draft Form").coeId(104L).labTypeId(1L).academicYearId(3L).semesterId(3L)
                .version(1).status(FormStatus.DRAFT).build();

        when(surveyFormRepository.findById(6L)).thenReturn(Optional.of(draftForm));
        when(formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(6L)).thenReturn(List.of());
        when(masterDataClient.getCoes()).thenReturn(List.of());
        when(masterDataClient.getLabTypes()).thenReturn(List.of());
        when(masterDataClient.getAcademicYears()).thenReturn(List.of());
        when(masterDataClient.getSemesters()).thenReturn(List.of());

        renderService.getRenderPayloadForPublicLink(6L);
        renderService.getRenderPayloadForPublicLink(6L);

        verifyNoInteractions(coeScopeGuard);
        verify(formQuestionRepository, times(2)).findByFormFormIdOrderBySortOrderAsc(6L);
    }
}
