package com.jobportal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UserUpdateDTO {
    @Size(min = 3, max = 30, message = "Username must be between 3 and 30 characters")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username can only contain letters, numbers, and underscores")
    private String username;
    
    @Email(message = "Email must be a valid email address")
    private String email;
    
    @Size(max = 255, message = "Profile picture path/URL must not exceed 255 characters")
    @Pattern(regexp = "^(|https?://[^\\s]+|[a-zA-Z0-9 _().-]+(/[a-zA-Z0-9 _().-]+)*)$", 
             message = "Profile picture must be a valid URL (http:// or https://) or a valid blob path")
    private String profilePicture;

    public UserUpdateDTO() {}

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getProfilePicture() {
        return profilePicture;
    }

    public void setProfilePicture(String profilePicture) {
        this.profilePicture = profilePicture;
    }
}


