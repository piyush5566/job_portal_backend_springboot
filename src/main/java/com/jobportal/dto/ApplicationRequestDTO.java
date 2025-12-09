package com.jobportal.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ApplicationRequestDTO {
    // userId is set automatically from JWT, but kept for backward compatibility
    private Long userId;
    
    @NotNull(message = "Job ID is required")
    private Long jobId;
    
    @Size(max = 500, message = "Resume URL must not exceed 500 characters")
    private String resume;
    
    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

    public ApplicationRequestDTO() {}

    public ApplicationRequestDTO(Long userId, Long jobId, String resume, String notes) {
        this.userId = userId;
        this.jobId = jobId;
        this.resume = resume;
        this.notes = notes;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public String getResume() {
        return resume;
    }

    public void setResume(String resume) {
        this.resume = resume;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}


