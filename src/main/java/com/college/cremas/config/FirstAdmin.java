package com.college.cremas.config;

import com.college.cremas.model.User;
import com.college.cremas.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first admin from ADMIN_USERNAME and ADMIN_PASSWORD. Does nothing once any admin exists,
 * so it can never reset a password. Replaces the open /setup-admin endpoint.
 */
@Component
public class FirstAdmin implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(FirstAdmin.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public FirstAdmin(UserRepository users, PasswordEncoder encoder,
                      @Value("${admin.username}") String username, @Value("${admin.password}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByRole(User.Role.ADMIN)) return;
        if (username.isBlank() || password.isBlank()) {
            logger.warn("No admin exists. Set ADMIN_USERNAME and ADMIN_PASSWORD and restart to create one.");
            return;
        }
        if (password.length() < 12) throw new IllegalStateException("ADMIN_PASSWORD must be at least 12 characters");
        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(encoder.encode(password));
        admin.setName("System Admin");
        admin.setRole(User.Role.ADMIN);
        users.save(admin);
        logger.info("Created first admin '{}'", username);
    }
}
