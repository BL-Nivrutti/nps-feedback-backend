package com.bridgelabz.nps_feedback_backend.util;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto;
import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto.FieldSpec;
import com.bridgelabz.nps_feedback_backend.dto.ProcessingSpecDto.ProcessRule;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.ApiErrorResponse.FieldErrorDetail;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Validates and normalizes {@link ProcessingSpecDto} against the form's mapped questions and question types.
 */
@Component
public class SurveyProcessingSpecValidator {

    private static final int DEFAULT_PROMOTER_MIN = 9;
    private static final int DEFAULT_DETRACTOR_MAX = 6;

    public ProcessingSpecDto validateAndNormalize(
            ProcessingSpecDto spec,
            List<FormQuestion> formQuestions,
            Map<Long, Question> questionsById) {
        List<FieldErrorDetail> errors = new ArrayList<>();
        if (spec == null || spec.getFields() == null || spec.getFields().isEmpty()) {
            throw new BusinessValidationException("Processing spec must include at least one field");
        }

        Set<Long> seenFormQuestionIds = new HashSet<>();
        List<FieldSpec> normalizedFields = new ArrayList<>();

        for (int i = 0; i < spec.getFields().size(); i++) {
            FieldSpec field = spec.getFields().get(i);
            String prefix = "fields[" + i + "]";

            FormQuestion matchedMapping = resolveFormQuestion(field, formQuestions, questionsById, prefix, errors);
            if (matchedMapping == null) {
                continue;
            }
            if (!seenFormQuestionIds.add(matchedMapping.getFormQuestionId())) {
                errors.add(new FieldErrorDetail(prefix, "Duplicate processing rules for the same form question"));
                continue;
            }

            Question question = questionsById.get(matchedMapping.getQuestionId());
            if (question == null) {
                errors.add(new FieldErrorDetail(prefix, "Referenced question no longer exists"));
                continue;
            }

            List<ProcessRule> normalizedRules = validateRules(field.getProcess(), question, prefix, errors);
            normalizedFields.add(FieldSpec.builder()
                    .formQuestionId(matchedMapping.getFormQuestionId())
                    .questionId(question.getQuestionId())
                    .questionCode(question.getCode())
                    .process(normalizedRules)
                    .build());
        }

        if (!errors.isEmpty()) {
            throw new BusinessValidationException("Processing spec validation failed", errors);
        }

        String normalizedFormCode = StringUtils.hasText(spec.getFormCode()) ? spec.getFormCode().trim() : null;
        return ProcessingSpecDto.builder()
                .formCode(normalizedFormCode)
                .fields(normalizedFields)
                .build();
    }

    private FormQuestion resolveFormQuestion(
            FieldSpec field,
            List<FormQuestion> formQuestions,
            Map<Long, Question> questionsById,
            String prefix,
            List<FieldErrorDetail> errors) {
        if (field.getFormQuestionId() == null && field.getQuestionId() == null && !StringUtils.hasText(field.getQuestionCode())) {
            errors.add(new FieldErrorDetail(prefix, "Provide at least one of formQuestionId, questionId, or questionCode"));
            return null;
        }

        List<FormQuestion> matches = formQuestions.stream()
                .filter(fq -> matchesIdentifier(fq, field, questionsById))
                .toList();

        if (matches.isEmpty()) {
            errors.add(new FieldErrorDetail(prefix, "Question does not match any question mapped to this form"));
            return null;
        }
        if (matches.size() > 1) {
            errors.add(new FieldErrorDetail(prefix, "Question identifier is ambiguous on this form; specify formQuestionId or questionId"));
            return null;
        }
        return matches.get(0);
    }

    private boolean matchesIdentifier(FormQuestion fq, FieldSpec field, Map<Long, Question> questionsById) {
        if (field.getFormQuestionId() != null && !field.getFormQuestionId().equals(fq.getFormQuestionId())) {
            return false;
        }
        if (field.getQuestionId() != null && !field.getQuestionId().equals(fq.getQuestionId())) {
            return false;
        }
        if (StringUtils.hasText(field.getQuestionCode())) {
            Question q = questionsById.get(fq.getQuestionId());
            return q != null && q.getCode().equalsIgnoreCase(field.getQuestionCode().trim());
        }
        return true;
    }

