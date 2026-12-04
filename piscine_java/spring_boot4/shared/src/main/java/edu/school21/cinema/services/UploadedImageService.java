package edu.school21.cinema.services;

import edu.school21.cinema.dto.StoredImage;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.UploadedImage;
import edu.school21.cinema.repositories.UploadedImageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Service
public class UploadedImageService {
    private final ImageStorageService storage;
    private final UploadedImageRepository images;

    public UploadedImageService(ImageStorageService storage, UploadedImageRepository images) {
        this.storage = storage;
        this.images = images;
    }

    @Transactional
    public UploadedImage upload(String browserId, byte[] bytes, String originalName) {
        String identity = ChatService.canonicalBrowserId(browserId);
        StoredImage stored = storage.store(bytes, originalName);
        try {
            return images.save(new UploadedImage(identity, stored.getOriginalName(),
                    stored.getFilename(), stored.getContentType()));
        } catch (RuntimeException exception) {
            try {
                storage.delete(stored.getFilename());
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<UploadedImage> latestForBrowser(String browserId) {
        String identity = ChatService.canonicalBrowserId(browserId);
        return images.findLatestForBrowser(identity, 100);
    }

    @Transactional(readOnly = true)
    public UploadedImage findByStoredFilename(String filename) {
        if (filename == null || !filename.matches(
                "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg)")) {
            throw new ValidationException("Invalid image path.");
        }
        return images.findByStoredFilename(filename);
    }

    public byte[] read(String filename) throws IOException {
        return storage.read(filename);
    }

    public void deleteStoredFile(String filename) throws IOException {
        storage.delete(filename);
    }

    public static String newBrowserId() {
        return UUID.randomUUID().toString();
    }
}
