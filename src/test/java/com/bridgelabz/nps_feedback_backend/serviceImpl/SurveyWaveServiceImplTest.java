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
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignmentId;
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
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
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
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
import com.bridgelabz.nps_feedback_backend.util.LinkTokenGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurveyWaveServiceImplTest {

    @Mock
    private SurveyWaveRepository surveyWaveRepository;
    @Mock
    private SurveyFormRepository surveyFormRepository;
    @Mock
    private SurveyAssignmentRepository surveyAssignmentRepository;
    @Mock
    private WaveLabRepository waveLabRepository;
    @Mock
    private SurveyInvitationRepository surveyInvitationRepository;
    @Mock
    private SurveyResponseRepository surveyResponseRepository;
    @Mock
    private MasterDataClient masterDataClient;
    @Mock
    private AppUserRepository appUserRepository;
    @Mock
    private LinkTokenGenerator linkTokenGenerator;
    @Mock
    private CoeScopeGuard coeScopeGuard;
    @Mock
    private PlatformTransactionManager transactionManager;

    private SurveyWaveServiceImpl service;
    private WaveFormWaveStatusLookup waveStatusLookup;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenAnswer(inv -> new SimpleTransactionStatus());

        lenient().when(linkTokenGenerator.hashToken(any()))
                .thenAnswer(inv -> "hash-" + inv.getArgument(0, String.class));
        lenient().when(surveyInvitationRepository.findByWaveWaveIdOrderByInvitationIdAsc(any()))
                .thenReturn(List.of());
        lenient().when(masterDataClient.getLearnersByLab(any()))
                .thenReturn(List.of());

        service = new SurveyWaveServiceImpl(
                surveyWaveRepository,
                surveyFormRepository,
                surveyAssignmentRepository,
                waveLabRepository,
                surveyInvitationRepository,
                surveyResponseRepository,
                masterDataClient,
                appUserRepository,
                new SurveyWaveMapper(),
                linkTokenGenerator,
                coeScopeGuard,
                transactionManager);
        waveStatusLookup = new WaveFormWaveStatusLookup(surveyWaveRepository);
    }

    @Test
    void createWave_createsFirstSequentialScheduledWaveForActiveForm() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser creator = AppUser.builder().userId(7L).name("Survey Admin").role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(7, ChronoUnit.DAYS);
        CreateSurveyWaveRequest request = new CreateSurveyWaveRequest(null, start, end);

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(activeForm));
        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(creator));
        when(surveyWaveRepository.findMaxWaveNoByFormId(10L)).thenReturn(0);
        when(surveyWaveRepository.saveAndFlush(any(SurveyWave.class))).thenAnswer(inv -> {
            SurveyWave w = inv.getArgument(0);
            w.setWaveId(100L);
            return w;
        });

        SurveyWaveResponse response = service.createWave(10L, request);

        assertThat(response.getWaveId()).isEqualTo(100L);
        assertThat(response.getFormId()).isEqualTo(10L);
        assertThat(response.getWaveNo()).isEqualTo(1);
        assertThat(response.getName()).isEqualTo("Wave 1");
        assertThat(response.getStatus()).isEqualTo(WaveStatus.SCHEDULED);
        assertThat(response.getCreatedBy()).isEqualTo(7L);
    }

    @Test
    void createWave_incrementsWaveNoSequentiallyAndTrimsName() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser creator = AppUser.builder().userId(7L).name("Survey Admin").role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(5, ChronoUnit.DAYS);
        CreateSurveyWaveRequest request = new CreateSurveyWaveRequest("  End-Sem Feedback  ", start, end);

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(activeForm));
        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(creator));
        when(surveyWaveRepository.findMaxWaveNoByFormId(10L)).thenReturn(2);
        when(surveyWaveRepository.saveAndFlush(any(SurveyWave.class))).thenAnswer(inv -> {
            SurveyWave w = inv.getArgument(0);
            w.setWaveId(103L);
            return w;
        });

        SurveyWaveResponse response = service.createWave(10L, request);

        assertThat(response.getWaveNo()).isEqualTo(3);
        assertThat(response.getName()).isEqualTo("End-Sem Feedback");
    }

    @Test
    void createWave_retriesOnUkSurveyWaveFormNoDuplicateAndSucceeds() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser creator = AppUser.builder().userId(7L).name("Survey Admin").role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        CreateSurveyWaveRequest request = new CreateSurveyWaveRequest(null, start, start.plus(5, ChronoUnit.DAYS));

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(activeForm));
        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(creator));
        when(surveyWaveRepository.findMaxWaveNoByFormId(10L)).thenReturn(1, 2);
        when(surveyWaveRepository.saveAndFlush(any(SurveyWave.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate entry '10-2' for key 'survey_wave.uk_survey_wave_form_no'"))
                .thenAnswer(inv -> {
                    SurveyWave w = inv.getArgument(0);
                    w.setWaveId(105L);
                    return w;
                });

        SurveyWaveResponse response = service.createWave(10L, request);

        assertThat(response.getWaveId()).isEqualTo(105L);
        assertThat(response.getWaveNo()).isEqualTo(3);
        assertThat(response.getName()).isEqualTo("Wave 3");
        verify(surveyWaveRepository, times(2)).saveAndFlush(any(SurveyWave.class));
        verify(transactionManager, times(2)).getTransaction(any(TransactionDefinition.class));
    }

    @Test
    void createWave_throwsConflictAfterThreeUkSurveyWaveFormNoDuplicates() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser creator = AppUser.builder().userId(7L).name("Survey Admin").role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        CreateSurveyWaveRequest request = new CreateSurveyWaveRequest("W", start, start.plus(5, ChronoUnit.DAYS));

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(activeForm));
        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(creator));
        when(surveyWaveRepository.findMaxWaveNoByFormId(10L)).thenReturn(1);
        when(surveyWaveRepository.saveAndFlush(any(SurveyWave.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate entry for key 'uk_survey_wave_form_no'"));

        assertThatThrownBy(() -> service.createWave(10L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("unique wave number");

        verify(surveyWaveRepository, times(3)).saveAndFlush(any(SurveyWave.class));
        verify(transactionManager, times(3)).getTransaction(any(TransactionDefinition.class));
    }

    @Test
    void createWave_doesNotRetryForUnrelatedDataIntegrityViolation() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser creator = AppUser.builder().userId(7L).name("Survey Admin").role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        CreateSurveyWaveRequest request = new CreateSurveyWaveRequest("W", start, start.plus(5, ChronoUnit.DAYS));

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(activeForm));
        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(creator));
        when(surveyWaveRepository.findMaxWaveNoByFormId(10L)).thenReturn(0);
        when(surveyWaveRepository.saveAndFlush(any(SurveyWave.class)))
                .thenThrow(new DataIntegrityViolationException("Foreign key constraint fails: fk_survey_wave_form"));

        assertThatThrownBy(() -> service.createWave(10L, request))
                .isInstanceOf(DataIntegrityViolationException.class);

        verify(surveyWaveRepository, times(1)).saveAndFlush(any(SurveyWave.class));
    }

    @Test
    void createWave_rejectsDraftForm() {
        SurveyForm draftForm = buildForm(11L, 101L, FormStatus.DRAFT);
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyFormRepository.findById(11L)).thenReturn(Optional.of(draftForm));

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        CreateSurveyWaveRequest request = new CreateSurveyWaveRequest("W1", start, start.plus(5, ChronoUnit.DAYS));

        assertThatThrownBy(() -> service.createWave(11L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ACTIVE");
    }

    @Test
    void createWave_rejectsInvalidPeriod() {
        Instant start = Instant.now().plus(5, ChronoUnit.DAYS);
        CreateSurveyWaveRequest request = new CreateSurveyWaveRequest("W1", start, start);

        assertThatThrownBy(() -> service.createWave(10L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("endAt");
    }

    @Test
    void createWave_blocksNonSurveyAdmin() {
        doThrow(new ForbiddenAccessException("Only Survey Admin can perform this action"))
                .when(coeScopeGuard).assertSurveyAdmin();

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        CreateSurveyWaveRequest request = new CreateSurveyWaveRequest("W1", start, start.plus(5, ChronoUnit.DAYS));

        assertThatThrownBy(() -> service.createWave(10L, request))
                .isInstanceOf(ForbiddenAccessException.class);
    }

    @Test
    void listWavesByForm_checksCoeScopeAndReturnsOrderedWaves() {
        SurveyForm form = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser creator = AppUser.builder().userId(7L).build();
        SurveyWave w1 = SurveyWave.builder()
                .waveId(1L).form(form).waveNo(1).name("Wave 1")
                .startAt(Instant.now()).endAt(Instant.now().plus(3, ChronoUnit.DAYS))
                .status(WaveStatus.ACTIVE).createdBy(creator).build();

        when(surveyFormRepository.findById(10L)).thenReturn(Optional.of(form));
        when(surveyWaveRepository.findByFormFormIdOrderByWaveNoAsc(10L)).thenReturn(List.of(w1));

        List<SurveyWaveResponse> waves = service.listWavesByForm(10L);

        verify(coeScopeGuard).assertCanAccessCoe(101L);
        assertThat(waves).hasSize(1);
        assertThat(waves.get(0).getWaveNo()).isEqualTo(1);
    }

    @Test
    void getWave_throwsWhenMissing() {
        when(surveyWaveRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getWave(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void waveFormWaveStatusLookup_delegatesToRepositoryForReleasedStatuses() {
        when(surveyWaveRepository.existsByFormFormIdAndStatusIn(any(), any())).thenReturn(true);

        assertThat(waveStatusLookup.hasReleasedWave(10L)).isTrue();
    }

    @Test
    void releaseWave_generatesOneLabLinkPerAssignedLabAndActivatesWaveInSingleTx() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser admin = AppUser.builder().userId(7L).name("Survey Admin").role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        SurveyWave scheduledWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).name("Wave 1")
                .startAt(Instant.now()).endAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .status(WaveStatus.SCHEDULED).createdBy(admin).build();

        SurveyAssignment a1 = SurveyAssignment.builder()
                .id(new SurveyAssignmentId(10L, 1001L)).form(activeForm).build();
        SurveyAssignment a2 = SurveyAssignment.builder()
                .id(new SurveyAssignmentId(10L, 1002L)).form(activeForm).build();

        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(scheduledWave));
        when(surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(10L)).thenReturn(List.of(a1, a2));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of());
        when(linkTokenGenerator.generateToken()).thenReturn("TokenLabOne00000000001", "TokenLabTwo00000000002");
        when(waveLabRepository.saveAllAndFlush(any())).thenAnswer(inv -> {
            List<WaveLab> list = inv.getArgument(0);
            for (int i = 0; i < list.size(); i++) {
                list.get(i).setWaveLabId(201L + i);
            }
            return list;
        });
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(admin));
        when(surveyWaveRepository.saveAndFlush(any(SurveyWave.class))).thenAnswer(inv -> inv.getArgument(0));

        WaveReleaseResponse response = service.releaseWave(50L);

        assertThat(response.getWave().getStatus()).isEqualTo(WaveStatus.ACTIVE);
        assertThat(response.getWave().getStartedBy()).isEqualTo(7L);
        assertThat(response.getWave().getStartedAt()).isNotNull();
        assertThat(response.getGeneratedLabLinks()).isEqualTo(2);
        assertThat(response.getExistingLabLinks()).isEqualTo(0);
        assertThat(response.getLabLinks()).hasSize(2);
        assertThat(response.getLabLinks().get(0).getLinkToken()).isEqualTo("TokenLabOne00000000001");
        assertThat(response.getLabLinks().get(1).getLinkToken()).isEqualTo("TokenLabTwo00000000002");
        verify(transactionManager, times(1)).getTransaction(any(TransactionDefinition.class));
    }

    @Test
    void releaseWave_retriesEntireReleaseInFreshTxOnTokenCollision() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser admin = AppUser.builder().userId(7L).role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        SurveyWave scheduledWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).name("Wave 1")
                .startAt(Instant.now()).endAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .status(WaveStatus.SCHEDULED).createdBy(admin).build();
        SurveyAssignment a1 = SurveyAssignment.builder()
                .id(new SurveyAssignmentId(10L, 1001L)).form(activeForm).build();

        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(scheduledWave));
        when(surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(10L)).thenReturn(List.of(a1));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of());
        when(linkTokenGenerator.generateToken()).thenReturn("DuplicateToken00000001", "UniqueToken00000000002");
        when(waveLabRepository.saveAllAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'wave_lab.uk_wave_lab_token'"))
                .thenAnswer(inv -> {
                    List<WaveLab> list = inv.getArgument(0);
                    list.get(0).setWaveLabId(301L);
                    return list;
                });
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(admin));
        when(surveyWaveRepository.saveAndFlush(any(SurveyWave.class))).thenAnswer(inv -> inv.getArgument(0));

        WaveReleaseResponse response = service.releaseWave(50L);

        assertThat(response.getGeneratedLabLinks()).isEqualTo(1);
        assertThat(response.getLabLinks().get(0).getLinkToken()).isEqualTo("UniqueToken00000000002");
        verify(waveLabRepository, times(2)).saveAllAndFlush(any());
        verify(transactionManager, times(2)).getTransaction(any(TransactionDefinition.class));
    }

    @Test
    void releaseWave_throwsConflictAfterMaxTokenCollisionsWithoutActivatingWave() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser admin = AppUser.builder().userId(7L).role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        SurveyWave scheduledWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).name("Wave 1")
                .startAt(Instant.now()).endAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .status(WaveStatus.SCHEDULED).createdBy(admin).build();
        SurveyAssignment a1 = SurveyAssignment.builder()
                .id(new SurveyAssignmentId(10L, 1001L)).form(activeForm).build();

        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(scheduledWave));
        when(surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(10L)).thenReturn(List.of(a1));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of());
        when(linkTokenGenerator.generateToken()).thenReturn("CollidingToken00000001");
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(admin));
        when(waveLabRepository.saveAllAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'uk_wave_lab_token'"));

        assertThatThrownBy(() -> service.releaseWave(50L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("unique link tokens");

        assertThat(scheduledWave.getStatus()).isEqualTo(WaveStatus.SCHEDULED);
        verify(waveLabRepository, times(5)).saveAllAndFlush(any());
        verify(transactionManager, times(5)).getTransaction(any(TransactionDefinition.class));
    }

    @Test
    void releaseWave_doesNotRetryOnUnrelatedDataIntegrityViolation() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser admin = AppUser.builder().userId(7L).role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        SurveyWave scheduledWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).name("Wave 1")
                .startAt(Instant.now()).endAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .status(WaveStatus.SCHEDULED).createdBy(admin).build();
        SurveyAssignment a1 = SurveyAssignment.builder()
                .id(new SurveyAssignmentId(10L, 1001L)).form(activeForm).build();

        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(scheduledWave));
        when(surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(10L)).thenReturn(List.of(a1));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of());
        when(linkTokenGenerator.generateToken()).thenReturn("SomeToken0000000000001");
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(admin));
        when(waveLabRepository.saveAllAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("Foreign key constraint fails: fk_wave_lab_wave"));

        assertThatThrownBy(() -> service.releaseWave(50L))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(scheduledWave.getStatus()).isEqualTo(WaveStatus.SCHEDULED);
        verify(waveLabRepository, times(1)).saveAllAndFlush(any());
        verify(transactionManager, times(1)).getTransaction(any(TransactionDefinition.class));
    }

    @Test
    void releaseWave_throwsConflictOnConcurrentWaveLabPairDuplicate() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser admin = AppUser.builder().userId(7L).role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        SurveyWave scheduledWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).name("Wave 1")
                .startAt(Instant.now()).endAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .status(WaveStatus.SCHEDULED).createdBy(admin).build();
        SurveyAssignment a1 = SurveyAssignment.builder()
                .id(new SurveyAssignmentId(10L, 1001L)).form(activeForm).build();

        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(scheduledWave));
        when(surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(10L)).thenReturn(List.of(a1));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of());
        when(linkTokenGenerator.generateToken()).thenReturn("SomeToken0000000000001");
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(admin));
        when(waveLabRepository.saveAllAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'uk_wave_lab_wave_lab'"));

        assertThatThrownBy(() -> service.releaseWave(50L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already in progress");

        verify(waveLabRepository, times(1)).saveAllAndFlush(any());
    }

    @Test
    void releaseWave_reusesExistingWaveLabRowIdempotently() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        AppUser admin = AppUser.builder().userId(7L).role(Role.SURVEY_ADMIN).build();
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        SurveyWave scheduledWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).name("Wave 1")
                .startAt(Instant.now()).endAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .status(WaveStatus.SCHEDULED).createdBy(admin).build();
        SurveyAssignment a1 = SurveyAssignment.builder()
                .id(new SurveyAssignmentId(10L, 1001L)).form(activeForm).build();
        WaveLab existing = WaveLab.builder()
                .waveLabId(401L).wave(scheduledWave).labId(1001L)
                .linkToken("ExistingToken000000001").active(true).build();

        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(scheduledWave));
        when(surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(10L)).thenReturn(List.of(a1));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of(existing));
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(admin));
        when(surveyWaveRepository.saveAndFlush(any(SurveyWave.class))).thenAnswer(inv -> inv.getArgument(0));

        WaveReleaseResponse response = service.releaseWave(50L);

        assertThat(response.getGeneratedLabLinks()).isEqualTo(0);
        assertThat(response.getExistingLabLinks()).isEqualTo(1);
        assertThat(response.getLabLinks().get(0).getLinkToken()).isEqualTo("ExistingToken000000001");
    }

    @Test
    void releaseWave_rejectsNonScheduledWave() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();

        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));

        assertThatThrownBy(() -> service.releaseWave(50L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("SCHEDULED");
    }

    @Test
    void releaseWave_rejectsWhenNoLabsAssigned() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        CustomUserDetails principal = new CustomUserDetails(7L, "survey@nps.edu", "hash", Role.SURVEY_ADMIN, null, true);
        SurveyWave scheduledWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.SCHEDULED).build();

        when(coeScopeGuard.getCurrentUser()).thenReturn(principal);
        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(scheduledWave));
        when(surveyAssignmentRepository.findByIdFormIdOrderByIdLabIdAsc(10L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.releaseWave(50L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no labs are assigned");
    }

    @Test
    void releaseWave_blocksNonSurveyAdmin() {
        doThrow(new ForbiddenAccessException("Only Survey Admin can perform this action"))
                .when(coeScopeGuard).assertSurveyAdmin();

        assertThatThrownBy(() -> service.releaseWave(50L))
                .isInstanceOf(ForbiddenAccessException.class);
    }

    @Test
    void generateInvitations_addsOnlyLateJoinersWithoutChangingExistingTokens() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab wl1 = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L).linkToken("LabTok1").active(true).build();
        SurveyInvitation existing = SurveyInvitation.builder()
                .invitationId(100L).wave(activeWave).labId(1001L).learnerId("MOCK-001")
                .learnerName("Existing Learner").learnerEmail("existing@example.edu")
                .token("KeepThisToken000000001").tokenHash("hash-KeepThisToken000000001").build();

        LearnerDto l1 = new LearnerDto("MOCK-001", "Existing Learner", "existing@example.edu", 1001L);
        LearnerDto l2 = new LearnerDto("MOCK-002", "New Learner", "new@example.edu", 1001L);

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of(wl1));
        when(surveyInvitationRepository.findByWaveWaveIdOrderByInvitationIdAsc(50L)).thenReturn(List.of(existing));
        when(masterDataClient.getLearnersByLab(1001L)).thenReturn(List.of(l1, l2));
        when(linkTokenGenerator.generateToken()).thenReturn("NewLearnerToken0000001");
        when(surveyInvitationRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        InvitationGenerationResponse result = service.generateInvitations(50L);

        assertThat(result.getGeneratedInvitations()).isEqualTo(1);
        assertThat(result.getExistingInvitations()).isEqualTo(1);
        assertThat(result.getSkippedDuplicates()).isEqualTo(0);
        assertThat(result.getTotalInvitations()).isEqualTo(2);
        assertThat(existing.getToken()).isEqualTo("KeepThisToken000000001");
        verify(surveyInvitationRepository, times(1)).saveAllAndFlush(any());
    }

    @Test
    void generateInvitations_deduplicatesSameLearnerAcrossMultipleLabsInSameWave() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab wl1 = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L).linkToken("LabTok1").active(true).build();
        WaveLab wl2 = WaveLab.builder().waveLabId(2L).wave(activeWave).labId(1002L).linkToken("LabTok2").active(true).build();

        LearnerDto sharedLearner = new LearnerDto("MOCK-009", "Shared", "shared@example.edu", 1001L);
        LearnerDto uniqueLearner = new LearnerDto("MOCK-010", "Unique", "unique@example.edu", 1002L);

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of(wl1, wl2));
        when(masterDataClient.getLearnersByLab(1001L)).thenReturn(List.of(sharedLearner));
        when(masterDataClient.getLearnersByLab(1002L)).thenReturn(List.of(sharedLearner, uniqueLearner));
        when(linkTokenGenerator.generateToken())
                .thenReturn("SharedToken00000000001", "UniqueToken00000000002");
        when(surveyInvitationRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        InvitationGenerationResponse result = service.generateInvitations(50L);

        assertThat(result.getGeneratedInvitations()).isEqualTo(2);
        assertThat(result.getSkippedDuplicates()).isEqualTo(1);
        assertThat(result.getTotalInvitations()).isEqualTo(2);
    }

    @Test
    void generateInvitations_countsExistingLearnerOnceAcrossMultipleLabsAndTracksInvalidLearners() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab wl1 = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L).linkToken("LabTok1").active(true).build();
        WaveLab wl2 = WaveLab.builder().waveLabId(2L).wave(activeWave).labId(1002L).linkToken("LabTok2").active(true).build();
        SurveyInvitation existing = SurveyInvitation.builder()
                .invitationId(100L).wave(activeWave).labId(1001L).learnerId("MOCK-001")
                .learnerName("Existing").learnerEmail("existing@example.edu")
                .token("KeepToken0000000000001").tokenHash("hash-KeepToken0000000000001").build();

        LearnerDto existingDto = new LearnerDto("MOCK-001", "Existing", "existing@example.edu", 1001L);
        LearnerDto missingEmail = new LearnerDto("MOCK-002", "NoEmail", "   ", 1001L);
        LearnerDto missingId = new LearnerDto(null, "NoId", "noid@example.edu", 1002L);
        LearnerDto validNew = new LearnerDto("MOCK-003", "Valid", "valid@example.edu", 1002L);

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of(wl1, wl2));
        when(surveyInvitationRepository.findByWaveWaveIdOrderByInvitationIdAsc(50L)).thenReturn(List.of(existing));
        when(masterDataClient.getLearnersByLab(1001L)).thenReturn(List.of(existingDto, missingEmail));
        when(masterDataClient.getLearnersByLab(1002L)).thenReturn(List.of(existingDto, missingId, validNew));
        when(linkTokenGenerator.generateToken()).thenReturn("ValidNewToken000000001");
        when(surveyInvitationRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        InvitationGenerationResponse result = service.generateInvitations(50L);

        assertThat(result.getGeneratedInvitations()).isEqualTo(1);
        assertThat(result.getExistingInvitations()).isEqualTo(1);
        assertThat(result.getSkippedDuplicates()).isEqualTo(1);
        assertThat(result.getSkippedInvalidLearners()).isEqualTo(2);
        assertThat(result.getTotalInvitations()).isEqualTo(2);
    }

    @Test
    void generateInvitations_retriesEntireSyncOnTokenHashCollision() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab wl1 = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L).linkToken("LabTok1").active(true).build();
        LearnerDto l1 = new LearnerDto("MOCK-020", "Aarav", "aarav@example.edu", 1001L);

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of(wl1));
        when(masterDataClient.getLearnersByLab(1001L)).thenReturn(List.of(l1));
        when(linkTokenGenerator.generateToken())
                .thenReturn("CollideTok000000000001", "FreshToken000000000002");
        when(surveyInvitationRepository.saveAllAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'uk_survey_invitation_token_hash'"))
                .thenAnswer(inv -> inv.getArgument(0));

        InvitationGenerationResponse result = service.generateInvitations(50L);

        assertThat(result.getGeneratedInvitations()).isEqualTo(1);
        verify(surveyInvitationRepository, times(2)).saveAllAndFlush(any());
    }

    @Test
    void generateInvitations_rejectsScheduledWave() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave scheduledWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.SCHEDULED).build();

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(scheduledWave));

        assertThatThrownBy(() -> service.generateInvitations(50L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ACTIVE or ON_HOLD");
    }

    @Test
    void generateInvitations_throwsConflictOnConcurrentWaveLearnerDuplicate() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab wl1 = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L).linkToken("LabTok1").active(true).build();
        LearnerDto l1 = new LearnerDto("MOCK-030", "Meera", "meera@example.edu", 1001L);

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of(wl1));
        when(masterDataClient.getLearnersByLab(1001L)).thenReturn(List.of(l1));
        when(linkTokenGenerator.generateToken()).thenReturn("TokenMeera000000000001");
        when(surveyInvitationRepository.saveAllAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'uk_survey_invitation_wave_learner'"));

        assertThatThrownBy(() -> service.generateInvitations(50L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("concurrent request");
    }

    @Test
    void listWaveLabLinks_returnsGroupedCountsWithoutNPlusOne() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab wl1 = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L).linkToken("LabTok1000000000000001").active(true).build();
        WaveLab wl2 = WaveLab.builder().waveLabId(2L).wave(activeWave).labId(1002L).linkToken("LabTok2000000000000002").active(false).build();

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));
        when(waveLabRepository.findByWaveWaveIdOrderByLabIdAsc(50L)).thenReturn(List.of(wl1, wl2));
        when(surveyResponseRepository.countResponsesGroupedByLab(50L))
                .thenReturn(List.<Object[]>of(new Object[]{1001L, 5L}));
        when(surveyInvitationRepository.countInvitationsAndRespondedGroupedByLab(50L))
                .thenReturn(List.<Object[]>of(new Object[]{1001L, 10L, 4L}, new Object[]{1002L, 8L, 0L}));
        when(masterDataClient.getLabsByScope(101L, 1L, 3L, 5L)).thenReturn(List.of(
                new LabDto(1001L, "B1P1", 101L, 1L, 3L, 5L, 10),
                new LabDto(1002L, "B1P2", 101L, 1L, 3L, 5L, 8)));

        List<WaveLabLinkAdminResponse> links = service.listWaveLabLinks(50L);

        assertThat(links).hasSize(2);
        assertThat(links.get(0).getLabCode()).isEqualTo("B1P1");
        assertThat(links.get(0).getInvitedCount()).isEqualTo(10L);
        assertThat(links.get(0).getRespondedCount()).isEqualTo(4L);
        assertThat(links.get(0).getResponseCount()).isEqualTo(5L);
        assertThat(links.get(1).getLabCode()).isEqualTo("B1P2");
        assertThat(links.get(1).isActive()).isFalse();
        assertThat(links.get(1).getResponseCount()).isEqualTo(0L);
        verify(surveyResponseRepository, times(1)).countResponsesGroupedByLab(50L);
        verify(surveyInvitationRepository, times(1)).countInvitationsAndRespondedGroupedByLab(50L);
    }

    @Test
    void listLabInvitations_returnsTokenForSurveyAdminAndComputesRespondedStatus() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab wl1 = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L).linkToken("LabTok1").active(true).build();
        SurveyInvitation pending = SurveyInvitation.builder()
                .invitationId(1L).wave(activeWave).labId(1001L).learnerId("MOCK-001")
                .learnerName("Aarav").learnerEmail("aarav@example.edu").token("SecretTok1000000000001")
                .active(true).deliveryStatus(InvitationDeliveryStatus.DELIVERED).build();
        SurveyInvitation responded = SurveyInvitation.builder()
                .invitationId(2L).wave(activeWave).labId(1001L).learnerId("MOCK-002")
                .learnerName("Diya").learnerEmail("diya@example.edu").token("SecretTok2000000000002")
                .active(true).deliveryStatus(InvitationDeliveryStatus.DELIVERED).respondedAt(Instant.now()).build();
        CustomUserDetails surveyAdmin = new CustomUserDetails(7L, "sa@nps.edu", "h", Role.SURVEY_ADMIN, null, true);

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));
        when(waveLabRepository.findByWaveWaveIdAndLabId(50L, 1001L)).thenReturn(Optional.of(wl1));
        when(coeScopeGuard.getCurrentUser()).thenReturn(surveyAdmin);
        when(surveyInvitationRepository.findByWaveWaveIdAndLabIdOrderByInvitationIdAsc(50L, 1001L))
                .thenReturn(List.of(pending, responded));
        when(masterDataClient.getLabsByScope(101L, 1L, 3L, 5L)).thenReturn(List.of());

        List<WaveInvitationAdminResponse> result = service.listLabInvitations(50L, 1001L);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getToken()).isEqualTo("SecretTok1000000000001");
        assertThat(result.get(0).getStatus()).isEqualTo("DELIVERED");
        assertThat(result.get(1).getToken()).isEqualTo("SecretTok2000000000002");
        assertThat(result.get(1).getStatus()).isEqualTo("RESPONDED");
    }

    @Test
    void listLabInvitations_masksTokenForCoeAdmin() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab wl1 = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L).linkToken("LabTok1").active(true).build();
        SurveyInvitation pending = SurveyInvitation.builder()
                .invitationId(1L).wave(activeWave).labId(1001L).learnerId("MOCK-001")
                .learnerName("Aarav").learnerEmail("aarav@example.edu").token("SecretTok1000000000001")
                .active(true).deliveryStatus(InvitationDeliveryStatus.SENT).build();
        CustomUserDetails coeAdmin = new CustomUserDetails(8L, "coe@nps.edu", "h", Role.COE_ADMIN, 101L, true);

        when(surveyWaveRepository.findById(50L)).thenReturn(Optional.of(activeWave));
        when(waveLabRepository.findByWaveWaveIdAndLabId(50L, 1001L)).thenReturn(Optional.of(wl1));
        when(coeScopeGuard.getCurrentUser()).thenReturn(coeAdmin);
        when(surveyInvitationRepository.findByWaveWaveIdAndLabIdOrderByInvitationIdAsc(50L, 1001L))
                .thenReturn(List.of(pending));
        when(masterDataClient.getLabsByScope(101L, 1L, 3L, 5L)).thenReturn(List.of());

        List<WaveInvitationAdminResponse> result = service.listLabInvitations(50L, 1001L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getToken()).isNull();
        assertThat(result.get(0).getStatus()).isEqualTo("SENT");
    }

    @Test
    void regenerateLabLink_replacesTokenAndReenablesLink() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab disabled = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L)
                .linkToken("OldLabTok0000000000001").active(false).disabledAt(Instant.now()).build();

        when(waveLabRepository.findByWaveWaveIdAndLabId(50L, 1001L)).thenReturn(Optional.of(disabled));
        when(linkTokenGenerator.generateToken()).thenReturn("NewLabTok0000000000002");
        when(waveLabRepository.saveAndFlush(any(WaveLab.class))).thenAnswer(inv -> inv.getArgument(0));

        WaveLabResponse res = service.regenerateLabLink(50L, 1001L);

        assertThat(res.getLinkToken()).isEqualTo("NewLabTok0000000000002");
        assertThat(res.isActive()).isTrue();
        assertThat(res.getDisabledAt()).isNull();
    }

    @Test
    void disableLabLink_setsInactiveAndDisabledAt() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        WaveLab active = WaveLab.builder().waveLabId(1L).wave(activeWave).labId(1001L)
                .linkToken("LabTok0000000000000001").active(true).build();

        when(waveLabRepository.findByWaveWaveIdAndLabId(50L, 1001L)).thenReturn(Optional.of(active));
        when(waveLabRepository.saveAndFlush(any(WaveLab.class))).thenAnswer(inv -> inv.getArgument(0));

        WaveLabResponse res = service.disableLabLink(50L, 1001L);

        assertThat(res.isActive()).isFalse();
        assertThat(res.getDisabledAt()).isNotNull();
    }

    @Test
    void regenerateInvitationLink_throwsConflictWhenAlreadyResponded() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        SurveyInvitation responded = SurveyInvitation.builder()
                .invitationId(99L).wave(activeWave).labId(1001L).learnerId("MOCK-099")
                .respondedAt(Instant.now()).build();

        when(linkTokenGenerator.generateToken()).thenReturn("NewInvTok0000000000001");
        when(surveyInvitationRepository.regenerateTokenIfNotResponded(99L, 50L, "NewInvTok0000000000001", "hash-NewInvTok0000000000001"))
                .thenReturn(0);
        when(surveyInvitationRepository.findByInvitationIdAndWaveWaveId(99L, 50L))
                .thenReturn(Optional.of(responded));

        assertThatThrownBy(() -> service.regenerateInvitationLink(50L, 99L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already been responded");
    }

    @Test
    void disableInvitationLink_updatesAtomicallyAndReturnsDisabledState() {
        SurveyForm activeForm = buildForm(10L, 101L, FormStatus.ACTIVE);
        SurveyWave activeWave = SurveyWave.builder()
                .waveId(50L).form(activeForm).waveNo(1).status(WaveStatus.ACTIVE).build();
        SurveyInvitation disabled = SurveyInvitation.builder()
                .invitationId(77L).wave(activeWave).labId(1001L).learnerId("MOCK-077")
                .learnerName("Nikhil").learnerEmail("nikhil@example.edu")
                .token("Tok7700000000000000001").active(false).disabledAt(Instant.now())
                .deliveryStatus(InvitationDeliveryStatus.SENT).build();

        when(surveyInvitationRepository.disableIfNotResponded(any(), any(), any())).thenReturn(1);
        when(surveyInvitationRepository.findByInvitationIdAndWaveWaveId(77L, 50L))
                .thenReturn(Optional.of(disabled));
        when(masterDataClient.getLabsByScope(101L, 1L, 3L, 5L)).thenReturn(List.of());

        WaveInvitationAdminResponse res = service.disableInvitationLink(50L, 77L);

        assertThat(res.isActive()).isFalse();
        assertThat(res.getDisabledAt()).isNotNull();
        assertThat(res.getStatus()).isEqualTo("SENT");
    }

    private SurveyForm buildForm(Long formId, Long coeId, FormStatus status) {
        return SurveyForm.builder()
                .formId(formId)
                .name("Test Form")
                .coeId(coeId)
                .labTypeId(1L)
                .academicYearId(3L)
                .semesterId(5L)
                .version(1)
                .status(status)
                .build();
    }
}
