package com.aaveg.image_tracker.service;

import com.aaveg.image_tracker.docker.DockerImageService;
import com.aaveg.image_tracker.entity.ImageVersion;
import com.aaveg.image_tracker.exception.DockerOperationException;
import com.aaveg.image_tracker.exception.ResourceNotFoundException;
import com.aaveg.image_tracker.repository.ImageVersionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ImageServiceTest {
    @Mock DockerImageService docker;
    @Mock ImageVersionRepository repository;
    @InjectMocks ImageService service;

    @Test void storesMetadataAfterSuccessfulInspection() {
        var image = new ImageVersion();
        image.setImageName("alpine");
        image.setTag("3");
        image.setImageId("sha256:abc");
        when(docker.pullAndExtract("alpine:3")).thenReturn(image);
        when(repository.save(image)).thenReturn(image);
        var result = service.logImage("alpine:3");
        assertEquals("alpine", result.imageName());
        assertEquals("sha256:abc", result.imageId());
        var order = inOrder(docker, repository);
        order.verify(docker).pullAndExtract("alpine:3");
        order.verify(repository).save(image);
    }

    @Test void doesNotPersistFailedDockerOperation() {
        when(docker.pullAndExtract("alpine:3")).thenThrow(new DockerOperationException("failed", new IllegalStateException()));
        assertThrows(DockerOperationException.class, () -> service.logImage("alpine:3"));
        verifyNoInteractions(repository);
    }

    @Test void rejectsUnknownImageId() {
        when(repository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getImage(999L));
    }
}
