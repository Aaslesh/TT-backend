package com.company.taskmanager.security;

import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.enums.Role;
import com.company.taskmanager.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrapRunner implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.initial-name:System Administrator}")
    private String adminName;

    @Value("${app.admin.initial-email:admin@taskmanager.com}")
    private String adminEmail;

    @Value("${app.admin.initial-password:Admin@SecurePass123!}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!userRepository.existsByRole(Role.ADMIN)) {
            log.info("No administrator found in database. Bootstrapping initial ADMIN account...");

            User admin = User.builder()
                    .name(adminName.trim())
                    .email(adminEmail.trim().toLowerCase())
                    .passwordHash(passwordEncoder.encode(adminPassword))
                    .role(Role.ADMIN)
                    .active(true)
                    .build();

            userRepository.save(admin);
            log.info("Successfully bootstrapped initial ADMIN account with email: {}", admin.getEmail());
        } else {
            log.info("Administrator account already exists. Skipping bootstrap.");
        }
    }
}

