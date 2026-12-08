package com.aaveg.image_tracker.deployment.controller;

import com.aaveg.image_tracker.deployment.dto.DeploymentRequest;
import com.aaveg.image_tracker.deployment.dto.DeploymentResponse;
import com.aaveg.image_tracker.deployment.service.DeploymentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/deployments")
public class DeploymentController {

    private final DeploymentService deploymentService;

    public DeploymentController(DeploymentService deploymentService) {
        this.deploymentService = deploymentService;
    }

    @PostMapping
    public ResponseEntity<DeploymentResponse> recordDeployment(
            @Valid @RequestBody DeploymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(deploymentService.recordDeployment(request));
    }

    @GetMapping
    public Page<DeploymentResponse> getAllDeployments(
            @PageableDefault(size = 10, sort = {"deployedAt", "id"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return deploymentService.getAllDeployments(pageable);
    }

    @GetMapping("/service")
    public Page<DeploymentResponse> getByService(
            @RequestParam String name,
            @PageableDefault(size = 10, sort = {"deployedAt", "id"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return deploymentService.getByService(name, pageable);
    }

    @GetMapping("/environment")
    public Page<DeploymentResponse> getByEnvironment(
            @RequestParam String name,
            @PageableDefault(size = 10, sort = {"deployedAt", "id"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return deploymentService.getByEnvironment(name, pageable);
    }

    @GetMapping("/image-version/{imageVersionId}")
    public Page<DeploymentResponse> getByImageVersion(
            @PathVariable Long imageVersionId,
            @PageableDefault(size = 10, sort = {"deployedAt", "id"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return deploymentService.getByImageVersion(imageVersionId, pageable);
    }
}
