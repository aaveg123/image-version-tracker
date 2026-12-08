package com.aaveg.image_tracker.docker;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.PullImageCmd;
import com.github.dockerjava.api.command.PullImageResultCallback;
import com.github.dockerjava.api.command.InspectImageCmd;
import com.github.dockerjava.api.command.InspectImageResponse;
import com.aaveg.image_tracker.exception.DockerOperationException;
import java.util.List;

class DockerImageServiceTest {
    @Test
    void rejectsBlankImageReferenceBeforeCallingDocker() {
        DockerClient client = mock(DockerClient.class);
        DockerImageService service = new DockerImageService(client);
        assertThrows(IllegalArgumentException.class, () -> service.pullAndExtract("  "));
        verifyNoInteractions(client);
    }

    @Test
    void rejectsImageReferenceContainingWhitespace() {
        DockerClient client = mock(DockerClient.class);
        DockerImageService service = new DockerImageService(client);
        assertThrows(IllegalArgumentException.class, () -> service.pullAndExtract("ubuntu latest"));
        verifyNoInteractions(client);
    }

    private static final String DIGEST = "sha256:" + "a".repeat(64);

    @Test
    void extractsMatchingDigestInsteadOfUnrelatedAlias() {
        DockerClient client = mock(DockerClient.class);
        mockPull(client, "alpine", "3", false);
        mockInspection(client, "alpine:3", List.of("other@" + DIGEST, "alpine@" + DIGEST));
        var result = new DockerImageService(client).pullAndExtract("alpine:3");
        assertEquals("alpine@" + DIGEST, result.getRepoDigest());
        assertEquals("REPO_DIGEST", result.getVersionType());
        assertEquals("alpine@" + DIGEST, result.getVersion());
        assertNull(result.getCommitHash());
    }

    @Test
    void fallsBackToImageIdWhenNoDigestMatches() {
        DockerClient client = mock(DockerClient.class);
        mockPull(client, "alpine", "latest", false);
        mockInspection(client, "alpine:latest", List.of("other@" + DIGEST));
        var result = new DockerImageService(client).pullAndExtract("alpine");
        assertNull(result.getRepoDigest());
        assertEquals(result.getImageId(), result.getVersion());
        assertEquals("IMAGE_ID", result.getVersionType());
    }

    @Test
    void rejectsPinnedImageWhenInspectionDoesNotConfirmDigest() {
        DockerClient client = mock(DockerClient.class);
        mockPull(client, "alpine", DIGEST, false);
        mockInspection(client, "alpine@" + DIGEST, List.of("alpine@sha256:" + "b".repeat(64)));
        assertThrows(DockerOperationException.class, () -> new DockerImageService(client).pullAndExtract("alpine@" + DIGEST));
    }

    @Test
    void failedPullDoesNotInspectCachedImage() {
        DockerClient client = mock(DockerClient.class);
        mockPull(client, "alpine", "3", true);
        assertThrows(DockerOperationException.class, () -> new DockerImageService(client).pullAndExtract("alpine:3"));
        verify(client, never()).inspectImageCmd(anyString());
    }

    private void mockPull(DockerClient client, String repository, String selector, boolean fail) {
        PullImageCmd command = mock(PullImageCmd.class);
        when(client.pullImageCmd(repository)).thenReturn(command);
        when(command.withTag(selector)).thenReturn(command);
        when(command.exec(any(PullImageResultCallback.class))).thenAnswer(invocation -> {
            PullImageResultCallback callback = invocation.getArgument(0);
            if (fail) callback.onError(new IllegalStateException("registry unavailable"));
            else callback.onComplete();
            return callback;
        });
    }

    private void mockInspection(DockerClient client, String reference, List<String> digests) {
        InspectImageCmd command = mock(InspectImageCmd.class);
        InspectImageResponse response = mock(InspectImageResponse.class);
        when(client.inspectImageCmd(reference)).thenReturn(command);
        when(command.exec()).thenReturn(response);
        when(response.getId()).thenReturn("sha256:" + "c".repeat(64));
        when(response.getRepoDigests()).thenReturn(digests);
    }
}
