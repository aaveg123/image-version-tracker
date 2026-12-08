package com.aaveg.image_tracker.controller;

import com.aaveg.image_tracker.dto.ImageRequest;
import com.aaveg.image_tracker.dto.ImageResponse;
import com.aaveg.image_tracker.service.ImageService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/images")
public class ImageController {

    private final ImageService imageService;

    public ImageController(ImageService imageService) {
        this.imageService = imageService;
    }

    @PostMapping("/log")
    public ResponseEntity<ImageResponse> logImage(@Valid @RequestBody ImageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(imageService.logImage(request.imageName()));
    }

    @GetMapping
    public Page<ImageResponse> getAllImages(
            @PageableDefault(size = 10, sort = {"timestamp", "id"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return imageService.getAllImages(pageable);
    }

    @GetMapping("/search")
    public Page<ImageResponse> searchImages(
            @RequestParam String name,
            @PageableDefault(size = 10, sort = {"timestamp", "id"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return imageService.searchImages(name, pageable);
    }

    @GetMapping("/{id}")
    public ImageResponse getImage(@PathVariable Long id) {
        return imageService.getImage(id);
    }
}
