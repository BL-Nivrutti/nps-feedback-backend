package com.bridgelabz.nps_feedback_backend.config;

import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
@Slf4j
public class SuperAdminSeeder implements CommandLineRunner {

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final SeedAdminProperties seedProperties;

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedProperties.isEnabled()) {
            log.debug("Super Admin seeder is disabled.");
            return;
        }

        if (appUserRepository.existsByRole(Role.SUPER_ADMIN)) {
            log.debug("Super Admin already exists; skipping seed.");
            return;
        }

        if (!StringUtils.hasText(seedProperties.getName())
                || !StringUtils.hasText(seedProperties.getEmail())
                || !StringUtils.hasText(seedProperties.getPassword())) {
            log.warn("Super Admin seed skipped: app.seed.admin name/email/password must all be set.");
            return;
        }

        String normalizedEmail = seedProperties.getEmail().trim().toLowerCase();
        if (appUserRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.warn("Super Admin seed skipped: user with configured email already exists.");
            return;
        }

        try {
            AppUser superAdmin = AppUser.builder()
                    .name(seedProperties.getName().trim())
                    .email(normalizedEmail)
                    .passwordHash(passwordEncoder.encode(seedProperties.getPassword()))
                    .role(Role.SUPER_ADMIN)
                    .coeId(null)
                    .isActive(true)
                    .build();

            appUserRepository.save(superAdmin);
            log.info("Seeded initial SUPER_ADMIN account for email={}", normalizedEmail);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Super Admin seed skipped due to concurrent insert for email={}", normalizedEmail, ex);
        } catch (Exception ex) {
            log.error("Failed to seed initial SUPER_ADMIN account for email={}", normalizedEmail, ex);
            throw ex;
        }
    }
}
