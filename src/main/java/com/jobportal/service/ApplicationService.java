package com.jobportal.service;

import com.jobportal.dto.ApplicationRequestDTO;
import com.jobportal.dto.ApplicationResponseDTO;
import com.jobportal.dto.ApplicationStatusUpdateDTO;
import com.jobportal.dto.UserRole;
import com.jobportal.model.Application;
import com.jobportal.model.ApplicationStatus;
import com.jobportal.model.Job;
import com.jobportal.model.User;
import com.jobportal.repository.ApplicationRepository;
import com.jobportal.repository.JobRepository;
import com.jobportal.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class ApplicationService {
    @Autowired
    private ApplicationRepository applicationRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JobRepository jobRepository;

    public List<ApplicationResponseDTO> getAllApplications(UserDetails userDetails) {
        User currentUser = userRepository.findByEmail(userDetails.getUsername());
        if (currentUser == null) {
            return List.of();
        }

        List<Application> applications;
        if (UserRole.EMPLOYER.getValue().equals(currentUser.getRole())) {
            // Employers see applications for jobs they created
            applications = applicationRepository.findByJobCompany(currentUser.getUsername());
        } else {
            // Job seekers see only their own applications
            applications = applicationRepository.findByUserId(currentUser.getId());
        }

        return applications.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public ResponseEntity<?> createApplication(ApplicationRequestDTO requestDTO, UserDetails userDetails) {
        // Get authenticated user (don't trust client-provided userId)
        User user = userRepository.findByEmail(userDetails.getUsername());
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not found");
        }

        // Validate and fetch job
        Job job = jobRepository.findById(requestDTO.getJobId())
                .orElse(null);
        if (job == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Job not found");
        }

        // Check for duplicate application
        boolean duplicateExists = applicationRepository.existsByUserIdAndJobId(user.getId(), requestDTO.getJobId());
        if (duplicateExists) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Application already exists for this job");
        }

        // Create application
        Application application = new Application();
        application.setUser(user);
        application.setJob(job);
        application.setResume(requestDTO.getResume());
        // Always initialize new applications to PENDING status (server-controlled)
        application.setStatus(ApplicationStatus.PENDING);
        application.setNotes(requestDTO.getNotes());

        Application saved = applicationRepository.save(application);
        return ResponseEntity.ok(convertToResponseDTO(saved));
    }

    public List<ApplicationResponseDTO> getApplicationsByJob(Long jobId, UserDetails userDetails) {
        // Get authenticated user
        User currentUser = userRepository.findByEmail(userDetails.getUsername());
        if (currentUser == null) {
            throw new AccessDeniedException("User not found");
        }

        // Fetch and validate job exists
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new EntityNotFoundException("Job not found with id: " + jobId));

        // Check authorization
        boolean isEmployer = UserRole.EMPLOYER.getValue().equals(currentUser.getRole());
        boolean ownsJob = Objects.equals(job.getCompany(), currentUser.getUsername());
        
        // Check if user has an application for this job (for job seekers)
        boolean hasApplication = applicationRepository.findAll().stream()
                .anyMatch(app -> app.getUser() != null && 
                        app.getUser().getId().equals(currentUser.getId()) &&
                        app.getJob() != null && 
                        app.getJob().getId().equals(jobId));

        // Authorization logic:
        // 1. Employers can view all applications for jobs they own
        // 2. Job seekers can view only their own application for the job
        if (isEmployer && ownsJob) {
            // Employer owns the job - return all applications for this job
            List<Application> applications = applicationRepository.findAll().stream()
                    .filter(app -> app.getJob() != null && app.getJob().getId().equals(jobId))
                    .collect(Collectors.toList());
            return applications.stream()
                    .map(this::convertToResponseDTO)
                    .collect(Collectors.toList());
        } else if (!isEmployer && hasApplication) {
            // Job seeker with an application - return only their own application
            List<Application> applications = applicationRepository.findAll().stream()
                    .filter(app -> app.getJob() != null && app.getJob().getId().equals(jobId) &&
                            app.getUser() != null && app.getUser().getId().equals(currentUser.getId()))
                    .collect(Collectors.toList());
            return applications.stream()
                    .map(this::convertToResponseDTO)
                    .collect(Collectors.toList());
        } else {
            // Unauthorized access
            throw new AccessDeniedException("Access denied: You do not have permission to view applications for this job");
        }
    }

    public List<ApplicationResponseDTO> getMyApplications(UserDetails userDetails) {
        User currentUser = userRepository.findByEmail(userDetails.getUsername());
        if (currentUser == null) {
            return List.of();
        }

        List<Application> applications = applicationRepository.findAll().stream()
                .filter(app -> app.getUser() != null && 
                        app.getUser().getId().equals(currentUser.getId()))
                .collect(Collectors.toList());

        return applications.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public ResponseEntity<?> updateApplicationStatus(Long applicationId, ApplicationStatusUpdateDTO updateDTO, UserDetails userDetails) {
        // Get authenticated user
        User currentUser = userRepository.findByEmail(userDetails.getUsername());
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not found");
        }

        // Validate and fetch application
        Application application = applicationRepository.findById(applicationId)
                .orElse(null);
        if (application == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Application not found");
        }

        // Check authorization: only employers who own the job can update application status
        boolean isEmployer = UserRole.EMPLOYER.getValue().equals(currentUser.getRole());
        boolean ownsJob = application.getJob() != null && 
                         Objects.equals(application.getJob().getCompany(), currentUser.getUsername());
        
        if (!isEmployer || !ownsJob) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Access denied: Only employers who own the job can update application status");
        }

        // Validate status transition (optional business logic: can't go from REJECTED to ACCEPTED)
        ApplicationStatus currentStatus = application.getStatus();
        ApplicationStatus newStatus = updateDTO.getStatus();
        
        if (currentStatus == ApplicationStatus.REJECTED && newStatus == ApplicationStatus.ACCEPTED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("Cannot change status from REJECTED to ACCEPTED");
        }

        // Update status and notes
        application.setStatus(newStatus);
        if (updateDTO.getNotes() != null) {
            application.setNotes(updateDTO.getNotes());
        }

        Application saved = applicationRepository.save(application);
        return ResponseEntity.ok(convertToResponseDTO(saved));
    }

    private ApplicationResponseDTO convertToResponseDTO(Application application) {
        ApplicationResponseDTO dto = new ApplicationResponseDTO();
        dto.setId(application.getId());
        if (application.getUser() != null) {
            dto.setUserId(application.getUser().getId());
            dto.setUsername(application.getUser().getUsername());
        }
        if (application.getJob() != null) {
            dto.setJobId(application.getJob().getId());
            dto.setJobTitle(application.getJob().getTitle());
            dto.setCompany(application.getJob().getCompany());
        }
        dto.setResume(application.getResume());
        dto.setStatus(application.getStatus());
        dto.setNotes(application.getNotes());
        return dto;
    }
}