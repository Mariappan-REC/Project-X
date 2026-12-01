package com.projectx.backend.auth.controller;

import com.projectx.backend.auth.dto.AuthStatusResponse;
import com.projectx.backend.auth.dto.LoginRequest;
import com.projectx.backend.auth.service.LoginRateLimiter;
import com.projectx.backend.persistence.entity.User;
import com.projectx.backend.persistence.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

/**
 * Controller providing secure authentication endpoints for Project X.
 * Supports email/password authentication for the single authorized administrator,
 * server-side session management, login rate limiting, and session status introspection.
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final LoginRateLimiter loginRateLimiter;
    private final ObjectProvider<UserRepository> userRepositoryProvider;
    private final String authorizedAdminEmail;

    public AuthController(AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          LoginRateLimiter loginRateLimiter,
                          ObjectProvider<UserRepository> userRepositoryProvider,
                          @Value("${projectx.admin.email:admin@example.com}") String adminEmail) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.loginRateLimiter = loginRateLimiter;
        this.userRepositoryProvider = userRepositoryProvider;
        this.authorizedAdminEmail = (adminEmail != null && !adminEmail.isBlank()) ? adminEmail.trim().toLowerCase() : "admin@example.com";
    }

    /**
     * Authenticates administrator credentials and establishes a server-side session.
     */
    @PostMapping("/login")
    public ResponseEntity<AuthStatusResponse> login(@RequestBody(required = false) LoginRequest request,
                                                    HttpServletRequest httpRequest,
                                                    HttpServletResponse httpResponse) {
        String clientIp = resolveClientIp(httpRequest);

        if (request == null || request.getEmail() == null || request.getEmail().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(AuthStatusResponse.builder()
                            .authenticated(false)
                            .error("Email and password are required")
                            .timestamp(Instant.now())
                            .build());
        }

        String rawEmail = request.getEmail().trim();
        String normalizedEmail = rawEmail.toLowerCase();

        // Rate limit check
        if (loginRateLimiter.isBlocked(clientIp) || loginRateLimiter.isBlocked(normalizedEmail)) {
            long remainingSeconds = Math.max(loginRateLimiter.getBlockedRemainingSeconds(clientIp),
                    loginRateLimiter.getBlockedRemainingSeconds(normalizedEmail));
            log.warn("Blocked login attempt from IP {} for account {}. Lockout active for {} seconds.", clientIp, normalizedEmail, remainingSeconds);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(AuthStatusResponse.builder()
                            .authenticated(false)
                            .locked(true)
                            .error("Too many failed login attempts. Account temporarily locked for 15 minutes.")
                            .timestamp(Instant.now())
                            .build());
        }

        // Single-user administrator check
        if (!normalizedEmail.equalsIgnoreCase(authorizedAdminEmail)) {
            loginRateLimiter.recordFailure(clientIp);
            loginRateLimiter.recordFailure(normalizedEmail);
            log.warn("Unauthorized login attempt for unrecognized email {} from IP {}", normalizedEmail, clientIp);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(AuthStatusResponse.builder()
                            .authenticated(false)
                            .error("Invalid email or password")
                            .remainingAttempts(loginRateLimiter.getRemainingAttempts(clientIp))
                            .timestamp(Instant.now())
                            .build());
        }

        try {
            Authentication authInput = new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword());
            Authentication authResult = authenticationManager.authenticate(authInput);

            // Authentication succeeded: clear rate limits
            loginRateLimiter.recordSuccess(clientIp);
            loginRateLimiter.recordSuccess(normalizedEmail);

            // Establish secure server-side session with fixation protection
            httpRequest.getSession(true); // Ensure session exists
            httpRequest.changeSessionId();

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authResult);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, httpRequest, httpResponse);

            // Record last login timestamp if repository is available
            UserRepository repo = userRepositoryProvider.getIfAvailable();
            if (repo != null) {
                repo.findByEmailIgnoreCase(normalizedEmail).ifPresent(user -> {
                    user.setLastLoginAt(Instant.now());
                    repo.save(user);
                });
            }

            log.info("Administrator '{}' authenticated successfully from IP {}", normalizedEmail, clientIp);

            return ResponseEntity.ok(AuthStatusResponse.builder()
                    .authenticated(true)
                    .email(normalizedEmail)
                    .role("ADMIN")
                    .message("Authentication successful")
                    .timestamp(Instant.now())
                    .build());

        } catch (BadCredentialsException ex) {
            loginRateLimiter.recordFailure(clientIp);
            loginRateLimiter.recordFailure(normalizedEmail);
            int remaining = loginRateLimiter.getRemainingAttempts(clientIp);
            log.warn("Failed login attempt for {} from IP {}. Remaining attempts: {}", normalizedEmail, clientIp, remaining);

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(AuthStatusResponse.builder()
                            .authenticated(false)
                            .error("Invalid email or password")
                            .remainingAttempts(remaining)
                            .timestamp(Instant.now())
                            .build());
        } catch (Exception ex) {
            log.error("Authentication error for {}: {}", normalizedEmail, ex.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(AuthStatusResponse.builder()
                            .authenticated(false)
                            .error("Authentication service error")
                            .timestamp(Instant.now())
                            .build());
        }
    }

    /**
     * Terminates the server-side session and invalidates the session cookie.
     */
    @PostMapping("/logout")
    public ResponseEntity<AuthStatusResponse> logout(HttpServletRequest request, HttpServletResponse response) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            new SecurityContextLogoutHandler().logout(request, response, auth);
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();

        return ResponseEntity.ok(AuthStatusResponse.builder()
                .authenticated(false)
                .message("Successfully logged out")
                .timestamp(Instant.now())
                .build());
    }

    /**
     * Checks current session authentication status.
     * Non-mutating and safe for initial frontend application bootstrap.
     */
    @GetMapping({"/status", "/me"})
    public ResponseEntity<AuthStatusResponse> getStatus(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAuthenticated = auth != null
                && auth.isAuthenticated()
                && !"anonymousUser".equals(auth.getPrincipal());

        if (isAuthenticated) {
            return ResponseEntity.ok(AuthStatusResponse.builder()
                    .authenticated(true)
                    .email(auth.getName())
                    .role("ADMIN")
                    .timestamp(Instant.now())
                    .build());
        }

        return ResponseEntity.ok(AuthStatusResponse.builder()
                .authenticated(false)
                .timestamp(Instant.now())
                .build());
    }

    /**
     * Returns CSRF token information for client requests.
     */
    @GetMapping("/csrf")
    public ResponseEntity<Map<String, String>> getCsrfToken(HttpServletRequest request) {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            return ResponseEntity.ok(Map.of(
                    "token", token.getToken(),
                    "headerName", token.getHeaderName(),
                    "parameterName", token.getParameterName()
            ));
        }
        return ResponseEntity.ok(Map.of("message", "CSRF token not required"));
    }

    private String resolveClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isBlank()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}
