package com.aaveg.image_tracker.docker;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.github.dockerjava.api.DockerClient;

@RestController
@RequestMapping("/api/docker")
public class DockerHealthController {
    private final DockerClient dockerClient;

    public DockerHealthController(DockerClient dockerClient) {
        this.dockerClient = dockerClient;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        try {
            dockerClient.pingCmd().exec();
            return ResponseEntity.ok(Map.of("status", "CONNECTED",
                    "message", "Spring Boot can communicate with the Docker daemon."));
        } catch (Exception ex) {
            org.slf4j.LoggerFactory.getLogger(DockerHealthController.class)
                    .warn("Docker ping failed", ex);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("status", "DISCONNECTED",
                            "message", "Docker daemon is not reachable. Check Docker Desktop and DOCKER_HOST."));
        }
    }
}
