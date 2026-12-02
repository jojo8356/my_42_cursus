package edu.school21.cinema.services;

import edu.school21.cinema.models.UploadedImage;
import edu.school21.cinema.models.User;
import edu.school21.cinema.repositories.ImageRepository;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public class ImageUploadService {
    private final ImageRepository imageRepository;
    private final ImageStorage imageStorage;

    public ImageUploadService(ImageRepository imageRepository, ImageStorage imageStorage) {
        this.imageRepository = imageRepository;
        this.imageStorage = imageStorage;
    }

    public UploadedImage upload(User user, String submittedName, InputStream input)
            throws IOException {
        if (user == null) {
            throw new IllegalArgumentException("An authenticated user is required.");
        }
        String originalName = safeOriginalName(submittedName);
        String storedName = imageStorage.store(input);
        try {
            return imageRepository.insert(user.getId(), storedName, originalName);
        } catch (RuntimeException exception) {
            try {
                imageStorage.delete(storedName);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    public List<UploadedImage> findByUserId(long userId) {
        return imageRepository.findByUserId(userId);
    }

    public UploadedImage findByStoredNameForUser(String storedName, long userId) {
        return imageRepository.findByStoredNameAndUserId(storedName, userId);
    }

    public java.nio.file.Path resolveStoredPath(String storedName) {
        return imageStorage.resolveStoredPath(storedName);
    }

    private static String safeOriginalName(String submittedName) {
        if (submittedName == null) {
            throw new IllegalArgumentException("The uploaded file has no name.");
        }
        String normalized = submittedName.replace('\\', '/');
        int separator = normalized.lastIndexOf('/');
        String filename = (separator >= 0 ? normalized.substring(separator + 1) : normalized)
                .replaceAll("[\\p{Cntrl}]", "").trim();
        if (filename.isEmpty()) {
            throw new IllegalArgumentException("The uploaded file has no name.");
        }
        int codePoints = filename.codePointCount(0, filename.length());
        if (codePoints > 255) {
            filename = filename.substring(0, filename.offsetByCodePoints(0, 255));
        }
        return filename;
    }
}
