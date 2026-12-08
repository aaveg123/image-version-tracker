package com.aaveg.image_tracker.docker;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.aaveg.image_tracker.entity.ImageVersion;
import com.aaveg.image_tracker.exception.DockerOperationException;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.InspectImageResponse;
import com.github.dockerjava.api.exception.NotFoundException;

@Service
public class DockerImageService {

    private static final String REVISION_LABEL = "org.opencontainers.image.revision";
    @org.springframework.beans.factory.annotation.Value("${app.docker.pull-timeout-minutes:5}")
    private long pullTimeoutMinutes = 5;

    private final DockerClient dockerClient;

    public DockerImageService(DockerClient dockerClient) {
        this.dockerClient = dockerClient;
    }

    public ImageVersion pullAndExtract(String requestedReference) {
        ImageReference parsed = ImageReference.parse(requestedReference);
        String reference = parsed.inspectReference();
        try {
            boolean completed = dockerClient.pullImageCmd(parsed.repository())
                    .withTag(parsed.pullSelector())
                    .exec(new com.github.dockerjava.api.command.PullImageResultCallback()).awaitCompletion(pullTimeoutMinutes, TimeUnit.MINUTES);
            if (!completed) {
                throw new DockerOperationException("Timed out pulling image: " + reference,
                        new IllegalStateException("Docker pull exceeded configured timeout"));
            }

            InspectImageResponse inspected = dockerClient.inspectImageCmd(reference).exec();
            String imageId = inspected.getId();
            if (!StringUtils.hasText(imageId)) {
                throw new DockerOperationException("Docker inspection did not return an image ID",
                        new IllegalStateException("Missing image ID"));
            }
            String repoDigest = parsed.matchingRepoDigest(inspected.getRepoDigests());
            if (parsed.digest() != null && repoDigest == null) {
                throw new DockerOperationException("Requested digest was not verified by Docker inspection",
                        new IllegalStateException("Missing matching repository digest"));
            }
            boolean hasDigest = StringUtils.hasText(repoDigest);

            Map<String, String> labels = inspected.getConfig() == null
                    ? null : inspected.getConfig().getLabels();

            ImageVersion image = new ImageVersion();
            image.setImageName(parsed.repository());
            image.setTag(parsed.recordedTag());
            image.setImageId(imageId);
            image.setRepoDigest(repoDigest);
            image.setVersion(hasDigest ? repoDigest : imageId);
            image.setVersionType(hasDigest ? "REPO_DIGEST" : "IMAGE_ID");
            image.setCommitHash(labels == null ? null : labels.get(REVISION_LABEL));
            image.setImageCreatedAt(parseCreatedAt(inspected.getCreated()));
            image.setTimestamp(Instant.now());
            return image;
        } catch (NotFoundException ex) {
            // Preserve the Docker exception type so the API advice can map it to 404.
            throw ex;
        } catch (DockerOperationException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new DockerOperationException("Docker image pull was interrupted", ex);
        } catch (Exception ex) {
            throw new DockerOperationException("Docker operation failed for image: " + reference, ex);
        }
    }

    private Instant parseCreatedAt(String created) {
        if (!StringUtils.hasText(created)) return null;
        try { return Instant.parse(created); }
        catch (RuntimeException ignored) { return null; }
    }
}
