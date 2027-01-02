package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.entity.SurveyWave;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.WaveStatus;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.SurveyWaveMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyWaveRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.service.SurveyWaveService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Locale;

@Service
public class SurveyWaveServiceImpl implements SurveyWaveService {

    private static final int MAX_WAVE_NO_ATTEMPTS = 3;
    private static final String WAVE_NO_UNIQUE_CONSTRAINT = "uk_survey_wave_form_no";

    private final SurveyWaveRepository surveyWaveRepository;
    private final SurveyFormRepository surveyFormRepository;
    private final AppUserRepository appUserRepository;
    private final SurveyWaveMapper surveyWaveMapper;
    private final CoeScopeGuard coeScopeGuard;
    private final TransactionTemplate requiresNewTx;

    public SurveyWaveServiceImpl(
            SurveyWaveRepository surveyWaveRepository,
            SurveyFormRepository surveyFormRepository,
            AppUserRepository appUserRepository,
            SurveyWaveMapper surveyWaveMapper,
            CoeScopeGuard coeScopeGuard,
            PlatformTransactionManager transactionManager) {
        this.surveyWaveRepository = surveyWaveRepository;
        this.surveyFormRepository = surveyFormRepository;
        this.appUserRepository = appUserRepository;
        this.surveyWaveMapper = surveyWaveMapper;
        this.coeScopeGuard = coeScopeGuard;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public SurveyWaveResponse createWave(Long formId, CreateSurveyWaveRequest request) {
        coeScopeGuard.assertSurveyAdmin();

        if (!request.getEndAt().isAfter(request.getStartAt())) {
            throw new BadRequestException("Wave endAt must be after startAt");
        }

        Long currentUserId = coeScopeGuard.getCurrentUser().getUserId();

        for (int attempt = 1; attempt <= MAX_WAVE_NO_ATTEMPTS; attempt++) {
            try {
                return requiresNewTx.execute(status -> createWaveOnce(formId, request, currentUserId));
            } catch (DataIntegrityViolationException ex) {
                if (!isWaveNoDuplicateConflict(ex)) {
                    throw ex;
                }
                if (attempt == MAX_WAVE_NO_ATTEMPTS) {
                    throw new ConflictException(
                            "Could not allocate a unique wave number due to concurrent requests. Please try again.");
                }
            }
        }

        throw new ConflictException(
                "Could not allocate a unique wave number due to concurrent requests. Please try again.");
    }

    private SurveyWaveResponse createWaveOnce(Long formId, CreateSurveyWaveRequest request, Long currentUserId) {
        SurveyForm form = findFormOrThrow(formId);
        if (form.getStatus() != FormStatus.ACTIVE) {
            throw new BadRequestException("Waves can only be created for ACTIVE survey forms");
        }

        AppUser creator = appUserRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        int nextWaveNo = surveyWaveRepository.findMaxWaveNoByFormId(formId) + 1;
        String waveName = (request.getName() == null || request.getName().isBlank())
                ? "Wave " + nextWaveNo
                : request.getName().trim();

        SurveyWave wave = SurveyWave.builder()
                .form(form)
                .waveNo(nextWaveNo)
                .name(waveName)
                .startAt(request.getStartAt())
                .endAt(request.getEndAt())
                .status(WaveStatus.SCHEDULED)
                .createdBy(creator)
                .build();

        return surveyWaveMapper.toResponse(surveyWaveRepository.saveAndFlush(wave));
    }

    private boolean isWaveNoDuplicateConflict(DataIntegrityViolationException ex) {
        Throwable current = ex;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(WAVE_NO_UNIQUE_CONSTRAINT)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SurveyWaveResponse> listWavesByForm(Long formId) {
        SurveyForm form = findFormOrThrow(formId);
        coeScopeGuard.assertCanAccessCoe(form.getCoeId());

        return surveyWaveRepository.findByFormFormIdOrderByWaveNoAsc(formId).stream()
                .map(surveyWaveMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SurveyWaveResponse getWave(Long waveId) {
        SurveyWave wave = surveyWaveRepository.findById(waveId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey wave not found with id: " + waveId));
        coeScopeGuard.assertCanAccessCoe(wave.getForm().getCoeId());

        return surveyWaveMapper.toResponse(wave);
    }

    private SurveyForm findFormOrThrow(Long formId) {
        return surveyFormRepository.findById(formId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey form not found with id: " + formId));
    }
}
