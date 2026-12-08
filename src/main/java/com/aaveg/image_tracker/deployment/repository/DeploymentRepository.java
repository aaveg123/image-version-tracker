package com.aaveg.image_tracker.deployment.repository;

import com.aaveg.image_tracker.deployment.entity.Deployment;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeploymentRepository extends JpaRepository<Deployment, Long> {
    boolean existsByDeploymentId(String deploymentId);

    @Override
    @EntityGraph(attributePaths = "imageVersion")
    Page<Deployment> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "imageVersion")
    Page<Deployment> findByServiceNameIgnoreCase(String serviceName, Pageable pageable);

    @EntityGraph(attributePaths = "imageVersion")
    Page<Deployment> findByEnvironmentIgnoreCase(String environment, Pageable pageable);

    @EntityGraph(attributePaths = "imageVersion")
    Page<Deployment> findByImageVersion_Id(Long imageVersionId, Pageable pageable);
}
