package com.jobportal.service;

import com.jobportal.model.User;
import com.jobportal.repository.UserRepository;
import com.jobportal.util.CookieUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class AuthService {
    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);
    
    @Value("${jwt.secret}")
    private String secretKey;
    @Value("${jwt.access-token.expiration.ms}")
    private long accessTokenExpirationMs;
    @Value("${jwt.refresh-token.expiration.ms}")
    private long refreshTokenExpirationMs;
    
    // Account lockout configuration
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_DURATION_MINUTES = 15;

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private RefreshTokenService refreshTokenService;
    @Autowired
    private CookieUtil cookieUtil;
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    // Redis key prefixes (matching RefreshTokenService)
    private static final String REFRESH_TOKEN_PREFIX = "refresh_token:";
    private static final String USER_TOKEN_PREFIX = "user_tokens:";

    public ResponseEntity<?> login(String email, String password, HttpServletResponse response) {
        // Use the more efficient findByEmail method
        Optional<User> userOpt = Optional.ofNullable(userRepository.findByEmail(email));
        
        if (userOpt.isEmpty()) {
            // Don't reveal if user exists or not (security best practice)
            return ResponseEntity.status(401).body("Invalid credentials");
        }
        
        User user = userOpt.get();
        
        // Check if account is locked
        if (user.getAccountLockedUntil() != null && user.getAccountLockedUntil().isAfter(LocalDateTime.now())) {
            long minutesRemaining = java.time.Duration.between(LocalDateTime.now(), user.getAccountLockedUntil()).toMinutes();
            return ResponseEntity.status(423).body("Account is locked. Please try again in " + minutesRemaining + " minute(s).");
        }
        
        // If lockout period has passed, atomically reset the lockout and reload user
        if (user.getAccountLockedUntil() != null && user.getAccountLockedUntil().isBefore(LocalDateTime.now())) {
            userRepository.resetLockoutFields(email);
            // Reload user to get fresh state
            user = userRepository.findByEmail(email);
            if (user == null) {
                return ResponseEntity.status(401).body("Invalid credentials");
            }
        }
        
        // Verify password
        boolean passwordValid = passwordEncoder.matches(password, user.getPassword());
        
        // Perform the same operations in both paths to normalize execution time
        // This prevents timing attacks that could distinguish valid from invalid credentials
        
        if (passwordValid) {
            // Successful login - atomically reset failed attempts
            userRepository.resetLockoutFields(email);
            logger.debug("User login successful for email: {}", email);
        } else {
            // Failed login - atomically increment failed attempts
            userRepository.incrementFailedLoginAttempts(email);
        }
        
        // Reload user to get fresh state (needed for both success and failure paths)
        user = userRepository.findByEmail(email);
        if (user == null) {
            return ResponseEntity.status(401).body("Invalid credentials");
        }
        
        // Always generate tokens to normalize execution time (timing attack mitigation)
        String accessToken = generateAccessToken(user);
        String refreshToken;
        
        if (passwordValid) {
            // Successful login - generate and store refresh token in Redis
            refreshToken = refreshTokenService.generateRefreshToken(user.getEmail());
        } else {
            // Failed login - perform dummy Redis operations to match timing
            // Generate a dummy token and perform same Redis operations but don't store it
            refreshToken = UUID.randomUUID().toString();
            performDummyRedisOperations(refreshToken, user.getEmail());
        }
        
        // Always create cookie objects to normalize execution time
        int accessTokenMaxAge = (int) (accessTokenExpirationMs / 1000);
        int refreshTokenMaxAge = (int) (refreshTokenExpirationMs / 1000);
        jakarta.servlet.http.Cookie accessTokenCookie = cookieUtil.createAccessTokenCookie(accessToken, accessTokenMaxAge);
        jakarta.servlet.http.Cookie refreshTokenCookie = cookieUtil.createRefreshTokenCookie(refreshToken, refreshTokenMaxAge);
        
        // Handle response based on password validation
        if (passwordValid) {
            // Successful login - add cookies to response
            response.addCookie(accessTokenCookie);
            response.addCookie(refreshTokenCookie);
            
            // Return success message (no token in body for security)
            Map<String, String> responseBody = new HashMap<>();
            responseBody.put("message", "Login successful");
            return ResponseEntity.ok(responseBody);
        } else {
            // Failed login - don't add cookies, but perform same operations for timing normalization
            int currentFailedAttempts = (user.getFailedLoginAttempts() == null ? 0 : user.getFailedLoginAttempts());
            
            // Lock account if max attempts reached (using atomic operation)
            if (currentFailedAttempts >= MAX_FAILED_ATTEMPTS) {
                LocalDateTime lockoutUntil = LocalDateTime.now().plusMinutes(LOCKOUT_DURATION_MINUTES);
                userRepository.setAccountLockout(email, lockoutUntil);
                logger.warn("Account locked for email: {} after {} failed attempts", email, currentFailedAttempts);
                return ResponseEntity.status(423).body("Account has been locked due to too many failed login attempts. Please try again in " + LOCKOUT_DURATION_MINUTES + " minutes.");
            } else {
                logger.warn("Failed login attempt {} for email: {}", currentFailedAttempts, email);
                return ResponseEntity.status(401).body("Invalid credentials");
            }
        }
    }

    /**
     * Perform dummy Redis operations to match the timing of generateRefreshToken
     * This prevents timing attacks by normalizing execution time in failure paths
     * @param dummyToken A dummy token UUID (not stored)
     * @param userEmail User email for dummy operations
     */
    private void performDummyRedisOperations(String dummyToken, String userEmail) {
        String dummyKey = REFRESH_TOKEN_PREFIX + dummyToken;
        String dummyUserTokensKey = USER_TOKEN_PREFIX + userEmail;
        
        // Perform the same Redis operations as generateRefreshToken but with immediate expiration
        // This matches the execution time without storing a valid token
        redisTemplate.opsForValue().set(dummyKey, userEmail, 1, TimeUnit.MILLISECONDS);
        redisTemplate.opsForSet().add(dummyUserTokensKey, dummyToken);
        redisTemplate.expire(dummyUserTokensKey, 1, TimeUnit.MILLISECONDS);
        
        // Immediately clean up the dummy token
        redisTemplate.delete(dummyKey);
        redisTemplate.opsForSet().remove(dummyUserTokensKey, dummyToken);
    }

    /**
     * Generate a new access token for a user
     */
    private String generateAccessToken(User user) {
        byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
        return Jwts.builder()
                .setSubject(user.getEmail())
                .claim("role", user.getRole())
                .claim("username", user.getUsername())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + accessTokenExpirationMs))
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(keyBytes))
                .compact();
    }

    /**
     * Refresh access token using refresh token
     */
    public ResponseEntity<?> refreshToken(String refreshToken, HttpServletResponse response) {
        if (refreshToken == null || refreshToken.isEmpty()) {
            return ResponseEntity.status(401).body("Refresh token is required");
        }

        // Validate refresh token from Redis
        String userEmail = refreshTokenService.validateRefreshToken(refreshToken);
        if (userEmail == null) {
            return ResponseEntity.status(401).body("Invalid or expired refresh token");
        }

        // Get user from database
        User user = userRepository.findByEmail(userEmail);
        if (user == null) {
            return ResponseEntity.status(401).body("User not found");
        }

        // Check if account is locked
        if (user.getAccountLockedUntil() != null && user.getAccountLockedUntil().isAfter(LocalDateTime.now())) {
            // Revoke the refresh token since account is locked
            refreshTokenService.revokeRefreshToken(refreshToken);
            long minutesRemaining = java.time.Duration.between(LocalDateTime.now(), user.getAccountLockedUntil()).toMinutes();
            logger.warn("Refresh token attempt blocked for locked account: {}", userEmail);
            return ResponseEntity.status(423).body("Account is locked. Please try again in " + minutesRemaining + " minute(s).");
        }

        // If lockout period has passed, atomically reset the lockout and reload user
        if (user.getAccountLockedUntil() != null && user.getAccountLockedUntil().isBefore(LocalDateTime.now())) {
            userRepository.resetLockoutFields(userEmail);
            // Reload user to get fresh state
            user = userRepository.findByEmail(userEmail);
            if (user == null) {
                refreshTokenService.revokeRefreshToken(refreshToken);
                return ResponseEntity.status(401).body("User not found");
            }
        }

        // Generate new access token
        String newAccessToken = generateAccessToken(user);

        // Optionally rotate refresh token (generate new, delete old)
        String newRefreshToken = refreshTokenService.rotateRefreshToken(refreshToken, userEmail);

        // Set new cookies
        int accessTokenMaxAge = (int) (accessTokenExpirationMs / 1000);
        int refreshTokenMaxAge = (int) (refreshTokenExpirationMs / 1000);

        response.addCookie(cookieUtil.createAccessTokenCookie(newAccessToken, accessTokenMaxAge));
        response.addCookie(cookieUtil.createRefreshTokenCookie(newRefreshToken, refreshTokenMaxAge));

        Map<String, String> responseBody = new HashMap<>();
        responseBody.put("message", "Token refreshed successfully");
        return ResponseEntity.ok(responseBody);
    }

    /**
     * Logout user by revoking refresh token
     */
    public ResponseEntity<?> logout(String refreshToken, HttpServletResponse response) {
        if (refreshToken != null && !refreshToken.isEmpty()) {
            refreshTokenService.revokeRefreshToken(refreshToken);
        }

        // Clear cookies
        response.addCookie(cookieUtil.deleteCookie("access_token"));
        response.addCookie(cookieUtil.deleteCookie("refresh_token"));

        Map<String, String> responseBody = new HashMap<>();
        responseBody.put("message", "Logout successful");
        return ResponseEntity.ok(responseBody);
    }
}