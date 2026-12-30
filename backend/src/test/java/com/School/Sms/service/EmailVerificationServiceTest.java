package com.School.Sms.service;

import com.School.Sms.model.UserEntity;
import com.School.Sms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JavaMailSender mailSender;

    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        service = new EmailVerificationService(
                userRepository,
                mailSender,
                "http://localhost:5173",
                "no-reply@school.local",
                1440,
                60
        );
    }

    @Test
    @SuppressWarnings("null")
    void verificationLinkActivatesAccountAndConsumesToken() throws Exception {
        UserEntity user = new UserEntity(
                "user-1", "student", "student@example.com", "hashed-password",
                "STUDENT", EmailVerificationService.PENDING_VERIFICATION
        );

        service.sendVerificationEmail(user);

        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        Matcher tokenMatcher = Pattern.compile("token=([A-Za-z0-9_-]+)")
                .matcher(messageCaptor.getValue().getText());
        org.junit.jupiter.api.Assertions.assertTrue(tokenMatcher.find());
        String token = tokenMatcher.group(1);
        assertNotEquals(token, user.getEmailVerificationTokenHash());
        when(userRepository.findByEmailVerificationTokenHash(hashToken(token))).thenReturn(Optional.of(user));

        assertEquals(EmailVerificationService.VerificationResult.VERIFIED, service.verify(token));
        assertEquals("Active", user.getStatus());
        assertNull(user.getEmailVerificationTokenHash());
        assertNull(user.getEmailVerificationExpiresAt());
        assertNull(user.getVerificationEmailSentAt());
        verify(userRepository, times(2)).saveAndFlush(user);
        verify(userRepository).save(user);
    }

    @Test
    void expiredTokenIsRejectedAndCleared() throws Exception {
        String token = "expired-test-token";
        UserEntity user = new UserEntity(
                "user-2", "expired", "expired@example.com", "hashed-password",
                "STUDENT", EmailVerificationService.PENDING_VERIFICATION
        );
        user.setEmailVerificationTokenHash(hashToken(token));
        user.setEmailVerificationExpiresAt(Instant.now().minusSeconds(1));
        when(userRepository.findByEmailVerificationTokenHash(hashToken(token))).thenReturn(Optional.of(user));

        assertEquals(EmailVerificationService.VerificationResult.EXPIRED, service.verify(token));
        assertEquals(EmailVerificationService.PENDING_VERIFICATION, user.getStatus());
        assertNull(user.getEmailVerificationTokenHash());
        assertNull(user.getEmailVerificationExpiresAt());
        verify(userRepository).save(user);
    }

    @Test
    void unknownTokenDoesNotModifyAnAccount() throws Exception {
        when(userRepository.findByEmailVerificationTokenHash(anyString())).thenReturn(Optional.empty());

        assertEquals(EmailVerificationService.VerificationResult.INVALID, service.verify("unknown-token"));
    }

    private String hashToken(String token) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }
}
