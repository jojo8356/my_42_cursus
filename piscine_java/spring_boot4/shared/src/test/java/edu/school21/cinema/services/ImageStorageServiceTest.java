package edu.school21.cinema.services;

import edu.school21.cinema.dto.StoredImage;
import edu.school21.cinema.exceptions.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageStorageServiceTest {
    @TempDir
    Path temporaryDirectory;

    private ImageStorageService storage;

    @BeforeEach
    void setUp() {
        storage = new ImageStorageService(temporaryDirectory.toString(), 1024 * 1024, 12000);
    }

    @Test
    void storesAndReadsPngWithServerGeneratedName() throws Exception {
        byte[] bytes = imageBytes("png", 3, 2);
        StoredImage saved = storage.store(bytes, "poster.png");

        assertTrue(saved.getFilename().matches("[0-9a-f-]{36}\\.png"));
        assertEquals("image/png", saved.getContentType());
        assertEquals("poster.png", saved.getOriginalName());
        assertArrayEquals(bytes, storage.read(saved.getFilename()));
    }

    @Test
    void acceptsJpegAndSniffsTypeInsteadOfTrustingSubmittedExtension() throws Exception {
        StoredImage saved = storage.store(imageBytes("jpeg", 4, 4), "../../holiday.png");

        assertTrue(saved.getFilename().endsWith(".jpg"));
        assertEquals("image/jpeg", saved.getContentType());
        assertEquals("holiday.png", saved.getOriginalName());
    }

    @Test
    void everyUploadGetsAUniqueFilenameEvenWhenContentIsIdentical() throws Exception {
        byte[] bytes = imageBytes("png", 1, 1);
        StoredImage first = storage.store(bytes, "same.png");
        StoredImage second = storage.store(bytes, "same.png");

        assertNotEquals(first.getFilename(), second.getFilename());
        Set<String> names;
        try (java.util.stream.Stream<Path> files = Files.list(temporaryDirectory)) {
            names = files.map(path -> path.getFileName().toString())
                    .collect(Collectors.toCollection(HashSet::new));
        }
        assertTrue(names.contains(first.getFilename()));
        assertTrue(names.contains(second.getFilename()));
        assertEquals(2, names.size());
    }

    @Test
    void stripsPathAndControlCharactersFromDisplayName() throws Exception {
        StoredImage saved = storage.store(imageBytes("png", 1, 1), "C:\\fakepath\\\nposter.png");
        assertEquals("poster.png", saved.getOriginalName());
    }

    @Test
    void rejectsEmptyOrOversizedPayloadBeforeDecoding() {
        assertThrows(ValidationException.class, () -> storage.store(new byte[0], "empty.png"));
        ImageStorageService tinyLimit = new ImageStorageService(temporaryDirectory.toString(), 4, 12000);
        assertThrows(ValidationException.class, () -> tinyLimit.store(new byte[5], "large.png"));
    }

    @Test
    void rejectsNonImagesAndCorruptImageHeaders() {
        assertThrows(ValidationException.class, () -> storage.store("<svg/>".getBytes(), "avatar.svg"));
        assertThrows(ValidationException.class,
                () -> storage.store(new byte[]{(byte) 0x89, 'P', 'N', 'G'}, "broken.png"));
    }

    @Test
    void rejectsImagesBeyondTheDimensionLimitBeforeFullDecode() throws Exception {
        byte[] tooWide = imageBytes("png", 12001, 1);
        assertThrows(ValidationException.class, () -> storage.store(tooWide, "wide.png"));
    }

    @Test
    void rejectsPathTraversalAndDoesNotFollowSymlinkedFiles() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> storage.read("../../etc/passwd"));
        StoredImage saved = storage.store(imageBytes("png", 1, 1), "safe.png");
        Path link = temporaryDirectory.resolve("11111111-1111-1111-1111-111111111111.png");
        try {
            Files.createSymbolicLink(link, temporaryDirectory.resolve(saved.getFilename()));
            assertThrows(IOException.class, () -> storage.read(link.getFileName().toString()));
        } catch (UnsupportedOperationException | SecurityException | IOException exception) {
            assertFalse(Files.exists(link));
        }
    }

    @Test
    void deletesAStoredImageAndRejectsMalformedDeleteNames() throws Exception {
        StoredImage saved = storage.store(imageBytes("png", 2, 2), "delete.png");
        storage.delete(saved.getFilename());
        assertFalse(Files.exists(temporaryDirectory.resolve(saved.getFilename())));
        assertThrows(IllegalArgumentException.class, () -> storage.delete("../delete.png"));
    }

    private static byte[] imageBytes(String format, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, format, output)) {
            throw new IOException("No writer for " + format);
        }
        return output.toByteArray();
    }
}
