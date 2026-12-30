package com.School.Sms.service;

import com.School.Sms.model.UserEntity;
import com.School.Sms.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Base64;

@Service
public class EmailVerificationService {

    public static final String PENDING_VERIFICATION = "PENDING_VERIFICATION";
    private static final String ACTIVE = "Active";

    private final UserRepository userRepository;
    private final JavaMailSender mailSender;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String frontendUrl;
    private final String fromAddress;
    private final long expirationMinutes;
    private final long resendIntervalSeconds;

    public EmailVerificationService(
            UserRepository userRepository,
            JavaMailSender mailSender,
            @Value("${app.frontend-url}") String frontendUrl,
            @Value("${app.mail.from}") String fromAddress,
            @Value("${app.auth.email-verification.expiration-minutes}") long expirationMinutes,
            @Value("${app.auth.email-verification.resend-interval-seconds}") long resendIntervalSeconds
    ) {
        this.userRepository = userRepository;
        this.mailSender = mailSender;
        this.frontendUrl = frontendUrl;
        this.fromAddress = fromAddress;
        this.expirationMinutes = expirationMinutes;
        this.resendIntervalSeconds = resendIntervalSeconds;
    }

    public void sendVerificationEmail(UserEntity user) {
        Instant now = Instant.now();
        Instant lastSentAt = user.getVerificationEmailSentAt();
        if (lastSentAt != null && lastSentAt.isAfter(now.minusSeconds(resendIntervalSeconds))) {
            return;
        }

        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);

        user.setEmailVerificationTokenHash(hashToken(token));
        user.setEmailVerificationExpiresAt(now.plus(expirationMinutes, ChronoUnit.MINUTES));
        userRepository.saveAndFlush(user);

        String baseUrl = frontendUrl.replaceAll("/+$", "");
        if (baseUrl == null) {
            throw new IllegalStateException("Frontend URL is not configured");
        }
        String verificationUrl = UriComponentsBuilder
                .fromUriString(baseUrl)
                .path("/menu/pages/authentication/email-verification")
                .queryParam("token", token)
                .build()
                .encode()
                .toUriString();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(user.getEmail());
        message.setSubject("Verify your School Management System account");
        message.setText("""
                Hello %s,

                Please verify your email address by opening this link:
                %s

                This link expires in %d minutes. If you did not create this account, you can ignore this email.
                """.formatted(user.getUsername(), verificationUrl, expirationMinutes));
        mailSender.send(message);

        user.setVerificationEmailSentAt(now);
        userRepository.saveAndFlush(user);
    }

    public Optional<UserEntity> findPendingUserByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email.trim())
                .filter(user -> PENDING_VERIFICATION.equals(user.getStatus()));
    }

    public VerificationResult verify(String token) {
        Optional<UserEntity> userOptional = userRepository.findByEmailVerificationTokenHash(hashToken(token));
        if (userOptional.isEmpty()) {
            return VerificationResult.INVALID;
        }

        UserEntity user = userOptional.get();
        Instant expiresAt = user.getEmailVerificationExpiresAt();
        if (expiresAt == null || !expiresAt.isAfter(Instant.now())) {
            user.setEmailVerificationTokenHash(null);
            user.setEmailVerificationExpiresAt(null);
            userRepository.save(user);
            return VerificationResult.EXPIRED;
        }
        if (!PENDING_VERIFICATION.equals(user.getStatus())) {
            return VerificationResult.INVALID;
        }

        user.setStatus(ACTIVE);
        user.setEmailVerificationTokenHash(null);
        user.setEmailVerificationExpiresAt(null);
        user.setVerificationEmailSentAt(null);
        userRepository.save(user);
        return VerificationResult.VERIFIED;
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public enum VerificationResult {
        VERIFIED,
        EXPIRED,
        INVALID
    }
}
