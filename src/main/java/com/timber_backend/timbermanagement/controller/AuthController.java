package com.timber_backend.timbermanagement.controller;

import com.timber_backend.timbermanagement.dto.AuthRequest;
import com.timber_backend.timbermanagement.dto.AuthResponse;
import com.timber_backend.timbermanagement.dto.RegisterRequest;
import com.timber_backend.timbermanagement.model.AppUser;
import com.timber_backend.timbermanagement.repository.UserRepository;
import com.timber_backend.timbermanagement.security.JwtUtil;
import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import com.timber_backend.timbermanagement.dto.UserResponseDTO;
import org.springframework.security.core.context.SecurityContextHolder;
import com.timber_backend.timbermanagement.dto.ChangePasswordRequest;
import com.timber_backend.timbermanagement.dto.ResetPasswordRequest;

import java.util.List;
import java.util.stream.Collectors;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthController(AuthenticationManager authenticationManager,
                          UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          JwtUtil jwtUtil) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    // Default ADMIN සහ YARD_MANAGER users 2ක් auto-seed කරන්න
    @PostConstruct
    public void seedUsers() {
        if (userRepository.count() == 0) {
            userRepository.save(new AppUser(null, "admin", passwordEncoder.encode("admin123"), "ROLE_ADMIN"));
            userRepository.save(new AppUser(null, "yardmanager", passwordEncoder.encode("yard123"), "ROLE_YARD_MANAGER"));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody AuthRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
            );

            AppUser user = userRepository.findByUsername(request.getUsername()).orElseThrow();
            String token = jwtUtil.generateToken(user.getUsername(), user.getRole());

            return ResponseEntity.ok(new AuthResponse(token, user.getUsername(), user.getRole()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid username or password"));
        }
    }

    // Admin ට විතරක් අලුත් ADMIN හෝ YARD_MANAGER users register කරන්න
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@Valid @RequestBody RegisterRequest request) {
        if (userRepository.findByUsername(request.getUsername()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Username '" + request.getUsername() + "' is already taken"));
        }

        String formattedRole = request.getRole().trim().toUpperCase();
        if (!formattedRole.startsWith("ROLE_")) {
            formattedRole = "ROLE_" + formattedRole;
        }

        if (!formattedRole.equals("ROLE_ADMIN") && !formattedRole.equals("ROLE_YARD_MANAGER")) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Invalid role. Allowed roles: ADMIN, YARD_MANAGER"));
        }

        AppUser newUser = new AppUser(
                null,
                request.getUsername().trim(),
                passwordEncoder.encode(request.getPassword()),
                formattedRole
        );

        AppUser savedUser = userRepository.save(newUser);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "User registered successfully",
                "id", savedUser.getId(),
                "username", savedUser.getUsername(),
                "role", savedUser.getRole()
        ));
    }

    // 1. Registered users ඔක්කොම list කරන්න (Password නැතුව)
    @GetMapping("/users")
    public ResponseEntity<List<UserResponseDTO>> getAllUsers() {
        List<UserResponseDTO> users = userRepository.findAll()
                .stream()
                .map(user -> new UserResponseDTO(user.getId(), user.getUsername(), user.getRole()))
                .collect(Collectors.toList());

        return ResponseEntity.ok(users);
    }

    // 2. ID එකෙන් user කෙනෙක් delete කරන්න (තමන්ගේම account එක delete කරගන්න බැහැ)
    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        AppUser targetUser = userRepository.findById(id).orElse(null);

        if (targetUser == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "User not found with ID: " + id));
        }

        // දැනට login වෙලා ඉන්න admin ගේ username එක check කරන්න
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        if (targetUser.getUsername().equals(currentUsername)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "You cannot delete your own currently logged-in account"));
        }

        userRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "User '" + targetUser.getUsername() + "' deleted successfully"));
    }

    // 1. දැනට login වෙලා ඉන්න user ගේ profile එක බලන්න (ADMIN සහ YARD_MANAGER දෙගොල්ලන්ටම)
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser() {
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        AppUser user = userRepository.findByUsername(currentUsername).orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "User not found"));
        }

        return ResponseEntity.ok(new UserResponseDTO(user.getId(), user.getUsername(), user.getRole()));
    }

    // 2. තමන්ගේම password එක වෙනස් කරගන්න (ADMIN සහ YARD_MANAGER දෙගොල්ලන්ටම)
    @PatchMapping("/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        AppUser user = userRepository.findByUsername(currentUsername).orElseThrow();

        // පරණ password එක හරිද කියලා verify කරන්න
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Current password is incorrect"));
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("message", "Password updated successfully"));
    }

    // 3. Admin ට විතරක් ඕනෑම user කෙනෙක්ගේ password එක reset කරන්න (Full Admin Control)
    @PatchMapping("/users/{id}/reset-password")
    public ResponseEntity<?> resetUserPassword(@PathVariable Long id,
                                               @Valid @RequestBody ResetPasswordRequest request) {
        AppUser targetUser = userRepository.findById(id).orElse(null);

        if (targetUser == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "User not found with ID: " + id));
        }

        targetUser.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(targetUser);

        return ResponseEntity.ok(Map.of(
                "message", "Password reset successfully for user '" + targetUser.getUsername() + "'"
        ));
    }
}
