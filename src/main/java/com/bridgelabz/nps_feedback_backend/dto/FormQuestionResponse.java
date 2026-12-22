package com.bridgelabz.nps_feedback_backend.dto;

import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormQuestionResponse {

    private Long formQuestionId;
    private Long formId;
    private Long questionId;
    private Long parentFormQuestionId;
    private Long bankId;
    private String code;
    private String originalText;
    private String rewordedText;
    private String effectiveText;
    private QuestionType type;
    private boolean nps;
    private Integer sortOrder;
    private Boolean isRequired;
}
