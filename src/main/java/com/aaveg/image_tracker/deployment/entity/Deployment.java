package com.aaveg.image_tracker.deployment.entity;

import com.aaveg.image_tracker.entity.ImageVersion;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "deployments",
       uniqueConstraints = @UniqueConstraint(
               name = "uk_deployment_id", columnNames = "deployment_id"),
       indexes = {
           @Index(name = "idx_deployments_service", columnList = "service_name"),
           @Index(name = "idx_deployments_environment", columnList = "environment"),
           @Index(name = "idx_deployments_deployed_at", columnList = "deployed_at")
       })
public class Deployment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deployment_id", nullable = false, unique = true)
    private String deploymentId;

    @Column(name = "service_name", nullable = false)
    private String serviceName;

    @Column(nullable = false)
    private String environment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_version_id")
    private ImageVersion imageVersion;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "deployed_at", nullable = false)
    private Instant deployedAt;

    @PrePersist
    void onCreate() {
        if (deployedAt == null) deployedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getDeploymentId() { return deploymentId; }
    public void setDeploymentId(String deploymentId) { this.deploymentId = deploymentId; }
    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public String getEnvironment() { return environment; }
    public void setEnvironment(String environment) { this.environment = environment; }
    public ImageVersion getImageVersion() { return imageVersion; }
    public void setImageVersion(ImageVersion imageVersion) { this.imageVersion = imageVersion; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getDeployedAt() { return deployedAt; }
    public void setDeployedAt(Instant deployedAt) { this.deployedAt = deployedAt; }
}
