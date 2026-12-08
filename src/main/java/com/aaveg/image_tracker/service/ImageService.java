package com.aaveg.image_tracker.service;

import com.aaveg.image_tracker.docker.DockerImageService;
import com.aaveg.image_tracker.dto.ImageResponse;
import com.aaveg.image_tracker.entity.ImageVersion;
import com.aaveg.image_tracker.exception.ResourceNotFoundException;
import com.aaveg.image_tracker.repository.ImageVersionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ImageService {

    private final DockerImageService dockerImageService;
    private final ImageVersionRepository imageVersionRepository;

    public ImageService(DockerImageService dockerImageService,
                        ImageVersionRepository imageVersionRepository) {
        this.dockerImageService = dockerImageService;
        this.imageVersionRepository = imageVersionRepository;
    }

    // Docker pull happens before the database save, avoiding a long-running DB transaction.
    public ImageResponse logImage(String imageName) {
        ImageVersion metadata = dockerImageService.pullAndExtract(imageName);
        return toResponse(imageVersionRepository.save(metadata));
    }

    @Transactional(readOnly = true)
    public Page<ImageResponse> getAllImages(Pageable pageable) {
        return imageVersionRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<ImageResponse> searchImages(String name, Pageable pageable) {
        return imageVersionRepository
                .findByImageNameContainingIgnoreCase(name, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ImageResponse getImage(Long id) {
        ImageVersion image = imageVersionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Image version not found with id: " + id));
        return toResponse(image);
    }

    private ImageResponse toResponse(ImageVersion image) {
        return new ImageResponse(
                image.getId(),
                image.getImageName(),
                image.getTag(),
                image.getVersion(),
                image.getImageId(),
                image.getRepoDigest(),
                image.getVersionType(),
                image.getCommitHash(),
                image.getImageCreatedAt(),
                image.getTimestamp()
        );
    }
}