    private List<ProcessRule> validateRules(
            List<ProcessRule> rules,
            Question question,
            String fieldPrefix,
            List<FieldErrorDetail> errors) {
        if (rules == null || rules.isEmpty()) {
            errors.add(new FieldErrorDetail(fieldPrefix + ".process", "At least one processing rule is required"));
            return List.of();
        }

        Set<String> seenRuleKeys = new HashSet<>();
        List<ProcessRule> normalized = new ArrayList<>();

        for (int j = 0; j < rules.size(); j++) {
            ProcessRule rule = rules.get(j);
            String rulePrefix = fieldPrefix + ".process[" + j + "]";
            boolean hasCompute = StringUtils.hasText(rule.getCompute());
            boolean hasAi = StringUtils.hasText(rule.getAi());

            if (hasCompute == hasAi) {
                errors.add(new FieldErrorDetail(rulePrefix, "Rule must specify exactly one of 'compute' or 'ai'"));
                continue;
            }

            if (hasCompute) {
                String compute = rule.getCompute().trim().toLowerCase(Locale.ROOT);
                if (!seenRuleKeys.add("compute:" + compute)) {
                    errors.add(new FieldErrorDetail(rulePrefix + ".compute", "Duplicate compute rule '" + compute + "' on field"));
                    continue;
                }
                ProcessRule validated = validateComputeRule(compute, rule, question, rulePrefix, errors);
                if (validated != null) {
                    normalized.add(validated);
                }
            } else {
                String ai = rule.getAi().trim().toLowerCase(Locale.ROOT);
                if (!seenRuleKeys.add("ai:" + ai)) {
                    errors.add(new FieldErrorDetail(rulePrefix + ".ai", "Duplicate ai rule '" + ai + "' on field"));
                    continue;
                }
                ProcessRule validated = validateAiRule(ai, question, rulePrefix, errors);
                if (validated != null) {
                    normalized.add(validated);
                }
            }
        }
        return normalized;
    }

    private ProcessRule validateComputeRule(
            String compute,
            ProcessRule rule,
            Question question,
            String rulePrefix,
            List<FieldErrorDetail> errors) {
        QuestionType type = question.getType();
        return switch (compute) {
            case "nps" -> validateNpsRule(rule, question, rulePrefix, errors);
            case "mean" -> {
                if (type != QuestionType.LINEAR_SCALE) {
                    errors.add(new FieldErrorDetail(rulePrefix + ".compute", "'mean' is only valid for LINEAR_SCALE questions"));
                    yield null;
                }
                yield ProcessRule.builder().compute("mean").build();
            }
            case "count_gt" -> validateCountGtRule(rule, question, rulePrefix, errors);
            case "percent_per_row" -> validatePercentPerRowRule(rule, question, rulePrefix, errors);
            case "distribution" -> {
                if (type != QuestionType.MCQ && type != QuestionType.CHECKBOX && type != QuestionType.DROPDOWN) {
                    errors.add(new FieldErrorDetail(rulePrefix + ".compute", "'distribution' is only valid for MCQ, CHECKBOX, or DROPDOWN questions"));
                    yield null;
                }
                yield ProcessRule.builder().compute("distribution").build();
            }
            default -> {
                errors.add(new FieldErrorDetail(rulePrefix + ".compute", "Unsupported compute type: " + compute));
                yield null;
            }
        };
    }

