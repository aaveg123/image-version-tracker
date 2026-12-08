package com.aaveg.image_tracker.config;

import java.time.Duration;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;

/** Creates a Docker client using DOCKER_HOST / Docker's normal client configuration. */
@Configuration
public class DockerConfig {

    @Bean(destroyMethod = "close")
    public DockerClient dockerClient(@Value("${app.docker.host:}") String dockerHost,
            @Value("${app.docker.api-version:}") String apiVersion,
            @Value("${app.docker.pull-timeout-minutes:5}") long pullTimeoutMinutes) {
        if (pullTimeoutMinutes < 1 || pullTimeoutMinutes > 60) {
            throw new IllegalArgumentException("Docker pull timeout must be between 1 and 60 minutes");
        }
        var builder = DefaultDockerClientConfig.createDefaultConfigBuilder();
        if (StringUtils.hasText(dockerHost)) {
            builder.withDockerHost(dockerHost.trim());
        }
        else {
            Path socket = Path.of(System.getProperty("user.home"), ".docker", "run", "docker.sock");
            if (Files.exists(socket)) builder.withDockerHost("unix://" + socket);
        }
        if (StringUtils.hasText(apiVersion)) builder.withApiVersion(apiVersion.trim());
        var config = builder.build();
        LoggerFactory.getLogger(DockerConfig.class).info("Docker endpoint: {}", config.getDockerHost());

        var httpClient = new ApacheDockerHttpClient.Builder()
                .dockerHost(config.getDockerHost())
                .sslConfig(config.getSSLConfig())
                .maxConnections(50)
                .connectionTimeout(Duration.ofSeconds(10))
                .responseTimeout(Duration.ofSeconds(60))
                .build();

        return DockerClientImpl.getInstance(config, httpClient);
    }
}
