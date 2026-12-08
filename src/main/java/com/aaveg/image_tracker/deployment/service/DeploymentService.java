package com.aaveg.image_tracker.deployment.service;

import com.aaveg.image_tracker.deployment.dto.DeploymentRequest;
import com.aaveg.image_tracker.deployment.dto.DeploymentResponse;
import com.aaveg.image_tracker.deployment.entity.Deployment;
import com.aaveg.image_tracker.deployment.repository.DeploymentRepository;
import com.aaveg.image_tracker.entity.ImageVersion;
import com.aaveg.image_tracker.exception.ResourceNotFoundException;
import com.aaveg.image_tracker.exception.DuplicateResourceException;
import com.aaveg.image_tracker.repository.ImageVersionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeploymentService {

    private final DeploymentRepository deploymentRepository;
    private final ImageVersionRepository imageVersionRepository;

    public DeploymentService(DeploymentRepository deploymentRepository,
                             ImageVersionRepository imageVersionRepository) {
        this.deploymentRepository = deploymentRepository;
        this.imageVersionRepository = imageVersionRepository;
    }

    @Transactional
    public DeploymentResponse recordDeployment(DeploymentRequest request) {
        if (deploymentRepository.existsByDeploymentId(request.deploymentId())) {
            throw new DuplicateResourceException(
                    "Deployment ID already exists: " + request.deploymentId());
        }

        ImageVersion imageVersion = imageVersionRepository.findById(request.imageVersionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Image version not found with id: " + request.imageVersionId()));

        Deployment deployment = new Deployment();
        deployment.setDeploymentId(request.deploymentId());
        deployment.setServiceName(request.serviceName());
        deployment.setEnvironment(request.environment());
        deployment.setImageVersion(imageVersion);
        deployment.setStatus(request.status().toUpperCase(java.util.Locale.ROOT));

        try {
            return toResponse(deploymentRepository.saveAndFlush(deployment));
        } catch (DataIntegrityViolationException ex) {
            // Also protects against two requests racing past the exists check.
            throw new DuplicateResourceException(
                    "Deployment ID already exists or deployment data violates a database constraint.");
        }
    }

    @Transactional(readOnly = true)
    public Page<DeploymentResponse> getAllDeployments(Pageable pageable) {
        return deploymentRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<DeploymentResponse> getByService(String serviceName, Pageable pageable) {
        return deploymentRepository.findByServiceNameIgnoreCase(serviceName, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<DeploymentResponse> getByEnvironment(String environment, Pageable pageable) {
        return deploymentRepository.findByEnvironmentIgnoreCase(environment, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<DeploymentResponse> getByImageVersion(Long imageVersionId, Pageable pageable) {
        return deploymentRepository.findByImageVersion_Id(imageVersionId, pageable)
                .map(this::toResponse);
    }

    private DeploymentResponse toResponse(Deployment deployment) {
        ImageVersion image = deployment.getImageVersion();
        // Legacy rows may have no image reference. Keep history readable while migrations repair them.
        String digest = image == null ? null : image.getRepoDigest();
        if ((digest == null || digest.isBlank()) && image != null) digest = image.getImageId();

        return new DeploymentResponse(
                deployment.getId(),
                deployment.getDeploymentId(),
                deployment.getServiceName(),
                deployment.getEnvironment(),
                image == null ? null : image.getId(),
                image == null ? null : image.getImageName(),
                digest,
                image == null ? null : image.getCommitHash(),
                deployment.getStatus(),
                deployment.getDeployedAt()
        );
    }
}
