package org.gamifiedplatform.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gamifiedplatform.entity.AdminUser;
import org.gamifiedplatform.entity.Role;
import org.gamifiedplatform.repository.AdminUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Performs secure one-time administrator initialization using environment variables
 * only when no administrator account exists yet. Passwords are always BCrypt-hashed.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrapRunner implements ApplicationRunner {

    private final AdminUserRepository adminUserRepo;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.bootstrap-email:}")
    private String bootstrapEmail;

    @Value("${app.admin.bootstrap-password:}")
    private String bootstrapPassword;

    @Override
    public void run(ApplicationArguments args) {
        if (adminUserRepo.count() > 0) {
            return;
        }
        if (bootstrapEmail == null || bootstrapEmail.isBlank()
                || bootstrapPassword == null || bootstrapPassword.isBlank()) {
            log.warn("No admin account exists and ADMIN_BOOTSTRAP_EMAIL / ADMIN_BOOTSTRAP_PASSWORD are not set. Admin login will remain disabled until configured.");
            return;
        }
        if (bootstrapPassword.length() < 8) {
            log.warn("ADMIN_BOOTSTRAP_PASSWORD must be at least 8 characters. Skipping admin bootstrap.");
            return;
        }

        AdminUser admin = AdminUser.builder()
                .name("Platform Administrator")
                .email(bootstrapEmail.trim().toLowerCase())
                .passwordHash(passwordEncoder.encode(bootstrapPassword))
                .role(Role.ADMIN)
                .active(true)
                .build();
        adminUserRepo.save(admin);
        log.info("Initialized bootstrap administrator account for email: {}", admin.getEmail());
    }
}
