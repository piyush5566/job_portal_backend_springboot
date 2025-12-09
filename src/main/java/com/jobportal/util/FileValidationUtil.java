package com.jobportal.util;

import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

public class FileValidationUtil {
    // Allowed image file extensions
    private static final List<String> ALLOWED_EXTENSIONS = Arrays.asList(
        "jpg", "jpeg", "png", "gif", "webp"
    );
    
    // Allowed MIME types for images
    private static final List<String> ALLOWED_MIME_TYPES = Arrays.asList(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/gif",
        "image/webp"
    );
    
    // Maximum file size in bytes (10MB)
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
    
    public static ValidationResult validateImageFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return new ValidationResult(false, "File is required");
        }
        
        // Check file size
        if (file.getSize() > MAX_FILE_SIZE) {
            return new ValidationResult(false, "File size exceeds maximum allowed size (10MB)");
        }
        
        // Check file extension
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isEmpty()) {
            return new ValidationResult(false, "File name is required");
        }
        
        String extension = getFileExtension(originalFilename).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            return new ValidationResult(false, 
                "File type not allowed. Allowed types: " + String.join(", ", ALLOWED_EXTENSIONS));
        }
        
        // Check MIME type
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            return new ValidationResult(false, 
                "File MIME type not allowed. Allowed types: " + String.join(", ", ALLOWED_MIME_TYPES));
        }
        
        // Basic content validation - check if it starts with image magic bytes
        if (!isImageFile(file)) {
            return new ValidationResult(false, "File does not appear to be a valid image");
        }
        
        return new ValidationResult(true, "File is valid");
    }
    
    private static String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex > 0 && lastDotIndex < filename.length() - 1) {
            return filename.substring(lastDotIndex + 1);
        }
        return "";
    }
    
    private static boolean isImageFile(MultipartFile file) {
        try (BufferedInputStream bis = new BufferedInputStream(file.getInputStream())) {
            // Mark the stream so we can reset it after reading
            bis.mark(12);
            
            // Read only the first 12 bytes (sufficient for all image type checks including WebP)
            byte[] bytes = new byte[12];
            int bytesRead = bis.read(bytes);
            
            // Reset the stream to make it reusable for subsequent operations
            bis.reset();
            
            // Check if we read at least 4 bytes (minimum needed for basic signature checks)
            if (bytesRead < 4) {
                return false;
            }
            
            // Check for common image file signatures
            // JPEG: FF D8 FF
            if (bytes[0] == (byte)0xFF && bytes[1] == (byte)0xD8 && bytes[2] == (byte)0xFF) {
                return true;
            }
            // PNG: 89 50 4E 47
            if (bytes[0] == (byte)0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
                return true;
            }
            // GIF: 47 49 46 38
            if (bytes[0] == 0x47 && bytes[1] == 0x49 && bytes[2] == 0x46 && bytes[3] == 0x38) {
                return true;
            }
            // WebP: Check for RIFF header
            if (bytesRead >= 12 && 
                bytes[0] == 0x52 && bytes[1] == 0x49 && bytes[2] == 0x46 && bytes[3] == 0x46 &&
                bytes[8] == 0x57 && bytes[9] == 0x45 && bytes[10] == 0x42 && bytes[11] == 0x50) {
                return true;
            }
            
            return false;
        } catch (IOException e) {
            return false;
        }
    }
    
    public static class ValidationResult {
        private final boolean valid;
        private final String message;
        
        public ValidationResult(boolean valid, String message) {
            this.valid = valid;
            this.message = message;
        }
        
        public boolean isValid() {
            return valid;
        }
        
        public String getMessage() {
            return message;
        }
    }
}


