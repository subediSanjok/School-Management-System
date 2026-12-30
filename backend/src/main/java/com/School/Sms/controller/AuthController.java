package com.School.Sms.controller;

import com.School.Sms.dto.LoginRequest;
import com.School.Sms.dto.LoginResponse;
import com.School.Sms.dto.RegisterRequest;
import com.School.Sms.dto.ResendVerificationRequest;
import com.School.Sms.dto.VerifyEmailRequest;
import com.School.Sms.model.UserEntity;
import com.School.Sms.repository.UserRepository;
import com.School.Sms.service.EmailVerificationService;
import com.School.Sms.util.JwtUtil;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final EmailVerificationService emailVerificationService;
    private final boolean emailVerificationEnabled;

    public AuthController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            EmailVerificationService emailVerificationService,
            @Value("${app.auth.email-verification.enabled:false}") boolean emailVerificationEnabled
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.emailVerificationService = emailVerificationService;
        this.emailVerificationEnabled = emailVerificationEnabled;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        if (request == null
                || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid credentials"));
        }
        try {
            Optional<UserEntity> userOpt = userRepository.findByUsernameIgnoreCase(request.username().trim());
            if (userOpt.isEmpty()) userOpt = userRepository.findByEmailIgnoreCase(request.username().trim());
            if (userOpt.isEmpty()) {
                return ResponseEntity.status(401).body(Map.of("error", "Invalid credentials"));
            }
            UserEntity user = userOpt.get();
            if (!passwordEncoder.matches(request.password(), user.getPassword())) {
                return ResponseEntity.status(401).body(Map.of("error", "Invalid credentials"));
            }
            boolean pendingVerification = EmailVerificationService.PENDING_VERIFICATION.equals(user.getStatus());
            if (pendingVerification && emailVerificationEnabled) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Please verify your email before signing in"));
            }
            if (!"Active".equals(user.getStatus()) && !(pendingVerification && !emailVerificationEnabled)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "This account is inactive"));
            }
            String token = jwtUtil.generateToken(user.getUsername(), user.getRole());
            return ResponseEntity.ok(new LoginResponse(token, user.getUsername(), user.getRole()));
        } catch (Exception e) {
            logger.error("Unexpected error during login", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Unable to sign in right now"));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentication required"));
        }
        Optional<UserEntity> userOpt = userRepository.findByUsernameIgnoreCase(authentication.getName());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentication required"));
        }
        UserEntity user = userOpt.get();
        boolean pendingVerification = EmailVerificationService.PENDING_VERIFICATION.equals(user.getStatus());
        if ((pendingVerification && emailVerificationEnabled)
                || (!"Active".equals(user.getStatus()) && !(pendingVerification && !emailVerificationEnabled))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentication required"));
        }
        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "email", user.getEmail(),
                "role", user.getRole(),
                "status", user.getStatus()
        ));
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String role = request.role().trim().toUpperCase(Locale.ROOT);

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Username is already registered"));
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Email is already registered"));
        }

        UserEntity user = new UserEntity(
                UUID.randomUUID().toString(),
                username,
                email,
                passwordEncoder.encode(request.password()),
                role,
                emailVerificationEnabled ? EmailVerificationService.PENDING_VERIFICATION : "Active"
        );

        try {
            userRepository.saveAndFlush(user);
            if (emailVerificationEnabled) {
                emailVerificationService.sendVerificationEmail(user);
            }
        } catch (DataIntegrityViolationException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Username or email is already registered"));
        } catch (MailException exception) {
            logger.error("Could not send account verification email", exception);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "error", "Account created, but the verification email could not be sent. Please check the mail server and request another link.",
                            "verificationPending", true
                    ));
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", emailVerificationEnabled
                                ? "Account created. Check your email for a verification link."
                                : "Account created successfully. You can now sign in.",
                        "username", user.getUsername(),
                        "role", user.getRole(),
                        "email", user.getEmail(),
                        "emailVerificationRequired", emailVerificationEnabled
                ));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        if (!emailVerificationEnabled) {
            return ResponseEntity.status(HttpStatus.GONE)
                    .body(Map.of("error", "Email verification is currently disabled."));
        }
        EmailVerificationService.VerificationResult result = emailVerificationService.verify(request.token());
        return switch (result) {
            case VERIFIED -> ResponseEntity.ok(Map.of("message", "Email verified. You can now sign in."));
            case EXPIRED -> ResponseEntity.badRequest()
                    .body(Map.of("error", "Verification link expired. Request a new verification email."));
            case INVALID -> ResponseEntity.badRequest()
                    .body(Map.of("error", "Verification link is invalid or has already been used."));
        };
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request
    ) {
        if (!emailVerificationEnabled) {
            return ResponseEntity.status(HttpStatus.GONE)
                    .body(Map.of("error", "Email verification is currently disabled."));
        }
        Optional<UserEntity> pendingUser = emailVerificationService.findPendingUserByEmail(request.email());
        if (pendingUser.isPresent()) {
            try {
                emailVerificationService.sendVerificationEmail(pendingUser.get());
            } catch (MailException exception) {
                logger.error("Could not resend account verification email", exception);
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(Map.of("error", "Could not send the verification email. Please try again later."));
            }
        }

        return ResponseEntity.accepted()
                .body(Map.of("message", "If the address belongs to an unverified account and the resend cooldown has passed, a verification email will be sent."));
    }
}
