package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveLabResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveReleaseResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignment;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.entity.SurveyWave;
import com.bridgelabz.nps_feedback_backend.entity.WaveLab;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.WaveStatus;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.SurveyWaveMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyWaveRepository;
import com.bridgelabz.nps_feedback_backend.repository.WaveLabRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.service.SurveyWaveService;
import com.bridgelabz.nps_feedback_backend.util.LinkTokenGenerator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class SurveyWaveServiceImpl implements SurveyWaveService {

    private static final int MAX_WAVE_NO_ATTEMPTS = 3;
    private static final int MAX_TOKEN_ATTEMPTS = 5;
    private static final String WAVE_NO_UNIQUE_CONSTRAINT = "uk_survey_wave_form_no";
    private static final String WAVE_LAB_TOKEN_CONSTRAINT = "uk_wave_lab_token";
    private static final String WAVE_LAB_PAIR_CONSTRAINT = "uk_wave_lab_wave_lab";

    private final SurveyWaveRepository surveyWaveRepository;
    private final SurveyFormRepository surveyFormRepository;
    private final SurveyAssignmentRepository surveyAssignmentRepository;
    private final WaveLabRepository waveLabRepository;
    private final AppUserRepository appUserRepository;
    private final SurveyWaveMapper surveyWaveMapper;
    private final LinkTokenGenerator linkTokenGenerator;
    private final CoeScopeGuard coeScopeGuard;
    private final TransactionTemplate requiresNewTx;

    public SurveyWaveServiceImpl(
            SurveyWaveRepository surveyWaveRepository,
            SurveyFormRepository surveyFormRepository,
            SurveyAssignmentRepository surveyAssignmentRepository,
            WaveLabRepository waveLabRepository,
            AppUserRepository appUserRepository,
            SurveyWaveMapper surveyWaveMapper,
            LinkTokenGenerator linkTokenGenerator,
            CoeScopeGuard coeScopeGuard,
            PlatformTransactionManager transactionManager) {
        this.surveyWaveRepository = surveyWaveRepository;
        this.surveyFormRepository = surveyFormRepository;
        this.surveyAssignmentRepository = surveyAssignmentRepository;
        this.waveLabRepository = waveLabRepository;
        this.appUserRepository = appUserRepository;
        this.surveyWaveMapper = surveyWaveMapper;
        this.linkTokenGenerator = linkTokenGenerator;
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
                if (!hasConstraintViolation(ex, WAVE_NO_UNIQUE_CONSTRAINT)) {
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

    @Override
    public WaveReleaseResponse releaseWave(Long waveId) {
        coeScopeGuard.assertSurveyAdmin();
        Long currentUserId = coeScopeGuard.getCurrentUser().getUserId();

        for (int attempt = 1; attempt <= MAX_TOKEN_ATTEMPTS; attempt++) {
            try {
                return requiresNewTx.execute(status -> releaseWaveOnce(waveId, currentUserId));
            } catch (DataIntegrityViolationException ex) {
                if (hasConstraintViolation(ex, WAVE_LAB_PAIR_CONSTRAINT)) {
                    throw new ConflictException(
                            "Wave release is already in progress or completed due to concurrent requests.");
                }
                if (!hasConstraintViolation(ex, WAVE_LAB_TOKEN_CONSTRAINT)) {
                    throw ex;
                }
                if (attempt == MAX_TOKEN_ATTEMPTS) {
                    throw new ConflictException(
                            "Could not generate unique lab link tokens after " + MAX_TOKEN_ATTEMPTS + " attempts.");
                }
            }
        }

        throw new ConflictException(
                "Could not generate unique lab link tokens after " + MAX_TOKEN_ATTEMPTS + " attempts.");
    }

    private WaveReleaseResponse releaseWaveOnce(Long waveId, Long currentUserId) {
        SurveyWave wave = findWaveOrThrow(waveId);
        if (wave.getStatus() != WaveStatus.SCHEDULED) {
            throw new BadRequestException("Only SCHEDULED waves can be released");
        }
        if (wave.getForm().getStatus() != FormStatus.ACTIVE) {
            throw new BadRequestException("Wave can only be released for an ACTIVE survey form");
        }

        List<SurveyAssignment> assignments =
                surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(wave.getForm().getFormId());
        if (assignments.isEmpty()) {
            throw new BadRequestException(
                    "Cannot release wave: no labs are assigned to this survey form");
        }

        AppUser releaser = appUserRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        Map<Long, WaveLab> existingByLabId = new HashMap<>();
        Set<String> usedTokens = new HashSet<>();
        for (WaveLab existing : waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(waveId)) {
            existingByLabId.put(existing.getLabId(), existing);
            usedTokens.add(existing.getLinkToken());
        }

        List<WaveLab> toCreate = new ArrayList<>();
        List<WaveLab> existingToReturn = new ArrayList<>();
        for (SurveyAssignment assignment : assignments) {
            Long labId = assignment.getId().getLabId();
            WaveLab existing = existingByLabId.get(labId);
            if (existing != null) {
                existingToReturn.add(existing);
            } else {
                String token = nextUniqueBatchToken(usedTokens);
                toCreate.add(WaveLab.builder()
                        .wave(wave)
                        .labId(labId)
                        .linkToken(token)
                        .active(true)
                        .build());
            }
        }

        List<WaveLab> savedNew = toCreate.isEmpty()
                ? List.of()
                : waveLabRepository.saveAllAndFlush(toCreate);

        wave.setStatus(WaveStatus.ACTIVE);
        wave.setStartedBy(releaser);
        wave.setStartedAt(Instant.now());
        SurveyWaveResponse releasedWave = surveyWaveMapper.toResponse(surveyWaveRepository.saveAndFlush(wave));

        List<WaveLabResponse> labLinks = new ArrayList<>(existingToReturn.size() + savedNew.size());
        for (WaveLab wl : existingToReturn) {
            labLinks.add(toWaveLabResponse(wl));
        }
        for (WaveLab wl : savedNew) {
            labLinks.add(toWaveLabResponse(wl));
        }
        labLinks.sort((a, b) -> Long.compare(a.getLabId(), b.getLabId()));

        return WaveReleaseResponse.builder()
                .wave(releasedWave)
                .generatedLabLinks(savedNew.size())
                .existingLabLinks(existingToReturn.size())
                .labLinks(labLinks)
                .build();
    }

    private String nextUniqueBatchToken(Set<String> usedTokens) {
        String token;
        do {
            token = linkTokenGenerator.generateToken();
        } while (!usedTokens.add(token));
        return token;
    }

    private WaveLabResponse toWaveLabResponse(WaveLab waveLab) {
        return WaveLabResponse.builder()
                .waveLabId(waveLab.getWaveLabId())
                .waveId(waveLab.getWave().getWaveId())
                .labId(waveLab.getLabId())
                .linkToken(waveLab.getLinkToken())
                .active(waveLab.isActive())
                .disabledAt(waveLab.getDisabledAt())
                .createdAt(waveLab.getCreatedAt())
                .build();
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

    private boolean hasConstraintViolation(DataIntegrityViolationException ex, String constraintName) {
        Throwable current = ex;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(constraintName)) {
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
        SurveyWave wave = findWaveOrThrow(waveId);
        coeScopeGuard.assertCanAccessCoe(wave.getForm().getCoeId());

        return surveyWaveMapper.toResponse(wave);
    }

    private SurveyForm findFormOrThrow(Long formId) {
        return surveyFormRepository.findById(formId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey form not found with id: " + formId));
    }

    private SurveyWave findWaveOrThrow(Long waveId) {
        return surveyWaveRepository.findById(waveId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey wave not found with id: " + waveId));
    }
}
