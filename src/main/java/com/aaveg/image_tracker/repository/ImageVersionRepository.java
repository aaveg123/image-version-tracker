package com.aaveg.image_tracker.repository;

import com.aaveg.image_tracker.entity.ImageVersion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImageVersionRepository extends JpaRepository<ImageVersion, Long> {
    Page<ImageVersion> findByImageNameContainingIgnoreCase(String imageName, Pageable pageable);
}
