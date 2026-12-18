package com.bridgelabz.nps_feedback_backend.util;

import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto;
import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto.FieldSpec;
import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto.ProcessRule;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SurveyProcessingSpecValidatorTest {

    private final SurveyProcessingSpecValidator validator = new SurveyProcessingSpecValidator();
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void validatesAndNormalizesValidStepProcessingSpecIncludingSnakeCaseAliases() throws Exception {
        String rawJson = """
                {
                  "form_code": "STEP-POST-SESSION",
                  "fields": [
                    {
                      "question_code": "Q2_RECOMMEND",
                      "process": [
                        { "compute": "nps", "promoter_min": 9, "detractor_max": 6 },
                        { "compute": "mean" },
                        { "compute": "count_gt", "x": 8 }
                      ]
                    },
                    {
                      "question_code": "Q3_LIKED",
                      "process": [ { "ai": "summarize" } ]
                    },
                    {
                      "question_code": "Q5_COVERAGE",
                      "process": [ { "compute": "percent_per_row", "value": "Yes" } ]
                    },
                    {
                      "question_code": "Q6_PACE",
                      "process": [ { "compute": "distribution" } ]
                    }
                  ]
                }
                """;

        ProcessingSpecDto input = objectMapper.readValue(rawJson, ProcessingSpecDto.class);
        List<FormQuestion> mappings = List.of(
                mapping(1L, 10L),
                mapping(2L, 11L),
                mapping(3L, 12L),
                mapping(4L, 13L)
        );
        Map<Long, Question> questions = Map.of(
                10L, Question.builder()
                        .questionId(10L)
                        .code("Q2_RECOMMEND")
                        .type(QuestionType.LINEAR_SCALE)
                        .config(new QuestionConfig(0, 10, "Low", "High"))
                        .build(),
                11L, Question.builder()
                        .questionId(11L)
                        .code("Q3_LIKED")
                        .type(QuestionType.PARAGRAPH)
                        .build(),
                12L, Question.builder()
                        .questionId(12L)
                        .code("Q5_COVERAGE")
                        .type(QuestionType.GRID)
                        .options(List.of(
                                QuestionOption.builder().label("Yes").optionRole(OptionRole.GRID_COLUMN).sortOrder(1).build(),
                                QuestionOption.builder().label("No").optionRole(OptionRole.GRID_COLUMN).sortOrder(2).build()
                        ))
                        .build(),
                13L, Question.builder()
                        .questionId(13L)
                        .code("Q6_PACE")
                        .type(QuestionType.MCQ)
                        .build()
        );

        ProcessingSpecDto normalized = validator.validateAndNormalize(input, mappings, questions);

        assertThat(normalized.getFormCode()).isEqualTo("STEP-POST-SESSION");
        assertThat(normalized.getFields()).hasSize(4);
        assertThat(normalized.getFields().get(0).getFormQuestionId()).isEqualTo(1L);
        assertThat(normalized.getFields().get(0).getQuestionId()).isEqualTo(10L);
        assertThat(normalized.getFields().get(0).getProcess().get(0).getPromoterMin()).isEqualTo(9);
    }

    @Test
    void rejectsIncompatibleComputeOrAiRuleForQuestionType() {
        List<FormQuestion> mappings = List.of(mapping(1L, 10L));
        Map<Long, Question> questions = Map.of(
                10L, Question.builder().questionId(10L).code("Q1_EMAIL").type(QuestionType.EMAIL).build()
        );

        ProcessingSpecDto invalid = ProcessingSpecDto.builder()
                .fields(List.of(FieldSpec.builder()
                        .questionCode("Q1_EMAIL")
                        .process(List.of(ProcessRule.builder().ai("summarize").build()))
                        .build()))
                .build();

        assertThatThrownBy(() -> validator.validateAndNormalize(invalid, mappings, questions))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("validation failed");
    }

    @Test
    void rejectsInvalidNpsBandsOrOutOfRangeCountGt() {
        List<FormQuestion> mappings = List.of(mapping(1L, 10L));
        Map<Long, Question> questions = Map.of(
                10L, Question.builder()
                        .questionId(10L)
                        .code("Q7_CLARITY")
                        .type(QuestionType.LINEAR_SCALE)
                        .config(new QuestionConfig(1, 5, "Low", "High"))
                        .build()
        );

        ProcessingSpecDto invalid = ProcessingSpecDto.builder()
                .fields(List.of(FieldSpec.builder()
                        .questionId(10L)
                        .process(List.of(
                                ProcessRule.builder().compute("nps").promoterMin(9).detractorMax(6).build(),
                                ProcessRule.builder().compute("count_gt").x(8).build()
                        ))
                        .build()))
                .build();

        assertThatThrownBy(() -> validator.validateAndNormalize(invalid, mappings, questions))
                .isInstanceOf(BusinessValidationException.class);
    }

    private FormQuestion mapping(Long formQuestionId, Long questionId) {
        return FormQuestion.builder()
                .formQuestionId(formQuestionId)
                .questionId(questionId)
                .sortOrder(formQuestionId.intValue())
                .build();
    }
}
