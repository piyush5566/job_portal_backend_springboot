package com.jobportal.service;

import com.jobportal.model.User;
import com.jobportal.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Service
public class UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);
    
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private StorageService storageService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public ResponseEntity<?> createUser(com.jobportal.dto.UserRegistrationDTO registrationDTO) {
        // Validate required fields
        if (registrationDTO.getEmail() == null || registrationDTO.getEmail().trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Email is required");
        }
        if (registrationDTO.getUsername() == null || registrationDTO.getUsername().trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Username is required");
        }
        if (registrationDTO.getPassword() == null || registrationDTO.getPassword().trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Password is required");
        }

        // Validate password complexity
        com.jobportal.util.PasswordValidator.ValidationResult passwordValidation = 
            com.jobportal.util.PasswordValidator.validate(registrationDTO.getPassword());
        if (!passwordValidation.isValid()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(passwordValidation.getMessage());
        }
        if (registrationDTO.getRole() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Role is required");
        }

        // Check for duplicate email
        User existingUser = userRepository.findByEmail(registrationDTO.getEmail());
        if (existingUser != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Email already exists");
        }

        // Check for duplicate username
        User existingUsername = userRepository.findByUsername(registrationDTO.getUsername());
        if (existingUsername != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Username already exists");
        }

        // Create new user
        User user = new User();
        user.setUsername(registrationDTO.getUsername());
        user.setEmail(registrationDTO.getEmail());
        user.setPassword(passwordEncoder.encode(registrationDTO.getPassword()));
        user.setRole(registrationDTO.getRole().getValue());

        User saved = userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    public ResponseEntity<User> getProfile(UserDetails userDetails) {
        User user = userRepository.findByEmail(userDetails.getUsername());
        if (user == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        return ResponseEntity.ok(user);
    }

    public ResponseEntity<User> updateProfile(UserDetails userDetails, com.jobportal.dto.UserUpdateDTO updated) {
        User user = userRepository.findByEmail(userDetails.getUsername());
        if (user == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        
        if (updated.getUsername() != null && !updated.getUsername().trim().isEmpty()) {
            // Check for duplicate username if changed
            if (!Objects.equals(user.getUsername(), updated.getUsername())) {
                User existingUsername = userRepository.findByUsername(updated.getUsername());
                if (existingUsername != null) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).build();
                }
            }
            user.setUsername(updated.getUsername());
        }
        
        if (updated.getEmail() != null && !updated.getEmail().trim().isEmpty()) {
            // Check for duplicate email if changed
            if (!user.getEmail().equals(updated.getEmail())) {
                User existingEmail = userRepository.findByEmail(updated.getEmail());
                if (existingEmail != null) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).build();
                }
            }
            user.setEmail(updated.getEmail());
        }
        
        if (updated.getProfilePicture() != null) {
            user.setProfilePicture(updated.getProfilePicture());
        }
        
        userRepository.save(user);
        return ResponseEntity.ok(user);
    }

    public ResponseEntity<String> uploadProfilePicture(UserDetails userDetails, MultipartFile file) {
        try {
            // Check if userDetails is null (authentication failed)
            if (userDetails == null) {
                logger.error("Profile picture upload failed: UserDetails is null - authentication required");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Authentication required");
            }
            
            // Validate file before upload
            com.jobportal.util.FileValidationUtil.ValidationResult validation = 
                com.jobportal.util.FileValidationUtil.validateImageFile(file);
            if (!validation.isValid()) {
                logger.warn("Profile picture upload failed: File validation failed for user {}", userDetails.getUsername());
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(validation.getMessage());
            }
            
            // Find user by email
            User user = userRepository.findByEmail(userDetails.getUsername());
            if (user == null) {
                logger.error("Profile picture upload failed: User not found for email: {}", userDetails.getUsername());
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found");
            }
            
            // Upload file to storage
            String blobPath = storageService.uploadFileAndReturnPath(file, "profile-pictures");
            user.setProfilePicture(blobPath);
            userRepository.save(user);
            
            logger.info("Profile picture uploaded successfully for user: {}", userDetails.getUsername());
            return ResponseEntity.ok(blobPath);
        } catch (Exception e) {
            logger.error("Error uploading profile picture for user: {}", 
                userDetails != null ? userDetails.getUsername() : "unknown", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Upload failed: " + e.getMessage());
        }
    }

    public ResponseEntity<InputStreamResource> getProfilePicture(String filename) {
        try {
            // Sanitize filename to prevent path traversal attacks
            if (filename == null || filename.trim().isEmpty()) {
                return ResponseEntity.badRequest().build();
            }
            
            // Remove any path separators and dangerous characters
            String sanitized = filename.replaceAll("[/\\\\]", "").replaceAll("\\.\\.", "");
            
            // Validate filename format (UUID_originalName.ext with safe chars)
            // Allow alphanumeric, space, dash, underscore, parentheses, dot
            if (!sanitized.matches("^[a-zA-Z0-9 _().-]+\\.[a-zA-Z0-9]+$")) {
                return ResponseEntity.badRequest().build();
            }
            
            // Ensure filename doesn't exceed reasonable length
            if (sanitized.length() > 255) {
                return ResponseEntity.badRequest().build();
            }
            
            String blobName = "profile-pictures/" + sanitized;
            String contentType = storageService.getFileContentType(blobName);
            InputStream is = storageService.getFileStream(blobName);

            return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=" + filename)
                .contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic()) // Add this line for caching
                .body(new InputStreamResource(is));
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
}