package com.clinic.config;

import com.clinic.model.Role;
import com.clinic.repo.UserRepository;
import com.clinic.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Creates the first admin from ADMIN_EMAIL / ADMIN_PASSWORD when the app starts and no admin exists yet.
 * This is how the clinic owner gets in on a real deployment (no demo accounts there).
 * Runs after DataSeeder.
 */
@Component
@Order(2)
public class AdminBootstrap implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final UserService userService;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository users, UserService userService,
                          @Value("${admin.email:}") String email,
                          @Value("${admin.password:}") String password) {
        this.users = users;
        this.userService = userService;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (users.existsByRole(Role.ADMIN)) return;
        if (email.isBlank() || password.isBlank()) {
            log.warn("No admin account exists. Set ADMIN_EMAIL and ADMIN_PASSWORD to create one.");
            return;
        }
        try {
            userService.create("Clinic Admin", email, password, Role.ADMIN);
            log.info("Created admin account for {}", email);
        } catch (ResponseStatusException e) {
            log.error("Could not create admin: {}", e.getReason());
        }
    }
}
