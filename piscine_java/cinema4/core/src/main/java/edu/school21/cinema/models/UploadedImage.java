package edu.school21.cinema.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "uploaded_images")
public class UploadedImage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "browser_id", nullable = false, length = 36)
    private String browserId;

    @Column(name = "original_name", nullable = false, length = 255)
    private String originalName;

    @Column(name = "stored_filename", nullable = false, unique = true, length = 80)
    private String storedFilename;

    @Column(name = "content_type", nullable = false, length = 32)
    private String contentType;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected UploadedImage() {
    }

    public UploadedImage(String browserId, String originalName, String storedFilename, String contentType) {
        this.browserId = browserId;
        this.originalName = originalName;
        this.storedFilename = storedFilename;
        this.contentType = contentType;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getBrowserId() {
        return browserId;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getStoredFilename() {
        return storedFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getUrl() {
        return "/images/" + storedFilename;
    }
}
