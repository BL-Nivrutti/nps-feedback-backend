package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.RefreshToken;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.RefreshTokenRepository;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

class SessionQueryTest {
    @Test
    void loginAndRotationUsePlainTiDbRowLocks() throws ReflectiveOperationException {
        for (var method : new java.lang.reflect.Method[]{
                AppUserRepository.class.getMethod("findForLogin", String.class),
                RefreshTokenRepository.class.getMethod("findByTokenHash", String.class)}) {
            var query = method.getAnnotation(Query.class);
            org.junit.jupiter.api.Assertions.assertTrue(query.nativeQuery());
            org.junit.jupiter.api.Assertions.assertTrue(query.value().strip().endsWith("FOR UPDATE"));
            org.junit.jupiter.api.Assertions.assertNull(
                    method.getAnnotation(org.springframework.data.jpa.repository.Lock.class));
        }
    }

    @Test
    void validateQueriesWithoutDatabaseConnection() {
        var config = new Configuration().addAnnotatedClass(AppUser.class).addAnnotatedClass(RefreshToken.class)
                .setProperty("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .setProperty("hibernate.boot.allow_jdbc_metadata_access", "false")
                .setProperty("hibernate.hbm2ddl.auto", "none");
        try (var factory = config.buildSessionFactory(); var session = factory.openSession()) {
            for (Class<?> type : new Class<?>[]{RefreshTokenRepository.class, AppUserRepository.class}) {
                for (var method : type.getDeclaredMethods()) {
                    var query = method.getAnnotation(Query.class);
                    if (query == null || query.nativeQuery()) continue;
                    if (query.value().toLowerCase().startsWith("update")) session.createMutationQuery(query.value());
                    else session.createSelectionQuery(query.value());
                }
            }
        }
    }
}
