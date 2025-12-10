package com.jobportal.dto;

import com.jobportal.model.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ApplicationStatusUpdateDTO {
    @NotNull(message = "Status is required")
    private ApplicationStatus status;
    
    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

    public ApplicationStatusUpdateDTO() {}

    public ApplicationStatusUpdateDTO(ApplicationStatus status, String notes) {
        this.status = status;
        this.notes = notes;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public void setStatus(ApplicationStatus status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}






