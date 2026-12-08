package com.aaveg.image_tracker.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "image_versions",
       indexes = {
           @Index(name = "idx_image_versions_name", columnList = "image_name"),
           @Index(name = "idx_image_versions_timestamp", columnList = "timestamp")
       })
public class ImageVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "image_name", nullable = false, length = 500)
    private String imageName;

    @Column(length = 255)
    private String tag;

    @Column(columnDefinition = "TEXT")
    private String version;

    @Column(name = "image_id", columnDefinition = "TEXT")
    private String imageId;

    @Column(name = "repo_digest", columnDefinition = "TEXT")
    private String repoDigest;

    @Column(name = "version_type", length = 30)
    private String versionType;

    @Column(name = "commit_hash", columnDefinition = "TEXT")
    private String commitHash;

    @Column(name = "image_created_at")
    private Instant imageCreatedAt;

    @Column(nullable = false)
    private Instant timestamp;

    @PrePersist
    void onCreate() {
        if (timestamp == null) timestamp = Instant.now();
    }

    public Long getId() { return id; }
    public String getImageName() { return imageName; }
    public void setImageName(String imageName) { this.imageName = imageName; }
    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getImageId() { return imageId; }
    public void setImageId(String imageId) { this.imageId = imageId; }
    public String getRepoDigest() { return repoDigest; }
    public void setRepoDigest(String repoDigest) { this.repoDigest = repoDigest; }
    public String getVersionType() { return versionType; }
    public void setVersionType(String versionType) { this.versionType = versionType; }
    public String getCommitHash() { return commitHash; }
    public void setCommitHash(String commitHash) { this.commitHash = commitHash; }
    public Instant getImageCreatedAt() { return imageCreatedAt; }
    public void setImageCreatedAt(Instant imageCreatedAt) { this.imageCreatedAt = imageCreatedAt; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
