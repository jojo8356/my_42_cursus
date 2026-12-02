package edu.school21.cinema.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.school21.cinema.TestSupport;
import edu.school21.cinema.models.UploadedImage;
import edu.school21.cinema.models.User;
import edu.school21.cinema.repositories.ImageRepository;
import edu.school21.cinema.repositories.UserRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class ImageUploadServiceTest {
    private JdbcTemplate jdbcTemplate;
    private User user;
    private ImageUploadService imageUploadService;
    private ImageStorage imageStorage;
    private Path storageDirectory;

    @BeforeEach
    void setUp() throws IOException {
        jdbcTemplate = TestSupport.newJdbcTemplate();
        AuthenticationService authenticationService = new AuthenticationService(
                new UserRepository(jdbcTemplate), new BCryptPasswordEncoder(4));
        user = authenticationService.register("Ada", "Lovelace", "+33 6 00 00 00 42",
                "ada@example.com", "CinemaPass42");
        storageDirectory = Files.createTempDirectory("fwa-cinema-images-");
        imageStorage = new ImageStorage(storageDirectory.toString());
        imageUploadService = new ImageUploadService(new ImageRepository(jdbcTemplate), imageStorage);
    }

    @AfterEach
    void tearDown() throws IOException {
        if (storageDirectory != null && Files.exists(storageDirectory)) {
            try (java.util.stream.Stream<Path> paths = Files.walk(storageDirectory)) {
                paths.sorted((left, right) -> right.compareTo(left)).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException exception) {
                        throw new java.io.UncheckedIOException(exception);
                    }
                });
            }
        }
    }

    @Test
    void validImagesGetUniqueDiskNamesAndKeepSafeOriginalNames() throws Exception {
        byte[] png = pngBytes();
        UploadedImage first = imageUploadService.upload(user, "C:\\fakepath\\avatar.png",
                new ByteArrayInputStream(png));
        UploadedImage second = imageUploadService.upload(user, "avatar.png",
                new ByteArrayInputStream(png));

        assertNotEquals(first.getStoredName(), second.getStoredName());
        assertTrue(first.getStoredName().endsWith(".png"));
        assertEquals("avatar.png", first.getOriginalName());
        assertTrue(Files.isRegularFile(imageUploadService.resolveStoredPath(first.getStoredName())));
        List<UploadedImage> images = imageUploadService.findByUserId(user.getId());
        assertEquals(2, images.size());
        assertTrue(images.stream().allMatch(image -> image.getUserId() == user.getId()));
    }

    @Test
    void invalidImageAndOversizedInputAreRejectedBeforeMetadataIsStored() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> imageUploadService.upload(user, "not-an-image.png",
                        new ByteArrayInputStream("not an image".getBytes("UTF-8"))));
        byte[] oversized = new byte[ImageStorage.MAX_UPLOAD_BYTES + 1];
        assertThrows(IllegalArgumentException.class,
                () -> imageUploadService.upload(user, "large.png",
                        new ByteArrayInputStream(oversized)));
        assertEquals(0, imageUploadService.findByUserId(user.getId()).size());
        try (java.util.stream.Stream<Path> paths = Files.list(storageDirectory)) {
            assertEquals(0, paths.count());
        }
    }

    @Test
    void imageLookupIsRestrictedToTheOwnerAndStoredPathsRejectTraversal() throws Exception {
        UploadedImage image = imageUploadService.upload(user, "avatar.png",
                new ByteArrayInputStream(pngBytes()));
        User other = new User(user.getId() + 1000, "Other", "User", "123456", "other@example.com");

        assertNotNull(imageUploadService.findByStoredNameForUser(
                image.getStoredName(), user.getId()));
        assertNull(imageUploadService.findByStoredNameForUser(
                image.getStoredName(), other.getId()));
        assertThrows(IllegalArgumentException.class,
                () -> imageStorage.resolveStoredPath("../secret.png"));
    }

    @Test
    void databaseFailureRemovesTheAlreadyWrittenFile() throws Exception {
        User missingUser = new User(999999, "Missing", "User", "123456", "missing@example.com");

        assertThrows(DataAccessException.class, () -> imageUploadService.upload(
                missingUser, "avatar.png", new ByteArrayInputStream(pngBytes())));

        try (java.util.stream.Stream<Path> paths = Files.list(storageDirectory)) {
            assertFalse(paths.findAny().isPresent());
        }
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM uploaded_images", Integer.class));
    }

    private static byte[] pngBytes() throws IOException {
        BufferedImage image = new BufferedImage(8, 6, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", output)) {
            throw new IOException("PNG writer is not available.");
        }
        return output.toByteArray();
    }
}
