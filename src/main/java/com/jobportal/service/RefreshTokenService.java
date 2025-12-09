package com.jobportal.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class RefreshTokenService {

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Value("${jwt.refresh-token.expiration.ms}")
    private long refreshTokenExpirationMs;

    private static final String REFRESH_TOKEN_PREFIX = "refresh_token:";
    private static final String USER_TOKEN_PREFIX = "user_tokens:";

    // Lua script to atomically generate and store a refresh token
    private static final String GENERATE_REFRESH_TOKEN_SCRIPT =
        "local tokenKey = KEYS[1]\n" +
        "local userTokensKey = KEYS[2]\n" +
        "local userEmail = ARGV[1]\n" +
        "local refreshToken = ARGV[2]\n" +
        "local expirationMs = tonumber(ARGV[3])\n" +
        "local expirationSeconds = math.floor(expirationMs / 1000)\n" +
        "\n" +
        "redis.call('SET', tokenKey, userEmail, 'PX', expirationMs)\n" +
        "redis.call('SADD', userTokensKey, refreshToken)\n" +
        "redis.call('EXPIRE', userTokensKey, expirationSeconds)\n" +
        "return 1";

    // Lua script to atomically revoke a refresh token
    private static final String REVOKE_REFRESH_TOKEN_SCRIPT =
        "local tokenKey = KEYS[1]\n" +
        "local tokenPrefix = ARGV[1]\n" +
        "local userPrefix = ARGV[2]\n" +
        "local refreshToken = ARGV[3]\n" +
        "local userEmail = redis.call('GET', tokenKey)\n" +
        "if userEmail then\n" +
        "    local userTokensKey = userPrefix .. userEmail\n" +
        "    redis.call('DEL', tokenKey)\n" +
        "    redis.call('SREM', userTokensKey, refreshToken)\n" +
        "    return userEmail\n" +
        "else\n" +
        "    return nil\n" +
        "end";

    // Lua script to atomically revoke all tokens for a user
    private static final String REVOKE_ALL_USER_TOKENS_SCRIPT =
        "local userTokensKey = KEYS[1]\n" +
        "local tokens = redis.call('SMEMBERS', userTokensKey)\n" +
        "local count = 0\n" +
        "if tokens then\n" +
        "    for i, token in ipairs(tokens) do\n" +
        "        local tokenKey = ARGV[1] .. token\n" +
        "        redis.call('DEL', tokenKey)\n" +
        "        count = count + 1\n" +
        "    end\n" +
        "end\n" +
        "redis.call('DEL', userTokensKey)\n" +
        "return count";

    // Lua script to atomically rotate a refresh token
    private static final String ROTATE_REFRESH_TOKEN_SCRIPT =
        "local oldTokenKey = KEYS[1]\n" +
        "local userEmail = ARGV[1]\n" +
        "local oldToken = ARGV[2]\n" +
        "local newToken = ARGV[3]\n" +
        "local expirationMs = tonumber(ARGV[4])\n" +
        "local expirationSeconds = math.floor(expirationMs / 1000)\n" +
        "\n" +
        "local existingEmail = redis.call('GET', oldTokenKey)\n" +
        "if not existingEmail or existingEmail ~= userEmail then\n" +
        "    return nil\n" +
        "end\n" +
        "\n" +
        "local userTokensKey = KEYS[2]\n" +
        "local newTokenKey = ARGV[5] .. newToken\n" +
        "\n" +
        "redis.call('DEL', oldTokenKey)\n" +
        "redis.call('SREM', userTokensKey, oldToken)\n" +
        "redis.call('SET', newTokenKey, userEmail, 'PX', expirationMs)\n" +
        "redis.call('SADD', userTokensKey, newToken)\n" +
        "redis.call('EXPIRE', userTokensKey, expirationSeconds)\n" +
        "return newToken";

    /**
     * Generate and store a refresh token in Redis
     * @param userEmail The email of the user
     * @return The generated refresh token
     */
    public String generateRefreshToken(String userEmail) {
        String refreshToken = UUID.randomUUID().toString();
        String tokenKey = REFRESH_TOKEN_PREFIX + refreshToken;
        String userTokensKey = USER_TOKEN_PREFIX + userEmail;
        
        // Execute Lua script atomically
        RedisScript<Long> script = new DefaultRedisScript<>(GENERATE_REFRESH_TOKEN_SCRIPT, Long.class);
        List<String> keys = List.of(tokenKey, userTokensKey);
        String[] args = {userEmail, refreshToken, String.valueOf(refreshTokenExpirationMs)};
        
        redisTemplate.execute(script, keys, (Object[]) args);
        
        return refreshToken;
    }

    /**
     * Validate and retrieve user email from refresh token
     * @param refreshToken The refresh token to validate
     * @return User email if token is valid, null otherwise
     */
    public String validateRefreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isEmpty()) {
            return null;
        }
        
        String key = REFRESH_TOKEN_PREFIX + refreshToken;
        String userEmail = redisTemplate.opsForValue().get(key);
        
        if (userEmail == null) {
            // Token doesn't exist or has expired
            return null;
        }
        
        return userEmail;
    }

    /**
     * Revoke a specific refresh token
     * @param refreshToken The refresh token to revoke
     */
    public void revokeRefreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isEmpty()) {
            return;
        }
        
        String tokenKey = REFRESH_TOKEN_PREFIX + refreshToken;
        
        // Execute Lua script atomically
        RedisScript<String> script = new DefaultRedisScript<>(REVOKE_REFRESH_TOKEN_SCRIPT, String.class);
        List<String> keys = List.of(tokenKey);
        String[] args = {REFRESH_TOKEN_PREFIX, USER_TOKEN_PREFIX, refreshToken};
        
        redisTemplate.execute(script, keys, (Object[]) args);
    }

    /**
     * Revoke all refresh tokens for a user (e.g., on password change)
     * @param userEmail The email of the user
     */
    public void revokeAllUserTokens(String userEmail) {
        String userTokensKey = USER_TOKEN_PREFIX + userEmail;
        
        // Execute Lua script atomically
        RedisScript<Long> script = new DefaultRedisScript<>(REVOKE_ALL_USER_TOKENS_SCRIPT, Long.class);
        List<String> keys = List.of(userTokensKey);
        String[] args = {REFRESH_TOKEN_PREFIX};
        
        redisTemplate.execute(script, keys, (Object[]) args);
    }

    /**
     * Rotate refresh token: delete old token and create new one
     * @param oldRefreshToken The old refresh token to revoke
     * @param userEmail The email of the user
     * @return The new refresh token
     */
    public String rotateRefreshToken(String oldRefreshToken, String userEmail) {
        if (oldRefreshToken == null || oldRefreshToken.isEmpty() || userEmail == null || userEmail.isEmpty()) {
            return null;
        }
        
        String newRefreshToken = UUID.randomUUID().toString();
        String oldTokenKey = REFRESH_TOKEN_PREFIX + oldRefreshToken;
        String userTokensKey = USER_TOKEN_PREFIX + userEmail;
        
        // Execute Lua script atomically to rotate token
        RedisScript<String> script = new DefaultRedisScript<>(ROTATE_REFRESH_TOKEN_SCRIPT, String.class);
        List<String> keys = List.of(oldTokenKey, userTokensKey);
        String[] args = {
            userEmail,
            oldRefreshToken,
            newRefreshToken,
            String.valueOf(refreshTokenExpirationMs),
            REFRESH_TOKEN_PREFIX
        };
        
        String result = redisTemplate.execute(script, keys, (Object[]) args);
        
        // Return new token if rotation succeeded, null otherwise
        return result != null ? newRefreshToken : null;
    }
}

