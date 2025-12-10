package com.jobportal.config;

import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * ApplicationContextInitializer that loads .env files before Spring Boot processes application.properties.
 * This ensures environment variables from .env files are available when Spring resolves ${VAR:default} expressions.
 * 
 * Loading priority (later files override earlier ones):
 * 1. .env (base configuration)
 * 2. .env.local (local overrides, gitignored)
 * 3. .env.{profile} (profile-specific, e.g., .env.dev, .env.prod)
 */
public class DotenvApplicationContextInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    private static final Logger logger = LoggerFactory.getLogger(DotenvApplicationContextInitializer.class);
    
    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        ConfigurableEnvironment environment = applicationContext.getEnvironment();
        String[] activeProfiles = environment.getActiveProfiles();
        
        Map<String, Object> dotenvProperties = new HashMap<>();
        
        // Determine project root directory (where .env files should be located)
        String projectRoot = getProjectRoot();
        
        // Load .env files in priority order (later overrides earlier)
        // 1. Base .env file
        loadDotenvFile(projectRoot, ".env", dotenvProperties);
        
        // 2. .env.local (local overrides, typically gitignored)
        loadDotenvFile(projectRoot, ".env.local", dotenvProperties);
        
        // 3. Profile-specific .env files (e.g., .env.dev, .env.prod)
        if (activeProfiles.length > 0) {
            for (String profile : activeProfiles) {
                loadDotenvFile(projectRoot, ".env." + profile, dotenvProperties);
            }
        } else {
            // If no active profile, try default "dev" profile
            String defaultProfile = environment.getProperty("spring.profiles.active", "dev");
            if (defaultProfile != null && !defaultProfile.isEmpty()) {
                loadDotenvFile(projectRoot, ".env." + defaultProfile, dotenvProperties);
            }
        }
        
        // Add all loaded properties to Spring's environment
        if (!dotenvProperties.isEmpty()) {
            MapPropertySource dotenvPropertySource = new MapPropertySource("dotenv", dotenvProperties);
            environment.getPropertySources().addFirst(dotenvPropertySource);
            logger.info("Loaded {} environment variables from .env file(s)", dotenvProperties.size());
        } else {
            logger.debug("No .env files found or all .env files were empty");
        }
    }
    
    /**
     * Load a .env file if it exists and merge its properties into the map.
     * Later files override earlier ones.
     */
    private void loadDotenvFile(String projectRoot, String filename, Map<String, Object> properties) {
        File envFile = new File(projectRoot, filename);
        
        if (!envFile.exists() || !envFile.isFile()) {
            logger.debug(".env file not found: {}", envFile.getAbsolutePath());
            return;
        }
        
        try {
            Dotenv dotenv = Dotenv.configure()
                    .directory(projectRoot)
                    .filename(filename)
                    .ignoreIfMissing()
                    .load();
            
            // Merge properties (dotenv.get() returns null if key doesn't exist)
            dotenv.entries().forEach(entry -> {
                String key = entry.getKey();
                String value = entry.getValue();
                properties.put(key, value);
                // Also set as system property so it's available via System.getenv()
                System.setProperty(key, value);
                logger.debug("Loaded from {}: {}={}", filename, key, maskSensitiveValue(key, value));
            });
            
            logger.info("Loaded .env file: {}", envFile.getAbsolutePath());
        } catch (DotenvException e) {
            logger.warn("Failed to load .env file {}: {}", filename, e.getMessage());
        }
    }
    
    /**
     * Get the project root directory where .env files should be located.
     * This is typically the directory containing pom.xml or build.gradle.
     */
    private String getProjectRoot() {
        // Try to get the working directory (usually project root when running from IDE or maven)
        String userDir = System.getProperty("user.dir");
        
        // Verify it's likely the project root by checking for common files
        File userDirFile = new File(userDir);
        if (userDirFile.exists() && (new File(userDirFile, "pom.xml").exists() || 
                                     new File(userDirFile, "build.gradle").exists() ||
                                     new File(userDirFile, ".git").exists())) {
            return userDir;
        }
        
        // Fallback: try parent directory (in case we're in a subdirectory)
        File parentDir = userDirFile.getParentFile();
        if (parentDir != null && (new File(parentDir, "pom.xml").exists() || 
                                  new File(parentDir, "build.gradle").exists())) {
            return parentDir.getAbsolutePath();
        }
        
        // Last resort: use current working directory
        logger.warn("Could not determine project root, using current directory: {}", userDir);
        return userDir;
    }
    
    /**
     * Mask sensitive values in logs (passwords, secrets, keys, etc.)
     */
    private String maskSensitiveValue(String key, String value) {
        if (value == null || value.isEmpty()) {
            return "[empty]";
        }
        
        String lowerKey = key.toLowerCase();
        if (lowerKey.contains("password") || 
            lowerKey.contains("secret") || 
            lowerKey.contains("key") || 
            lowerKey.contains("token") ||
            lowerKey.contains("credential")) {
            if (value.length() <= 8) {
                return "***";
            }
            return value.substring(0, 4) + "..." + value.substring(value.length() - 4);
        }
        
        return value;
    }
}




