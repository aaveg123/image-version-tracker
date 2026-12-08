package com.aaveg.image_tracker.deployment.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.aaveg.image_tracker.deployment.dto.DeploymentRequest;
import com.aaveg.image_tracker.deployment.dto.DeploymentResponse;
import com.aaveg.image_tracker.deployment.entity.Deployment;
import com.aaveg.image_tracker.deployment.repository.DeploymentRepository;
import com.aaveg.image_tracker.entity.ImageVersion;
import com.aaveg.image_tracker.exception.DuplicateResourceException;
import com.aaveg.image_tracker.exception.ResourceNotFoundException;
import com.aaveg.image_tracker.repository.ImageVersionRepository;

@ExtendWith(MockitoExtension.class)
class DeploymentServiceTest {
    @Mock DeploymentRepository deploymentRepository;
    @Mock ImageVersionRepository imageVersionRepository;
    @InjectMocks DeploymentService deploymentService;

    @Test
    void recordsDeploymentAgainstExistingImageVersion() {
        var request = new DeploymentRequest("deploy-test", "catalog", "staging", 22L, "SUCCESS");
        var image = new ImageVersion();
        image.setImageName("ubuntu");
        image.setRepoDigest("ubuntu@sha256:abc");
        image.setCommitHash("abc123");
        when(imageVersionRepository.findById(22L)).thenReturn(Optional.of(image));
        when(deploymentRepository.saveAndFlush(any(Deployment.class))).thenAnswer(inv -> inv.getArgument(0));

        DeploymentResponse response = deploymentService.recordDeployment(request);

        assertEquals("deploy-test", response.deploymentId());
        assertEquals("ubuntu", response.imageName());
        assertEquals("ubuntu@sha256:abc", response.imageDigest());
        assertEquals("SUCCESS", response.status());
    }

    @Test
    void rejectsDuplicateDeploymentId() {
        var request = new DeploymentRequest("duplicate", "catalog", "staging", 22L, "SUCCESS");
        when(deploymentRepository.existsByDeploymentId("duplicate")).thenReturn(true);
        assertThrows(DuplicateResourceException.class,
                () -> deploymentService.recordDeployment(request));
        verifyNoInteractions(imageVersionRepository);
    }

    @Test
    void rejectsUnknownImageVersion() {
        var request = new DeploymentRequest("deploy-test", "catalog", "staging", 999L, "SUCCESS");
        when(imageVersionRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> deploymentService.recordDeployment(request));
    }

    @Test
    void historyResponseDoesNotCrashForLegacyNullImageReference() {
        var deployment = new Deployment();
        deployment.setDeploymentId("legacy-1");
        deployment.setServiceName("legacy-service");
        deployment.setEnvironment("test");
        deployment.setStatus("SUCCESS");
        when(deploymentRepository.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of(deployment)));

        var page = deploymentService.getAllDeployments(org.springframework.data.domain.PageRequest.of(0, 10));

        assertEquals(1, page.getTotalElements());
        assertNull(page.getContent().get(0).imageVersionId());
        assertNull(page.getContent().get(0).imageName());
    }
}
