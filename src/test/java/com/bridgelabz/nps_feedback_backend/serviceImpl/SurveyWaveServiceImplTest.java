package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.dto.CreateSurveyWaveRequest;
import com.bridgelabz.nps_feedback_backend.dto.SurveyWaveResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.entity.SurveyWave;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.enums.WaveStatus;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.ConflictException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.mapper.SurveyWaveMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyWaveRepository;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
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
    private AppUserRepository appUserRepository;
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

        service = new SurveyWaveServiceImpl(
                surveyWaveRepository,
                surveyFormRepository,
                appUserRepository,
                new SurveyWaveMapper(),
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
