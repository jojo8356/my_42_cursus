package edu.school21.cinema.models;

import java.util.Date;

public final class UploadedImage {
    private final long id;
    private final long userId;
    private final String storedName;
    private final String originalName;
    private final Date uploadedAt;

    public UploadedImage(long id, long userId, String storedName,
                         String originalName, Date uploadedAt) {
        this.id = id;
        this.userId = userId;
        this.storedName = storedName;
        this.originalName = originalName;
        this.uploadedAt = new Date(uploadedAt.getTime());
    }

    public long getId() {
        return id;
    }

    public long getUserId() {
        return userId;
    }

    public String getStoredName() {
        return storedName;
    }

    public String getOriginalName() {
        return originalName;
    }

    public Date getUploadedAt() {
        return new Date(uploadedAt.getTime());
    }
}
