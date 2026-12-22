package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.AcademicYearDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.CoeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabTypeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.SemesterDto;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormRenderResponse;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormRenderResponse.RenderOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyFormRenderResponse.RenderQuestionDto;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.event.SurveyFormChangedEvent;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.QuestionMapper;
import com.bridgelabz.nps_feedback_backend.repository.FormQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.service.SurveyFormRenderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SurveyFormRenderServiceImpl implements SurveyFormRenderService {

    private static final Comparator<QuestionOption> OPTION_ORDER =
            Comparator.comparing(QuestionOption::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(QuestionOption::getOptionId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final SurveyFormRepository surveyFormRepository;
    private final FormQuestionRepository formQuestionRepository;
    private final QuestionRepository questionRepository;
    private final QuestionMapper questionMapper;
    private final MasterDataClient masterDataClient;
    private final CoeScopeGuard coeScopeGuard;

    private final Map<RenderCacheKey, SurveyFormRenderResponse> versionCache = new ConcurrentHashMap<>();

    @Override
    @Transactional(readOnly = true)
    public SurveyFormRenderResponse getRenderPayload(Long formId) {
        SurveyForm form = findForm(formId);
        coeScopeGuard.assertCanAccessCoe(form.getCoeId());
        return resolveOrBuild(form);
    }

    @Override
    @Transactional(readOnly = true)
    public SurveyFormRenderResponse getRenderPayloadForPublicLink(Long formId) {
        SurveyForm form = findForm(formId);
        return resolveOrBuild(form);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onSurveyFormChanged(SurveyFormChangedEvent event) {
        if (event != null) {
            evictCache(event.formId());
        }
    }

    @Override
    public void evictCache(Long formId) {
        if (formId == null) {
            return;
        }
        versionCache.keySet().removeIf(key -> formId.equals(key.formId()));
    }

    private SurveyFormRenderResponse resolveOrBuild(SurveyForm form) {
        // Only immutable non-DRAFT versions are cached by (formId, version); DRAFT previews always reflect live edits.
        if (form.getStatus() == FormStatus.DRAFT) {
            return buildRenderPayload(form);
        }
        RenderCacheKey key = new RenderCacheKey(form.getFormId(), form.getVersion());
        return versionCache.computeIfAbsent(key, ignored -> buildRenderPayload(form));
    }

    private SurveyFormRenderResponse buildRenderPayload(SurveyForm form) {
        List<FormQuestion> mappings = formQuestionRepository.findByFormFormIdOrderBySortOrderAsc(form.getFormId());
        Map<Long, Question> questionsById = loadQuestionsById(mappings);

        List<RenderQuestionDto> renderedQuestions = mappings.stream()
                .map(fq -> toRenderQuestion(fq, questionsById))
                .toList();

        String coeName = masterDataClient.getCoes().stream()
                .filter(c -> c.coeId().equals(form.getCoeId()))
                .map(CoeDto::name)
                .findFirst()
                .orElse(null);
        String labTypeName = masterDataClient.getLabTypes().stream()
                .filter(lt -> lt.labTypeId().equals(form.getLabTypeId()))
                .map(LabTypeDto::name)
                .findFirst()
                .orElse(null);
        String ayLabel = masterDataClient.getAcademicYears().stream()
                .filter(ay -> ay.academicYearId().equals(form.getAcademicYearId()))
                .map(AcademicYearDto::label)
                .findFirst()
                .orElse(null);
        String semesterName = masterDataClient.getSemesters().stream()
                .filter(s -> s.semesterId().equals(form.getSemesterId()))
                .map(SemesterDto::name)
                .findFirst()
                .orElse(null);

        return SurveyFormRenderResponse.builder()
                .formId(form.getFormId())
                .name(form.getName())
                .description(form.getDescription())
                .version(form.getVersion())
                .status(form.getStatus())
                .coeId(form.getCoeId())
                .coeName(coeName)
                .labTypeId(form.getLabTypeId())
                .labTypeName(labTypeName)
                .academicYearId(form.getAcademicYearId())
                .academicYearLabel(ayLabel)
                .semesterId(form.getSemesterId())
                .semesterName(semesterName)
                .questions(renderedQuestions)
                .build();
    }

    private Map<Long, Question> loadQuestionsById(List<FormQuestion> mappings) {
        if (mappings.isEmpty()) {
            return Map.of();
        }
        Set<Long> questionIds = mappings.stream()
                .map(FormQuestion::getQuestionId)
                .collect(Collectors.toSet());
        return questionRepository.findAllByQuestionIdInWithOptions(questionIds).stream()
                .collect(Collectors.toMap(Question::getQuestionId, Function.identity()));
    }

    private RenderQuestionDto toRenderQuestion(FormQuestion fq, Map<Long, Question> questionsById) {
        Question question = questionsById.get(fq.getQuestionId());
        if (question == null) {
            throw new BadRequestException("Mapped question not found with id: " + fq.getQuestionId());
        }

        String displayText = StringUtils.hasText(fq.getRewordedText())
                ? fq.getRewordedText().trim()
                : question.getText();

        QuestionType type = question.getType();
        ScaleConfigDto scaleConfig = type == QuestionType.LINEAR_SCALE
                ? questionMapper.toScaleConfigDto(question.getConfig())
                : null;

        List<QuestionOption> allOptions = question.getOptions() == null ? List.of() : question.getOptions();
        List<RenderOptionDto> choices = (type == QuestionType.MCQ || type == QuestionType.CHECKBOX || type == QuestionType.DROPDOWN)
                ? filterOptionsByRole(allOptions, OptionRole.CHOICE)
                : null;
        List<RenderOptionDto> gridRows = type == QuestionType.GRID
                ? filterOptionsByRole(allOptions, OptionRole.GRID_ROW)
                : null;
        List<RenderOptionDto> gridColumns = type == QuestionType.GRID
                ? filterOptionsByRole(allOptions, OptionRole.GRID_COLUMN)
                : null;

        return RenderQuestionDto.builder()
                .formQuestionId(fq.getFormQuestionId())
                .questionId(question.getQuestionId())
                .code(question.getCode())
                .text(displayText)
                .type(type)
                .required(Boolean.TRUE.equals(fq.getIsRequired()))
                .nps(question.isNps())
                .sortOrder(fq.getSortOrder())
                .scaleConfig(scaleConfig)
                .options(choices)
                .gridRows(gridRows)
                .gridColumns(gridColumns)
                .build();
    }

    private List<RenderOptionDto> filterOptionsByRole(List<QuestionOption> options, OptionRole role) {
        return options.stream()
                .filter(o -> o.getOptionRole() == role)
                .sorted(OPTION_ORDER)
                .map(o -> RenderOptionDto.builder()
                        .optionId(o.getOptionId())
                        .label(o.getLabel())
                        .value(o.getValue())
                        .sortOrder(o.getSortOrder())
                        .build())
                .toList();
    }

    private SurveyForm findForm(Long formId) {
        return surveyFormRepository.findById(formId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey form not found with id: " + formId));
    }

    private record RenderCacheKey(Long formId, Integer version) {
    }
}
