package edu.school21.cinema.dto;

public class StoredImage {
    private final String filename;
    private final String contentType;
    private final String originalName;

    public StoredImage(String filename, String contentType, String originalName) {
        this.filename = filename;
        this.contentType = contentType;
        this.originalName = originalName;
    }

    public String getFilename() {
        return filename;
    }

    public String getContentType() {
        return contentType;
    }

    public String getOriginalName() {
        return originalName;
    }
}
