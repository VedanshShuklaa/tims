package com.college.cremas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// Logins are checked by UserService, so Spring's default in-memory user is not wanted.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class CremasApplication {
    public static void main(String[] args) {
        SpringApplication.run(CremasApplication.class, args);
    }
}