    private ProcessRule validateNpsRule(
            ProcessRule rule,
            Question question,
            String rulePrefix,
            List<FieldErrorDetail> errors) {
        if (question.getType() != QuestionType.LINEAR_SCALE) {
            errors.add(new FieldErrorDetail(rulePrefix + ".compute", "'nps' is only valid for LINEAR_SCALE questions"));
            return null;
        }
        int min = scaleMin(question);
        int max = scaleMax(question);
        int promoterMin = rule.getPromoterMin() != null ? rule.getPromoterMin() : DEFAULT_PROMOTER_MIN;
        int detractorMax = rule.getDetractorMax() != null ? rule.getDetractorMax() : DEFAULT_DETRACTOR_MAX;

        if (detractorMax < min || promoterMin > max || detractorMax >= promoterMin) {
            errors.add(new FieldErrorDetail(
                    rulePrefix,
                    "NPS bands must satisfy scaleMin (" + min + ") <= detractorMax < promoterMin <= scaleMax (" + max + ")"));
            return null;
        }
        return ProcessRule.builder()
                .compute("nps")
                .promoterMin(promoterMin)
                .detractorMax(detractorMax)
                .build();
    }

    private ProcessRule validateCountGtRule(
            ProcessRule rule,
            Question question,
            String rulePrefix,
            List<FieldErrorDetail> errors) {
        if (question.getType() != QuestionType.LINEAR_SCALE) {
            errors.add(new FieldErrorDetail(rulePrefix + ".compute", "'count_gt' is only valid for LINEAR_SCALE questions"));
            return null;
        }
        if (rule.getX() == null) {
            errors.add(new FieldErrorDetail(rulePrefix + ".x", "'x' threshold is required for 'count_gt'"));
            return null;
        }
        int min = scaleMin(question);
        int max = scaleMax(question);
        if (rule.getX() < min || rule.getX() > max) {
            errors.add(new FieldErrorDetail(rulePrefix + ".x", "'x' must be between " + min + " and " + max));
            return null;
        }
        return ProcessRule.builder()
                .compute("count_gt")
                .x(rule.getX())
                .build();
    }

    private ProcessRule validatePercentPerRowRule(
            ProcessRule rule,
            Question question,
            String rulePrefix,
            List<FieldErrorDetail> errors) {
        if (question.getType() != QuestionType.GRID) {
            errors.add(new FieldErrorDetail(rulePrefix + ".compute", "'percent_per_row' is only valid for GRID questions"));
            return null;
        }
        String targetValue = StringUtils.hasText(rule.getValue()) ? rule.getValue().trim() : null;
        if (targetValue != null) {
            List<QuestionOption> cols = question.getOptions() == null ? List.of() : question.getOptions().stream()
                    .filter(o -> o.getOptionRole() == OptionRole.GRID_COLUMN)
                    .toList();
            boolean matchesColumn = cols.stream().anyMatch(col ->
                    col.getLabel().equalsIgnoreCase(targetValue)
                            || (col.getValue() != null && col.getValue().equalsIgnoreCase(targetValue)));
            if (!matchesColumn) {
                errors.add(new FieldErrorDetail(rulePrefix + ".value", "'value' must match one of the GRID question's columns"));
                return null;
            }
        }
        return ProcessRule.builder()
                .compute("percent_per_row")
                .value(targetValue)
                .build();
    }

    private ProcessRule validateAiRule(
            String ai,
            Question question,
            String rulePrefix,
            List<FieldErrorDetail> errors) {
        if (!"summarize".equals(ai)) {
            errors.add(new FieldErrorDetail(rulePrefix + ".ai", "Unsupported AI rule: " + ai));
            return null;
        }
        if (question.getType() != QuestionType.PARAGRAPH && question.getType() != QuestionType.SHORT_TEXT) {
            errors.add(new FieldErrorDetail(rulePrefix + ".ai", "'summarize' is only valid for PARAGRAPH or SHORT_TEXT questions"));
            return null;
        }
        return ProcessRule.builder().ai("summarize").build();
    }

    private int scaleMin(Question question) {
        QuestionConfig config = question.getConfig();
        return config != null && config.getMin() != null ? config.getMin() : QuestionBankConstants.DEFAULT_NPS_MIN;
    }

    private int scaleMax(Question question) {
        QuestionConfig config = question.getConfig();
        return config != null && config.getMax() != null ? config.getMax() : QuestionBankConstants.DEFAULT_NPS_MAX;
    }
}
