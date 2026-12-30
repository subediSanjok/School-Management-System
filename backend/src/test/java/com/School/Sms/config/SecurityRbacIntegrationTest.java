package com.School.Sms.config;

import com.School.Sms.controller.AcademicController;
import com.School.Sms.controller.AuthController;
import com.School.Sms.controller.DashboardController;
import com.School.Sms.controller.FeeController;
import com.School.Sms.controller.GenericApiController;
import com.School.Sms.controller.StudentController;
import com.School.Sms.dto.AdminDashboardResponse;
import com.School.Sms.model.HomeworkEntity;
import com.School.Sms.model.StudentEntity;
import com.School.Sms.model.UserEntity;
import com.School.Sms.repository.UserRepository;
import com.School.Sms.service.AcademicService;
import com.School.Sms.service.DashboardService;
import com.School.Sms.service.EmailVerificationService;
import com.School.Sms.service.FeeService;
import com.School.Sms.service.GenericApiService;
import com.School.Sms.service.StudentService;
import com.School.Sms.util.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        AuthController.class,
        StudentController.class,
        AcademicController.class,
        DashboardController.class,
        FeeController.class,
        GenericApiController.class
})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, CorsConfig.class})
@TestPropertySource(properties = {
        "jwt.secret=test-jwt-secret-key-with-at-least-thirty-two-bytes",
        "app.frontend-url=http://localhost:5173"
})
class SecurityRbacIntegrationTest {

    private static final String STUDENT_JSON = """
            {"id":"ST-900","name":"Test Student","className":"Grade 10","section":"A","status":"Active","attendancePercent":95,"guardian":"Test Guardian"}
            """;

    private static final String HOMEWORK_JSON = """
            {"title":"Test HW","className":"Grade 10","dueDate":"2026-12-31","submitted":"0/30","status":"Pending"}
            """;

    private static final String FEE_JSON = """
            {"feeType":"Sports","amount":"NPR 1,000","status":"Pending"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private EmailVerificationService emailVerificationService;

    @MockBean
    private StudentService studentService;

    @MockBean
    private AcademicService academicService;

    @MockBean
    private DashboardService dashboardService;

    @MockBean
    private FeeService feeService;

    @MockBean
    private GenericApiService genericApiService;

    @Test
    void unauthenticatedRequestsReturn401Json() throws Exception {
        mockMvc.perform(get("/api/students"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Authentication required"));
    }

    @Test
    void invalidBearerTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/students")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Authentication required"));
    }

    @Test
    void unauthenticatedLoginReachesController() throws Exception {
        when(userRepository.findByUsernameIgnoreCase("missing")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("missing")).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content("""
                                {"username":"missing","password":"wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid credentials"));
    }

    @Test
    void corsPreflightIsPermitted() throws Exception {
        mockMvc.perform(options("/api/students")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk());
    }

    @Test
    void studentPermissionsAreEnforced() throws Exception {
        String token = "Bearer " + jwtUtil.generateToken("student", "STUDENT");
        when(studentService.findAll()).thenReturn(List.of());
        when(feeService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/students").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/fees").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/students").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON_VALUE).content(STUDENT_JSON))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/homework").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON_VALUE).content(HOMEWORK_JSON))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/admin").header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherPermissionsAreEnforced() throws Exception {
        String token = "Bearer " + jwtUtil.generateToken("teacher", "TEACHER");
        when(studentService.findAll()).thenReturn(List.of());
        when(academicService.createHomework(any())).thenReturn(
                new HomeworkEntity("Test HW", "Grade 10", "2026-12-31", "0/30", "Pending")
        );

        mockMvc.perform(get("/api/students").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/homework").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON_VALUE).content(HOMEWORK_JSON))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/students").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON_VALUE).content(STUDENT_JSON))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/fees").header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/admin").header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    void parentPermissionsAreEnforced() throws Exception {
        String token = "Bearer " + jwtUtil.generateToken("parent", "PARENT");
        when(feeService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/fees").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/fees").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON_VALUE).content(FEE_JSON))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/homework").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON_VALUE).content(HOMEWORK_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPermissionsAreEnforced() throws Exception {
        String token = "Bearer " + jwtUtil.generateToken("admin", "ADMIN");
        when(dashboardService.adminSummary()).thenReturn(
                new AdminDashboardResponse(1, 1, 1, 1, 95.0, List.of())
        );
        when(studentService.create(any())).thenReturn(
                new StudentEntity("ST-900", "Test Student", "Grade 10", "A", "Active", 95, "Test Guardian")
        );
        when(genericApiService.findAll("users")).thenReturn(List.of());

        mockMvc.perform(get("/api/dashboard/admin").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/students").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON_VALUE).content(STUDENT_JSON))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users").header("Authorization", token))
                .andExpect(status().isOk());
    }

    @Test
    void authMeRequiresJwtAndReturnsCurrentUser() throws Exception {
        UserEntity user = new UserEntity("U-1", "admin", "admin@school.com", "encoded", "ADMIN", "Active");
        when(userRepository.findByUsernameIgnoreCase("admin")).thenReturn(Optional.of(user));
        String token = "Bearer " + jwtUtil.generateToken("admin", "ADMIN");

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }
}
