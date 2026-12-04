package edu.school21.cinema.services;

import edu.school21.cinema.dto.StoredImage;
import edu.school21.cinema.exceptions.ValidationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ImageStorageService {
    private static final long MAX_IMAGE_PIXELS = 20_000_000L;
    private static final Pattern STORED_NAME = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg)");

    private final Path storageDirectory;
    private final int maxBytes;
    private final int maxDimension;

    public ImageStorageService(@Value("${cinema.storage.path:./data/uploads}") String storagePath,
                               @Value("${cinema.upload.max-bytes:5242880}") int maxBytes,
                               @Value("${cinema.upload.max-dimensions:12000}") int maxDimension) {
        if (storagePath == null || storagePath.trim().isEmpty()) {
            throw new IllegalArgumentException("cinema.storage.path must not be empty.");
        }
        if (maxBytes < 1 || maxDimension < 1) {
            throw new IllegalArgumentException("Image upload limits must be positive.");
        }
        this.storageDirectory = Paths.get(storagePath).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
        this.maxDimension = maxDimension;
    }

    public StoredImage store(byte[] bytes, String submittedName) {
        if (bytes == null || bytes.length == 0) {
            throw new ValidationException("Select a non-empty PNG or JPEG image.");
        }
        if (bytes.length > maxBytes) {
            throw new ValidationException("Image files must be no larger than " + (maxBytes / 1024 / 1024) + " MiB.");
        }
        ImageType type = inspect(bytes);
        String originalName = sanitizeOriginalName(submittedName);
        Path temporary = null;
        try {
            Files.createDirectories(storageDirectory);
            temporary = Files.createTempFile(storageDirectory, ".cinema-upload-", ".tmp");
            try (OutputStream output = Files.newOutputStream(temporary,
                    StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                output.write(bytes);
            }
            String filename = UUID.randomUUID().toString() + "." + type.extension;
            Path target = resolveStoredPath(filename);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target);
            }
            temporary = null;
            return new StoredImage(filename, type.contentType, originalName);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not store the uploaded image.", exception);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    temporary.toFile().deleteOnExit();
                }
            }
        }
    }

    public byte[] read(String filename) throws IOException {
        Path path = resolveStoredPath(filename);
        if (Files.isSymbolicLink(path) || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new java.nio.file.NoSuchFileException(filename);
        }
        long size = Files.size(path);
        if (size < 1 || size > maxBytes) {
            throw new IOException("Stored image size is outside the configured limits.");
        }
        return Files.readAllBytes(path);
    }

    public void delete(String filename) throws IOException {
        Files.deleteIfExists(resolveStoredPath(filename));
    }

    private Path resolveStoredPath(String filename) {
        if (filename == null || !STORED_NAME.matcher(filename).matches()) {
            throw new IllegalArgumentException("Invalid stored image filename.");
        }
        Path path = storageDirectory.resolve(filename).normalize();
        if (!path.startsWith(storageDirectory)) {
            throw new IllegalArgumentException("Invalid stored image path.");
        }
        return path;
    }

    private ImageType inspect(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw new ValidationException("The uploaded file is not a valid image.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new ValidationException("Only PNG and JPEG images are accepted.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                ImageType type;
                if ("png".equals(format)) {
                    type = new ImageType("png", "image/png");
                } else if ("jpeg".equals(format) || "jpg".equals(format)) {
                    type = new ImageType("jpg", "image/jpeg");
                } else {
                    throw new ValidationException("Only PNG and JPEG images are accepted.");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > maxDimension || height > maxDimension
                        || (long) width * (long) height > MAX_IMAGE_PIXELS) {
                    throw new ValidationException("The image dimensions exceed the allowed limit.");
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new ValidationException("The image data could not be decoded.");
                }
                return type;
            } catch (IOException exception) {
                throw new ValidationException("The uploaded file is not a valid PNG or JPEG image.");
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new ValidationException("The uploaded file is not a valid image.");
        }
    }

    private static String sanitizeOriginalName(String submittedName) {
        String value = submittedName == null ? "" : submittedName.replace('\\', '/');
        int lastSlash = value.lastIndexOf('/');
        if (lastSlash >= 0) {
            value = value.substring(lastSlash + 1);
        }
        StringBuilder safe = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!Character.isISOControl(character)) {
                safe.append(character);
            }
        }
        value = safe.toString().trim();
        if (value.isEmpty() || ".".equals(value) || "..".equals(value)) {
            value = "image";
        }
        if (value.length() > 255) {
            value = value.substring(value.length() - 255);
        }
        return value;
    }

    private static final class ImageType {
        private final String extension;
        private final String contentType;

        private ImageType(String extension, String contentType) {
            this.extension = extension;
            this.contentType = contentType;
        }
    }
}
