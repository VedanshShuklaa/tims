package com.college.cremas.controller;

import com.college.cremas.dto.LoginRequest;
import com.college.cremas.model.User;
import com.college.cremas.service.UserService;
import com.college.cremas.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    @Autowired
    private UserRepository userRepository;
    
    // TEMPORARY: Setup endpoint to create admin user
    @PostMapping("/setup-admin")
    public ResponseEntity<?> setupAdmin() {
        try {
            // Delete existing admin if any
            userRepository.findByUsername("admin").ifPresent(userRepository::delete);
            
            // Create new admin
            User admin = new User();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setName("System Admin");
            admin.setEmail("admin@college.edu");
            admin.setRole(User.Role.ADMIN);
            
            userRepository.save(admin);
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Admin created successfully",
                "username", "admin",
                "password", "admin123"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    // TEMPORARY: Debug endpoint to verify admin
    @GetMapping("/verify-admin")
    public ResponseEntity<?> verifyAdmin() {
        User admin = userRepository.findByUsername("admin").orElse(null);
        
        if (admin == null) {
            return ResponseEntity.ok(Map.of(
                "exists", false,
                "message", "Admin user not found in database"
            ));
        }
        
        boolean passwordMatches = passwordEncoder.matches("admin123", admin.getPassword());
        
        return ResponseEntity.ok(Map.of(
            "exists", true,
            "id", admin.getId(),
            "username", admin.getUsername(),
            "role", admin.getRole().toString(),
            "passwordHash", admin.getPassword().substring(0, 20) + "...",
            "passwordMatchesAdmin123", passwordMatches
        ));
    }
    
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        User user = userService.findByUsername(request.getUsername());
        
        if (user != null && passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("role", user.getRole().toString());
            response.put("userId", user.getId());
            response.put("name", user.getName());
            response.put("username", user.getUsername());
            return ResponseEntity.ok(response);
        }
        
        return ResponseEntity.status(401).body(Map.of("success", false, "message", "Invalid credentials"));
    }
}
