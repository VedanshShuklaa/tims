package com.college.cremas.controller;

import com.college.cremas.config.JwtService;
import com.college.cremas.dto.Requests.Login;
import com.college.cremas.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService users;
    private final JwtService jwt;

    public AuthController(UserService users, JwtService jwt) {
        this.users = users;
        this.jwt = jwt;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody Login request) {
        return users.authenticate(request.username(), request.password())
            .<ResponseEntity<?>>map(u -> ResponseEntity.ok(Map.of(
                "success", true,
                "token", jwt.issue(u),
                "role", u.getRole().name(),
                "userId", u.getId(),
                "name", u.getName() == null ? u.getUsername() : u.getName(),
                "username", u.getUsername())))
            .orElseGet(() -> ResponseEntity.status(401).body(Map.of("success", false, "message", "Invalid credentials")));
    }
}
