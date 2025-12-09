package com.jobportal.controller;

import com.jobportal.dto.ApplicationRequestDTO;
import com.jobportal.dto.ApplicationResponseDTO;
import com.jobportal.dto.ApplicationStatusUpdateDTO;
import com.jobportal.service.ApplicationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
@Validated
public class ApplicationController {
    @Autowired
    private ApplicationService applicationService;

    @GetMapping
    public List<ApplicationResponseDTO> getAllApplications(@AuthenticationPrincipal UserDetails userDetails) {
        return applicationService.getAllApplications(userDetails);
    }

    @GetMapping("/my")
    public List<ApplicationResponseDTO> getMyApplications(@AuthenticationPrincipal UserDetails userDetails) {
        return applicationService.getMyApplications(userDetails);
    }

    @GetMapping("/job/{jobId}")
    public List<ApplicationResponseDTO> getApplicationsByJob(@PathVariable @Min(1) Long jobId, 
                                                             @AuthenticationPrincipal UserDetails userDetails) {
        return applicationService.getApplicationsByJob(jobId, userDetails);
    }

    @PostMapping
    public ResponseEntity<?> createApplication(@Valid @RequestBody ApplicationRequestDTO requestDTO,
                                                @AuthenticationPrincipal UserDetails userDetails) {
        return applicationService.createApplication(requestDTO, userDetails);
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateApplicationStatus(@PathVariable @Min(1) Long id,
                                                      @Valid @RequestBody ApplicationStatusUpdateDTO updateDTO,
                                                      @AuthenticationPrincipal UserDetails userDetails) {
        return applicationService.updateApplicationStatus(id, updateDTO, userDetails);
    }
}
