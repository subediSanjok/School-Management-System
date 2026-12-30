package com.School.Sms.controller;

import com.School.Sms.dto.LoginRequest;
import com.School.Sms.dto.LoginResponse;
import com.School.Sms.dto.RegisterRequest;
import com.School.Sms.model.UserEntity;
import com.School.Sms.repository.UserRepository;
import com.School.Sms.service.EmailVerificationService;
import com.School.Sms.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private EmailVerificationService emailVerificationService;

    private AuthController controller;

    @BeforeEach
    void setUp() {
        controller = new AuthController(userRepository, passwordEncoder, jwtUtil, emailVerificationService, false);
    }

    @Test
    @SuppressWarnings("null")
    void registrationCreatesActiveAccountWithoutSendingEmail() {
        when(userRepository.existsByUsernameIgnoreCase("newstudent")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("student@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encoded-password");

        ResponseEntity<?> response = controller.register(
                new RegisterRequest("NewStudent", "Student@Example.com", "password123", "TEACHER")
        );

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        UserEntity savedUser = userCaptor.getValue();
        assertEquals("newstudent", savedUser.getUsername());
        assertEquals("student@example.com", savedUser.getEmail());
        assertEquals("encoded-password", savedUser.getPassword());
        assertEquals("TEACHER", savedUser.getRole());
        assertEquals("Active", savedUser.getStatus());
        verify(emailVerificationService, never()).sendVerificationEmail(any());
    }

    @Test
    void pendingAccountCanSignInWhenVerificationIsDisabled() {
        UserEntity user = new UserEntity(
                "user-1", "student", "student@example.com", "encoded-password",
                "STUDENT", EmailVerificationService.PENDING_VERIFICATION
        );
        when(userRepository.findByUsernameIgnoreCase("student")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "encoded-password")).thenReturn(true);
        when(jwtUtil.generateToken("student", "STUDENT")).thenReturn("token");

        ResponseEntity<?> response = controller.login(new LoginRequest("student", "password123"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        LoginResponse body = (LoginResponse) response.getBody();
        if (body == null) {
            throw new AssertionError("Expected LoginResponse body");
        }
        assertEquals("token", body.token());
        verify(jwtUtil).generateToken("student", "STUDENT");
    }

    @Test
    void inactiveAccountCannotSignInWhenVerificationIsDisabled() {
        UserEntity user = new UserEntity(
                "user-2", "inactive", "inactive@example.com", "encoded-password",
                "STUDENT", "Inactive"
        );
        when(userRepository.findByUsernameIgnoreCase("inactive")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "encoded-password")).thenReturn(true);

        ResponseEntity<?> response = controller.login(new LoginRequest("inactive", "password123"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(jwtUtil, never()).generateToken(any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void meReturnsAuthenticatedActiveUserDetails() {
        UserEntity user = new UserEntity(
                "user-3", "admin", "admin@school.com", "encoded-password",
                "ADMIN", "Active"
        );
        when(userRepository.findByUsernameIgnoreCase("admin")).thenReturn(Optional.of(user));
        Authentication auth = new UsernamePasswordAuthenticationToken(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        ResponseEntity<?> response = controller.me(auth);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Map<String, Object> body = (Map<String, Object>) response.getBody();
        if (body == null) {
            throw new AssertionError("Expected response body");
        }
        assertEquals("admin", body.get("username"));
        assertEquals("admin@school.com", body.get("email"));
        assertEquals("ADMIN", body.get("role"));
        assertEquals("Active", body.get("status"));
    }

    @Test
    void meReturnsUnauthorizedWhenAuthenticationIsNull() {
        ResponseEntity<?> response = controller.me(null);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }
}
