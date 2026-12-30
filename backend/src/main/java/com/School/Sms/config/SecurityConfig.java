package com.School.Sms.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.util.Map;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter, ObjectMapper objectMapper) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .httpBasic(httpBasic -> httpBasic.disable())
                .formLogin(formLogin -> formLogin.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            objectMapper.writeValue(
                                    response.getOutputStream(),
                                    Map.of("status", 401, "error", "Authentication required")
                            );
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            objectMapper.writeValue(
                                    response.getOutputStream(),
                                    Map.of("status", 403, "error", "Access denied")
                            );
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/auth/verify-email",
                                "/api/auth/resend-verification"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                        .requestMatchers("/api/dashboard/admin").hasRole("ADMIN")
                        .requestMatchers(
                                "/api/users", "/api/users/**",
                                "/api/roles", "/api/roles/**",
                                "/api/delete-account", "/api/delete-account/**",
                                "/api/payroll", "/api/payroll/**",
                                "/api/accounts", "/api/accounts/**",
                                "/api/expenses", "/api/expenses/**",
                                "/api/income", "/api/income/**",
                                "/api/income-category", "/api/income-category/**",
                                "/api/transfers", "/api/transfers/**",
                                "/api/fees-group", "/api/fees-group/**",
                                "/api/fees-type", "/api/fees-type/**",
                                "/api/fees-master", "/api/fees-master/**",
                                "/api/fees-assign", "/api/fees-assign/**",
                                "/api/collect-fees", "/api/collect-fees/**",
                                "/api/fees-report", "/api/fees-report/**"
                        ).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/fees", "/api/fees/**").hasAnyRole("ADMIN", "STUDENT", "PARENT")
                        .requestMatchers("/api/fees", "/api/fees/**").hasRole("ADMIN")
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/attendance", "/api/attendance/**",
                                "/api/exams", "/api/exams/**",
                                "/api/homework", "/api/homework/**",
                                "/api/assignments", "/api/assignments/**",
                                "/api/syllabus", "/api/syllabus/**",
                                "/api/routine", "/api/routine/**",
                                "/api/notices", "/api/notices/**"
                        ).authenticated()
                        .requestMatchers(
                                "/api/attendance", "/api/attendance/**",
                                "/api/exams", "/api/exams/**",
                                "/api/homework", "/api/homework/**",
                                "/api/assignments", "/api/assignments/**",
                                "/api/syllabus", "/api/syllabus/**",
                                "/api/routine", "/api/routine/**",
                                "/api/notices", "/api/notices/**"
                        ).hasAnyRole("ADMIN", "TEACHER")
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/students", "/api/students/**",
                                "/api/teachers", "/api/teachers/**",
                                "/api/parents", "/api/parents/**",
                                "/api/classes", "/api/classes/**",
                                "/api/sections", "/api/sections/**",
                                "/api/subjects", "/api/subjects/**",
                                "/api/academics/dashboard",
                                "/api/menu-items", "/api/menu-items/**"
                        ).authenticated()
                        .requestMatchers(
                                "/api/students", "/api/students/**",
                                "/api/teachers", "/api/teachers/**",
                                "/api/parents", "/api/parents/**",
                                "/api/classes", "/api/classes/**",
                                "/api/sections", "/api/sections/**",
                                "/api/subjects", "/api/subjects/**",
                                "/api/menu-items", "/api/menu-items/**"
                        ).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .requestMatchers("/api/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
