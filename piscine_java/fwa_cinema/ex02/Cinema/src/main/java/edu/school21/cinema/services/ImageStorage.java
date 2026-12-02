package edu.school21.cinema.services;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

public final class ImageStorage {
    public static final int MAX_UPLOAD_BYTES = 10 * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 20_000_000L;
    private static final int MAX_IMAGE_DIMENSION = 12000;
    private static final String STORED_NAME_PATTERN =
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg)";

    private final Path storageDirectory;

    public ImageStorage(String storagePath) {
        if (storagePath == null || storagePath.trim().isEmpty()) {
            throw new IllegalArgumentException("storage.path must not be empty.");
        }
        storageDirectory = Paths.get(storagePath).toAbsolutePath().normalize();
    }

    public String store(InputStream input) throws IOException {
        byte[] bytes = readBounded(input);
        String extension = validateImage(bytes);
        Files.createDirectories(storageDirectory);
        for (int attempt = 0; attempt < 5; attempt++) {
            String storedName = UUID.randomUUID().toString() + "." + extension;
            Path path = resolveStoredPath(storedName);
            try {
                try (OutputStream output = Files.newOutputStream(path,
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                    output.write(bytes);
                }
                return storedName;
            } catch (FileAlreadyExistsException exception) {
                if (attempt == 4) {
                    throw exception;
                }
            } catch (IOException exception) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
                throw exception;
            }
        }
        throw new IOException("Could not allocate a unique image name.");
    }

    public void delete(String storedName) throws IOException {
        Files.deleteIfExists(resolveStoredPath(storedName));
    }

    public Path resolveStoredPath(String storedName) {
        if (storedName == null || !storedName.matches(STORED_NAME_PATTERN)) {
            throw new IllegalArgumentException("Invalid stored image name.");
        }
        Path path = storageDirectory.resolve(storedName).normalize();
        if (!path.startsWith(storageDirectory)) {
            throw new IllegalArgumentException("Invalid stored image path.");
        }
        return path;
    }

    private static byte[] readBounded(InputStream input) throws IOException {
        if (input == null) {
            throw new IllegalArgumentException("Select a PNG or JPEG image to upload.");
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        int total = 0;
        while ((count = input.read(buffer)) != -1) {
            if (total > MAX_UPLOAD_BYTES - count) {
                throw new IllegalArgumentException("Image must be no larger than 10 MiB.");
            }
            output.write(buffer, 0, count);
            total += count;
        }
        if (total == 0) {
            throw new IllegalArgumentException("The uploaded image is empty.");
        }
        return output.toByteArray();
    }

    private static String validateImage(byte[] bytes) throws IOException {
        try (ImageInputStream imageInput = ImageIO.createImageInputStream(
                new ByteArrayInputStream(bytes))) {
            if (imageInput == null) {
                throw new IllegalArgumentException("The uploaded file is not an image.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Only PNG and JPEG images are accepted.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                String extension;
                if ("png".equals(format)) {
                    extension = "png";
                } else if ("jpeg".equals(format) || "jpg".equals(format)) {
                    extension = "jpg";
                } else {
                    throw new IllegalArgumentException("Only PNG and JPEG images are accepted.");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_IMAGE_DIMENSION
                        || height > MAX_IMAGE_DIMENSION
                        || (long) width * (long) height > MAX_IMAGE_PIXELS) {
                    throw new IllegalArgumentException("The image dimensions are too large.");
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new IllegalArgumentException("The uploaded image could not be decoded.");
                }
                return extension;
            } catch (IOException exception) {
                throw new IllegalArgumentException("The uploaded file is not a valid image.", exception);
            } finally {
                reader.dispose();
            }
        }
    }
}
