package com.projectx.backend.auth;

import com.projectx.backend.auth.dto.LoginRequest;
import com.projectx.backend.auth.service.LoginRateLimiter;
import com.projectx.backend.persistence.entity.User;
import com.projectx.backend.persistence.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test-jpa")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private LoginRateLimiter loginRateLimiter;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String ADMIN_EMAIL = "admin@example.com";
    private static final String ADMIN_PASSWORD = "ValidAdminPassword123!";

    @BeforeEach
    void setUp() {
        loginRateLimiter.resetAll();

        // Ensure authorized admin user exists with known password
        userRepository.findByEmailIgnoreCase(ADMIN_EMAIL).ifPresentOrElse(
                user -> {
                    user.setPasswordHash(passwordEncoder.encode(ADMIN_PASSWORD));
                    userRepository.save(user);
                },
                () -> {
                    userRepository.save(User.builder()
                            .email(ADMIN_EMAIL)
                            .passwordHash(passwordEncoder.encode(ADMIN_PASSWORD))
                            .build());
                }
        );
    }

    @Test
    @DisplayName("Direct API access to protected endpoints without authentication returns HTTP 401")
    void testUnauthenticatedAccessReturns401() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.error").value("Unauthorized"));

        mockMvc.perform(get("/api/sync/status"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/analytics/summary"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/history/snapshots"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Login with valid credentials succeeds and permits access to protected endpoints")
    void testSuccessfulLoginAndSessionAccess() throws Exception {
        LoginRequest req = LoginRequest.builder()
                .email(ADMIN_EMAIL)
                .password(ADMIN_PASSWORD)
                .build();

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session, "Session must be established on successful login");

        // Authenticated request to /api/auth/status
        mockMvc.perform(get("/api/auth/status").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL));

        // Authenticated request to /api/dashboard succeeds (not 401)
        mockMvc.perform(get("/api/dashboard").session(session))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Login with incorrect password returns HTTP 401 and decrements remaining attempts")
    void testIncorrectPasswordReturns401() throws Exception {
        LoginRequest req = LoginRequest.builder()
                .email(ADMIN_EMAIL)
                .password("WrongPassword999")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.error").value("Invalid email or password"))
                .andExpect(jsonPath("$.remainingAttempts").value(4));
    }

    @Test
    @DisplayName("Login with unrecognized email returns HTTP 401")
    void testUnrecognizedEmailReturns401() throws Exception {
        LoginRequest req = LoginRequest.builder()
                .email("intruder@example.com")
                .password("anyPassword")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.error").value("Invalid email or password"));
    }

    @Test
    @DisplayName("Logout invalidates server session and revokes access")
    void testLogoutInvalidatesSession() throws Exception {
        LoginRequest req = LoginRequest.builder()
                .email(ADMIN_EMAIL)
                .password(ADMIN_PASSWORD)
                .build();

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);

        // Logout
        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false));

        // Subsequent call is rejected
        mockMvc.perform(get("/api/dashboard").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Five consecutive failed logins trigger HTTP 429 lockout")
    void testRateLimitLockoutAfterFiveFailures() throws Exception {
        LoginRequest req = LoginRequest.builder()
                .email(ADMIN_EMAIL)
                .password("WrongPass")
                .build();

        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isUnauthorized());
        }

        // 5th failure triggers 401 and locks
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.remainingAttempts").value(0));

        // 6th attempt is blocked with 429 Too Many Requests
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.locked").value(true));
    }
}
