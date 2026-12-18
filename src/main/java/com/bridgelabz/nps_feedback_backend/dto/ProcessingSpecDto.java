package com.bridgelabz.nps_feedback_backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Schema-validated processing specification stored in {@code survey_form.processing_spec_json}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProcessingSpecDto {

    @JsonAlias("form_code")
    @Size(max = 100, message = "formCode must be at most 100 characters")
    private String formCode;

    @NotEmpty(message = "Processing spec must include at least one field")
    @Valid
    private List<FieldSpec> fields;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class FieldSpec {

        @JsonAlias("form_question_id")
        private Long formQuestionId;

        @JsonAlias("question_id")
        private Long questionId;

        @JsonAlias("question_code")
        private String questionCode;

        @NotEmpty(message = "Each processing field must include at least one rule")
        @Valid
        private List<ProcessRule> process;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ProcessRule {

        private String compute;

        private String ai;

        @JsonAlias("promoter_min")
        private Integer promoterMin;

        @JsonAlias("detractor_max")
        private Integer detractorMax;

        private Integer x;

        private String value;
    }
}
