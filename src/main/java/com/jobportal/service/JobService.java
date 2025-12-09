package com.jobportal.service;

import com.jobportal.dto.UserRole;
import com.jobportal.model.Job;
import com.jobportal.model.User;
import com.jobportal.repository.JobRepository;
import com.jobportal.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
public class JobService {
    @Autowired
    private JobRepository jobRepository;
    @Autowired
    private UserRepository userRepository;

    public List<Job> getAllJobs(String company, String location, String type) {
        // Check if any filter is provided
        boolean hasFilters = (company != null && !company.isEmpty()) ||
                            (location != null && !location.isEmpty()) ||
                            (type != null && !type.isEmpty());
        
        if (hasFilters) {
            // Use repository-level query for efficient database filtering
            return jobRepository.findByFilters(company, location, type);
        } else {
            // No filters provided, return all jobs
            return jobRepository.findAll();
        }
    }

    public Job getJobById(Long id) {
        return jobRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Job not found with id: " + id));
    }

    public Job createJob(Job job, UserDetails userDetails) {
        // Validate required fields
        if (job.getTitle() == null || job.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Job title is required");
        }
        if (job.getLocation() == null || job.getLocation().trim().isEmpty()) {
            throw new IllegalArgumentException("Location is required");
        }

        // Check if user is an employer
        User user = userRepository.findByEmail(userDetails.getUsername());
        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }
        if (!UserRole.EMPLOYER.getValue().equals(user.getRole())) {
            throw new AccessDeniedException("Only employers can create jobs");
        }

        // Automatically set company to match the authenticated employer's username
        // Employers cannot set the company field - it is always auto-assigned to ensure
        // they can only create jobs for their own company
        job.setCompany(user.getUsername());

        return jobRepository.save(job);
    }

    public Job updateJob(Long id, Job updatedJob, UserDetails userDetails) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Job not found with id: " + id));

        User user = userRepository.findByEmail(userDetails.getUsername());
        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }

        // Only the employer who created the job can update it
        if (!UserRole.EMPLOYER.getValue().equals(user.getRole()) || !Objects.equals(job.getCompany(), user.getUsername())) {
            throw new AccessDeniedException("You can only update your own jobs");
        }

        // Update fields
        if (updatedJob.getTitle() != null && !updatedJob.getTitle().trim().isEmpty()) {
            job.setTitle(updatedJob.getTitle());
        }
        if (updatedJob.getDescription() != null) {
            job.setDescription(updatedJob.getDescription());
        }
        if (updatedJob.getLocation() != null && !updatedJob.getLocation().trim().isEmpty()) {
            job.setLocation(updatedJob.getLocation());
        }
        if (updatedJob.getType() != null && !updatedJob.getType().trim().isEmpty()) {
            job.setType(updatedJob.getType());
        }

        return jobRepository.save(job);
    }

    public void deleteJob(Long id, UserDetails userDetails) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Job not found with id: " + id));

        User user = userRepository.findByEmail(userDetails.getUsername());
        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }

        // Only the employer who created the job can delete it
        if (!UserRole.EMPLOYER.getValue().equals(user.getRole()) || !Objects.equals(job.getCompany(), user.getUsername())) {
            throw new AccessDeniedException("You can only delete your own jobs");
        }

        jobRepository.delete(job);
    }
}


