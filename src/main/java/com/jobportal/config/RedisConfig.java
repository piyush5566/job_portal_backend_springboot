package com.jobportal.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
public class RedisConfig {
    private static final Logger logger = LoggerFactory.getLogger(RedisConfig.class);

    @Value("${spring.data.redis.host}")
    private String redisHost;

    @Value("${spring.data.redis.port}")
    private int redisPort;

    private final Environment environment;
    private String redisPassword;

    public RedisConfig(Environment environment) {
        this.environment = environment;
    }

    /**
     * Validates Redis password configuration at startup.
     * In production profiles, ensures that REDIS_PASSWORD environment variable is set.
     */
    @PostConstruct
    public void validateRedisPassword() {
        // Read password directly from environment variable (not from application.properties)
        redisPassword = System.getenv("REDIS_PASSWORD");
        
        // Check if we're in a production profile
        String[] activeProfiles = environment.getActiveProfiles();
        boolean isProduction = false;
        for (String profile : activeProfiles) {
            if (profile != null && (profile.contains("prod") || profile.contains("production"))) {
                isProduction = true;
                break;
            }
        }
        
        // If no active profiles, check default profile
        if (activeProfiles.length == 0) {
            String defaultProfile = environment.getProperty("spring.profiles.active", "dev");
            isProduction = defaultProfile != null && (defaultProfile.contains("prod") || defaultProfile.contains("production"));
        }
        
        if (isProduction) {
            if (redisPassword == null || redisPassword.trim().isEmpty()) {
                String errorMsg = "REDIS_PASSWORD environment variable is required in production but is not set or is empty. " +
                                 "Please set REDIS_PASSWORD environment variable before starting the application.";
                logger.error(errorMsg);
                throw new IllegalStateException(errorMsg);
            }
            logger.info("Redis password validation passed for production environment");
        } else {
            if (redisPassword == null || redisPassword.trim().isEmpty()) {
                logger.warn("REDIS_PASSWORD environment variable is not set. Redis connection will be attempted without password.");
            } else {
                logger.info("Redis password loaded from environment variable");
            }
        }
    }

    @Bean
    public RedisConnectionFactory redisConnectionFactory() {
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
        config.setHostName(redisHost);
        config.setPort(redisPort);
        if (redisPassword != null && !redisPassword.trim().isEmpty()) {
            // Password is validated to be non-null and non-empty at this point
            final String password = redisPassword.trim();
            config.setPassword(password);
        }
        return new LettuceConnectionFactory(config);
    }

    @Bean
    public RedisTemplate<String, String> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(new StringRedisSerializer());
        template.afterPropertiesSet();
        return template;
    }
}

