package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Learner-ready render payload returned by {@code GET /forms/{formId}/render} (FORM-BE-08).
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SurveyFormRenderResponse {

    private Long formId;
    private String name;
    private String description;
    private Integer version;
    private FormStatus status;
    private Long coeId;
    private String coeName;
    private Long labTypeId;
    private String labTypeName;
    private Long academicYearId;
    private String academicYearLabel;
    private Long semesterId;
    private String semesterName;
    private List<RenderQuestionDto> questions;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RenderQuestionDto {
        private Long formQuestionId;
        private Long questionId;
        private String code;
        private String text;
        private QuestionType type;
        private boolean required;
        private boolean nps;
        private Integer sortOrder;
        private ScaleConfigDto scaleConfig;
        private List<RenderOptionDto> options;
        private List<RenderOptionDto> gridRows;
        private List<RenderOptionDto> gridColumns;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RenderOptionDto {
        private Long optionId;
        private String label;
        private String value;
        private Integer sortOrder;
    }
}
