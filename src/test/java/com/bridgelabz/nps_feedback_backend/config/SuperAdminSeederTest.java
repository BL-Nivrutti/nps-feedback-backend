package com.bridgelabz.nps_feedback_backend.config;

import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuperAdminSeederTest {

    @Mock
    private AppUserRepository appUserRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Test
    void seedsSuperAdminWithBcryptHashWhenNoneExists() {
        SeedAdminProperties props = new SeedAdminProperties();
        props.setEnabled(true);
        props.setName("Super Admin");
        props.setEmail("Admin@NPS.edu");
        props.setPassword("StrongPass#2026");

        when(appUserRepository.existsByRole(Role.SUPER_ADMIN)).thenReturn(false);
        when(appUserRepository.existsByEmailIgnoreCase("admin@nps.edu")).thenReturn(false);

        SuperAdminSeeder seeder = new SuperAdminSeeder(appUserRepository, passwordEncoder, props);
        seeder.run();

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(appUserRepository).save(captor.capture());

        AppUser saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Super Admin");
        assertThat(saved.getEmail()).isEqualTo("admin@nps.edu");
        assertThat(saved.getRole()).isEqualTo(Role.SUPER_ADMIN);
        assertThat(saved.getCoeId()).isNull();
        assertThat(saved.getIsActive()).isTrue();
        assertThat(saved.getPasswordHash()).isNotEqualTo("StrongPass#2026");
        assertThat(passwordEncoder.matches("StrongPass#2026", saved.getPasswordHash())).isTrue();
    }

    @Test
    void skipsSeedWhenSuperAdminAlreadyExists() {
        SeedAdminProperties props = new SeedAdminProperties();
        props.setEnabled(true);
        props.setName("Super Admin");
        props.setEmail("admin@nps.edu");
        props.setPassword("StrongPass#2026");

        when(appUserRepository.existsByRole(Role.SUPER_ADMIN)).thenReturn(true);

        SuperAdminSeeder seeder = new SuperAdminSeeder(appUserRepository, passwordEncoder, props);
        seeder.run();

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void skipsSeedWhenDisabled() {
        SeedAdminProperties props = new SeedAdminProperties();
        props.setEnabled(false);

        SuperAdminSeeder seeder = new SuperAdminSeeder(appUserRepository, passwordEncoder, props);
        seeder.run();

        verify(appUserRepository, never()).existsByRole(any());
        verify(appUserRepository, never()).save(any());
    }

    @Test
    void skipsSeedWhenCredentialsAreMissing() {
        SeedAdminProperties props = new SeedAdminProperties();
        props.setEnabled(true);
        props.setName("Super Admin");
        props.setEmail("admin@nps.edu");
        props.setPassword(" ");

        when(appUserRepository.existsByRole(Role.SUPER_ADMIN)).thenReturn(false);

        SuperAdminSeeder seeder = new SuperAdminSeeder(appUserRepository, passwordEncoder, props);
        seeder.run();

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void skipsSeedWhenEmailAlreadyExists() {
        SeedAdminProperties props = new SeedAdminProperties();
        props.setEnabled(true);
        props.setName("Super Admin");
        props.setEmail("admin@nps.edu");
        props.setPassword("StrongPass#2026");

        when(appUserRepository.existsByRole(Role.SUPER_ADMIN)).thenReturn(false);
        when(appUserRepository.existsByEmailIgnoreCase("admin@nps.edu")).thenReturn(true);

        SuperAdminSeeder seeder = new SuperAdminSeeder(appUserRepository, passwordEncoder, props);
        seeder.run();

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void handlesConcurrentDataIntegrityViolationGracefully() {
        SeedAdminProperties props = new SeedAdminProperties();
        props.setEnabled(true);
        props.setName("Super Admin");
        props.setEmail("admin@nps.edu");
        props.setPassword("StrongPass#2026");

        when(appUserRepository.existsByRole(Role.SUPER_ADMIN)).thenReturn(false);
        when(appUserRepository.existsByEmailIgnoreCase("admin@nps.edu")).thenReturn(false);
        when(appUserRepository.save(any())).thenThrow(new DataIntegrityViolationException("Duplicate"));

        SuperAdminSeeder seeder = new SuperAdminSeeder(appUserRepository, passwordEncoder, props);
        seeder.run();

        verify(appUserRepository).save(any());
    }
}
