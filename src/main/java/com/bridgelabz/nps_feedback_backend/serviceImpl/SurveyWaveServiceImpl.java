package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.InvitationGenerationResponse;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LearnerDto;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveInvitationAdminResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveLabLinkAdminResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveLabResponse;
import com.bridgelabz.nps_feedback_backend.dto.WaveReleaseResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignment;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.entity.SurveyInvitation;
import com.bridgelabz.nps_feedback_backend.entity.SurveyWave;
import com.bridgelabz.nps_feedback_backend.entity.WaveLab;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.InvitationDeliveryStatus;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.enums.WaveStatus;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.SurveyWaveMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyAssignmentRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyInvitationRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyResponseRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyWaveRepository;
import com.bridgelabz.nps_feedback_backend.repository.WaveLabRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.service.SurveyWaveService;
import com.bridgelabz.nps_feedback_backend.util.LinkTokenGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(SurveyWaveServiceImpl.class);
    private static final int MAX_WAVE_NO_ATTEMPTS = 3;
    private static final int MAX_TOKEN_ATTEMPTS = 5;
    private static final String WAVE_NO_UNIQUE_CONSTRAINT = "uk_survey_wave_form_no";
    private static final String WAVE_LAB_TOKEN_CONSTRAINT = "uk_wave_lab_token";
    private static final String WAVE_LAB_PAIR_CONSTRAINT = "uk_wave_lab_wave_lab";
    private static final String INVITATION_TOKEN_CONSTRAINT = "uk_survey_invitation_token";
    private static final String INVITATION_TOKEN_HASH_CONSTRAINT = "uk_survey_invitation_token_hash";
    private static final String INVITATION_WAVE_LEARNER_CONSTRAINT = "uk_survey_invitation_wave_learner";

    private final SurveyWaveRepository surveyWaveRepository;
    private final SurveyFormRepository surveyFormRepository;
    private final SurveyAssignmentRepository surveyAssignmentRepository;
    private final WaveLabRepository waveLabRepository;
    private final SurveyInvitationRepository surveyInvitationRepository;
    private final SurveyResponseRepository surveyResponseRepository;
    private final MasterDataClient masterDataClient;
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
            SurveyInvitationRepository surveyInvitationRepository,
            SurveyResponseRepository surveyResponseRepository,
            MasterDataClient masterDataClient,
            AppUserRepository appUserRepository,
            SurveyWaveMapper surveyWaveMapper,
            LinkTokenGenerator linkTokenGenerator,
            CoeScopeGuard coeScopeGuard,
            PlatformTransactionManager transactionManager) {
        this.surveyWaveRepository = surveyWaveRepository;
        this.surveyFormRepository = surveyFormRepository;
        this.surveyAssignmentRepository = surveyAssignmentRepository;
        this.waveLabRepository = waveLabRepository;
        this.surveyInvitationRepository = surveyInvitationRepository;
        this.surveyResponseRepository = surveyResponseRepository;
        this.masterDataClient = masterDataClient;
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
                if (hasConstraintViolation(ex, WAVE_LAB_PAIR_CONSTRAINT)
                        || hasConstraintViolation(ex, INVITATION_WAVE_LEARNER_CONSTRAINT)) {
                    throw new ConflictException(
                            "Wave release is already in progress or completed due to concurrent requests.");
                }
                if (!hasTokenCollision(ex)) {
                    throw ex;
                }
                if (attempt == MAX_TOKEN_ATTEMPTS) {
                    throw new ConflictException(
                            "Could not generate unique link tokens after " + MAX_TOKEN_ATTEMPTS + " attempts.");
                }
            }
        }

        throw new ConflictException(
                "Could not generate unique link tokens after " + MAX_TOKEN_ATTEMPTS + " attempts.");
    }

    @Override
    public InvitationGenerationResponse generateInvitations(Long waveId) {
        coeScopeGuard.assertSurveyAdmin();

        for (int attempt = 1; attempt <= MAX_TOKEN_ATTEMPTS; attempt++) {
            try {
                return requiresNewTx.execute(status -> generateInvitationsOnce(waveId));
            } catch (DataIntegrityViolationException ex) {
                if (hasConstraintViolation(ex, INVITATION_WAVE_LEARNER_CONSTRAINT)) {
                    throw new ConflictException(
                            "Invitation generation conflicted with a concurrent request. Please retry.");
                }
                if (!hasTokenCollision(ex)) {
                    throw ex;
                }
                if (attempt == MAX_TOKEN_ATTEMPTS) {
                    throw new ConflictException(
                            "Could not generate unique invitation tokens after " + MAX_TOKEN_ATTEMPTS + " attempts.");
                }
            }
        }

        throw new ConflictException(
                "Could not generate unique invitation tokens after " + MAX_TOKEN_ATTEMPTS + " attempts.");
    }

    private boolean hasTokenCollision(DataIntegrityViolationException ex) {
        return hasConstraintViolation(ex, WAVE_LAB_TOKEN_CONSTRAINT)
                || hasConstraintViolation(ex, INVITATION_TOKEN_CONSTRAINT)
                || hasConstraintViolation(ex, INVITATION_TOKEN_HASH_CONSTRAINT);
    }

    private InvitationGenerationResponse generateInvitationsOnce(Long waveId) {
        SurveyWave wave = findWaveOrThrow(waveId);
        if (wave.getStatus() != WaveStatus.ACTIVE && wave.getStatus() != WaveStatus.ON_HOLD) {
            throw new BadRequestException("Personal invitations can only be generated for ACTIVE or ON_HOLD waves");
        }

        List<Long> labIds = waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(waveId).stream()
                .map(WaveLab::getLabId)
                .toList();
        if (labIds.isEmpty()) {
            throw new BadRequestException("No labs are attached to this wave");
        }

        return generateInvitationsForLabs(wave, labIds);
    }

    private InvitationGenerationResponse generateInvitationsForLabs(SurveyWave wave, List<Long> labIds) {
        Long waveId = wave.getWaveId();
        List<SurveyInvitation> existingInvitations =
                surveyInvitationRepository.findByWaveWaveIdOrderByInvitationIdAsc(waveId);

        Set<String> seenLearnerIds = new HashSet<>();
        Set<String> existingLearnerIds = new HashSet<>();
        Set<String> countedExistingLearnerIds = new HashSet<>();
        Set<String> usedTokens = new HashSet<>();
        Set<String> usedTokenHashes = new HashSet<>();
        for (SurveyInvitation existing : existingInvitations) {
            existingLearnerIds.add(existing.getLearnerId());
            seenLearnerIds.add(existing.getLearnerId());
            if (existing.getToken() != null) {
                usedTokens.add(existing.getToken());
            }
            if (existing.getTokenHash() != null) {
                usedTokenHashes.add(existing.getTokenHash());
            }
        }

        List<SurveyInvitation> toCreate = new ArrayList<>();
        int existingMatched = 0;
        int skippedDuplicates = 0;
        int skippedInvalidLearners = 0;

        for (Long labId : labIds) {
            List<LearnerDto> learners = masterDataClient.getLearnersByLab(labId);
            if (learners == null || learners.isEmpty()) {
                continue;
            }
            for (LearnerDto learner : learners) {
                if (learner == null || isBlank(learner.learnerId()) || isBlank(learner.email())) {
                    skippedInvalidLearners++;
                    continue;
                }
                String learnerId = learner.learnerId().trim();
                if (existingLearnerIds.contains(learnerId)) {
                    if (countedExistingLearnerIds.add(learnerId)) {
                        existingMatched++;
                    } else {
                        skippedDuplicates++;
                    }
                    continue;
                }
                if (!seenLearnerIds.add(learnerId)) {
                    skippedDuplicates++;
                    continue;
                }

                String token = nextUniqueBatchToken(usedTokens);
                String tokenHash = linkTokenGenerator.hashToken(token);
                while (!usedTokenHashes.add(tokenHash)) {
                    token = nextUniqueBatchToken(usedTokens);
                    tokenHash = linkTokenGenerator.hashToken(token);
                }

                toCreate.add(SurveyInvitation.builder()
                        .wave(wave)
                        .labId(labId)
                        .learnerId(learnerId)
                        .learnerName(isBlank(learner.name()) ? null : learner.name().trim())
                        .learnerEmail(learner.email().trim())
                        .token(token)
                        .tokenHash(tokenHash)
                        .active(true)
                        .deliveryStatus(InvitationDeliveryStatus.NOT_SENT)
                        .build());
            }
        }

        if (skippedInvalidLearners > 0) {
            log.warn("Wave {}: skipped {} learner(s) due to missing learnerId or email", waveId, skippedInvalidLearners);
        }

        if (!toCreate.isEmpty()) {
            surveyInvitationRepository.saveAllAndFlush(toCreate);
        }

        return InvitationGenerationResponse.builder()
                .waveId(waveId)
                .generatedInvitations(toCreate.size())
                .existingInvitations(existingMatched)
                .skippedDuplicates(skippedDuplicates)
                .skippedInvalidLearners(skippedInvalidLearners)
                .totalInvitations(existingInvitations.size() + toCreate.size())
                .build();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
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

        List<Long> assignedLabIds = assignments.stream()
                .map(a -> a.getId().getLabId())
                .toList();
        InvitationGenerationResponse invitationResult = generateInvitationsForLabs(wave, assignedLabIds);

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
                .generatedInvitations(invitationResult.getGeneratedInvitations())
                .existingInvitations(invitationResult.getExistingInvitations())
                .skippedDuplicates(invitationResult.getSkippedDuplicates())
                .skippedInvalidLearners(invitationResult.getSkippedInvalidLearners())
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

    @Override
    @Transactional(readOnly = true)
    public List<WaveLabLinkAdminResponse> listWaveLabLinks(Long waveId) {
        SurveyWave wave = findWaveOrThrow(waveId);
        coeScopeGuard.assertCanAccessCoe(wave.getForm().getCoeId());

        List<WaveLab> waveLabs = waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(waveId);
        if (waveLabs.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> responseCountsByLab = new HashMap<>();
        for (Object[] row : surveyResponseRepository.countResponsesGroupedByLab(waveId)) {
            responseCountsByLab.put((Long) row[0], ((Number) row[1]).longValue());
        }

        Map<Long, Long> invitedCountsByLab = new HashMap<>();
        Map<Long, Long> respondedCountsByLab = new HashMap<>();
        for (Object[] row : surveyInvitationRepository.countInvitationsAndRespondedGroupedByLab(waveId)) {
            Long labId = (Long) row[0];
            invitedCountsByLab.put(labId, row[1] == null ? 0L : ((Number) row[1]).longValue());
            respondedCountsByLab.put(labId, row[2] == null ? 0L : ((Number) row[2]).longValue());
        }

        Map<Long, String> labCodesById = loadLabCodes(wave.getForm());

        return waveLabs.stream()
                .map(wl -> WaveLabLinkAdminResponse.builder()
                        .waveLabId(wl.getWaveLabId())
                        .waveId(waveId)
                        .labId(wl.getLabId())
                        .labCode(labCodesById.getOrDefault(wl.getLabId(), "Lab #" + wl.getLabId()))
                        .linkToken(wl.getLinkToken())
                        .active(wl.isActive())
                        .disabledAt(wl.getDisabledAt())
                        .invitedCount(invitedCountsByLab.getOrDefault(wl.getLabId(), 0L))
                        .respondedCount(respondedCountsByLab.getOrDefault(wl.getLabId(), 0L))
                        .responseCount(responseCountsByLab.getOrDefault(wl.getLabId(), 0L))
                        .createdAt(wl.getCreatedAt())
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WaveInvitationAdminResponse> listLabInvitations(Long waveId, Long labId) {
        SurveyWave wave = findWaveOrThrow(waveId);
        coeScopeGuard.assertCanAccessCoe(wave.getForm().getCoeId());

        waveLabRepository.findByWaveWaveIdAndLabId(waveId, labId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lab " + labId + " is not attached to wave " + waveId));

        // Per UC-01 / UC-05: raw personal submission tokens are visible only to SURVEY_ADMIN.
        boolean includeToken = coeScopeGuard.getCurrentUser().getRole() == Role.SURVEY_ADMIN;
        String labCode = loadLabCodes(wave.getForm()).getOrDefault(labId, "Lab #" + labId);

        return surveyInvitationRepository.findByWaveWaveIdAndLabIdOrderByInvitationIdAsc(waveId, labId).stream()
                .map(inv -> toInvitationAdminResponse(inv, labCode, includeToken))
                .toList();
    }

    @Override
    public WaveLabResponse regenerateLabLink(Long waveId, Long labId) {
        coeScopeGuard.assertSurveyAdmin();

        for (int attempt = 1; attempt <= MAX_TOKEN_ATTEMPTS; attempt++) {
            try {
                return requiresNewTx.execute(status -> {
                    WaveLab waveLab = waveLabRepository.findByWaveWaveIdAndLabId(waveId, labId)
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "Lab link not found for wave " + waveId + " and lab " + labId));
                    waveLab.setLinkToken(linkTokenGenerator.generateToken());
                    waveLab.setActive(true);
                    waveLab.setDisabledAt(null);
                    return toWaveLabResponse(waveLabRepository.saveAndFlush(waveLab));
                });
            } catch (DataIntegrityViolationException ex) {
                if (!hasConstraintViolation(ex, WAVE_LAB_TOKEN_CONSTRAINT)) {
                    throw ex;
                }
                if (attempt == MAX_TOKEN_ATTEMPTS) {
                    throw new ConflictException(
                            "Could not generate a unique lab link token after " + MAX_TOKEN_ATTEMPTS + " attempts.");
                }
            }
        }

        throw new ConflictException(
                "Could not generate a unique lab link token after " + MAX_TOKEN_ATTEMPTS + " attempts.");
    }

    @Override
    @Transactional
    public WaveLabResponse disableLabLink(Long waveId, Long labId) {
        coeScopeGuard.assertSurveyAdmin();

        WaveLab waveLab = waveLabRepository.findByWaveWaveIdAndLabId(waveId, labId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lab link not found for wave " + waveId + " and lab " + labId));
        if (waveLab.isActive()) {
            waveLab.setActive(false);
            waveLab.setDisabledAt(Instant.now());
            waveLab = waveLabRepository.saveAndFlush(waveLab);
        }
        return toWaveLabResponse(waveLab);
    }

    @Override
    public WaveInvitationAdminResponse regenerateInvitationLink(Long waveId, Long invitationId) {
        coeScopeGuard.assertSurveyAdmin();

        for (int attempt = 1; attempt <= MAX_TOKEN_ATTEMPTS; attempt++) {
            try {
                return requiresNewTx.execute(status -> {
                    String newToken = linkTokenGenerator.generateToken();
                    String newTokenHash = linkTokenGenerator.hashToken(newToken);
                    int updated = surveyInvitationRepository.regenerateTokenIfNotResponded(
                            invitationId, waveId, newToken, newTokenHash);
                    if (updated == 0) {
                        resolveInvitationConflictOrNotFound(waveId, invitationId,
                                "Cannot regenerate link for an invitation that has already been responded to");
                    }
                    SurveyInvitation saved = surveyInvitationRepository
                            .findByInvitationIdAndWaveWaveId(invitationId, waveId)
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "Invitation not found with id " + invitationId + " in wave " + waveId));
                    String labCode = loadLabCodes(saved.getWave().getForm())
                            .getOrDefault(saved.getLabId(), "Lab #" + saved.getLabId());
                    return toInvitationAdminResponse(saved, labCode, true);
                });
            } catch (DataIntegrityViolationException ex) {
                if (!hasConstraintViolation(ex, INVITATION_TOKEN_CONSTRAINT)
                        && !hasConstraintViolation(ex, INVITATION_TOKEN_HASH_CONSTRAINT)) {
                    throw ex;
                }
                if (attempt == MAX_TOKEN_ATTEMPTS) {
                    throw new ConflictException(
                            "Could not generate a unique invitation token after " + MAX_TOKEN_ATTEMPTS + " attempts.");
                }
            }
        }

        throw new ConflictException(
                "Could not generate a unique invitation token after " + MAX_TOKEN_ATTEMPTS + " attempts.");
    }

    @Override
    @Transactional
    public WaveInvitationAdminResponse disableInvitationLink(Long waveId, Long invitationId) {
        coeScopeGuard.assertSurveyAdmin();

        int updated = surveyInvitationRepository.disableIfNotResponded(invitationId, waveId, Instant.now());
        if (updated == 0) {
            resolveInvitationConflictOrNotFound(waveId, invitationId,
                    "Cannot disable link for an invitation that has already been responded to");
        }
        SurveyInvitation saved = surveyInvitationRepository
                .findByInvitationIdAndWaveWaveId(invitationId, waveId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Invitation not found with id " + invitationId + " in wave " + waveId));
        String labCode = loadLabCodes(saved.getWave().getForm())
                .getOrDefault(saved.getLabId(), "Lab #" + saved.getLabId());
        return toInvitationAdminResponse(saved, labCode, true);
    }

    private void resolveInvitationConflictOrNotFound(Long waveId, Long invitationId, String conflictMessage) {
        SurveyInvitation existing = surveyInvitationRepository
                .findByInvitationIdAndWaveWaveId(invitationId, waveId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Invitation not found with id " + invitationId + " in wave " + waveId));
        if (existing.getRespondedAt() != null) {
            throw new ConflictException(conflictMessage);
        }
        throw new ConflictException("Invitation could not be updated due to a concurrent change. Please retry.");
    }

    private WaveInvitationAdminResponse toInvitationAdminResponse(
            SurveyInvitation inv, String labCode, boolean includeToken) {
        String computedStatus = inv.getRespondedAt() != null
                ? "RESPONDED"
                : (inv.getDeliveryStatus() != null ? inv.getDeliveryStatus().name() : InvitationDeliveryStatus.NOT_SENT.name());
        return WaveInvitationAdminResponse.builder()
                .invitationId(inv.getInvitationId())
                .waveId(inv.getWave().getWaveId())
                .labId(inv.getLabId())
                .labCode(labCode)
                .learnerId(inv.getLearnerId())
                .learnerName(inv.getLearnerName())
                .learnerEmail(inv.getLearnerEmail())
                .token(includeToken ? inv.getToken() : null)
                .active(inv.isActive())
                .disabledAt(inv.getDisabledAt())
                .deliveryStatus(inv.getDeliveryStatus())
                .status(computedStatus)
                .sentAt(inv.getSentAt())
                .respondedAt(inv.getRespondedAt())
                .createdAt(inv.getCreatedAt())
                .build();
    }

    private Map<Long, String> loadLabCodes(SurveyForm form) {
        Map<Long, String> map = new HashMap<>();
        List<LabDto> labs = masterDataClient.getLabsByScope(
                form.getCoeId(), form.getLabTypeId(), form.getAcademicYearId(), form.getSemesterId());
        if (labs == null) {
            return map;
        }
        for (LabDto lab : labs) {
            if (lab != null && lab.labId() != null && lab.code() != null) {
                map.put(lab.labId(), lab.code());
            }
        }
        return map;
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
