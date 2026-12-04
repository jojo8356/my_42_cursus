package edu.school21.cinema.services;

import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.Film;
import edu.school21.cinema.repositories.FilmRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FilmServiceTest {
    @TempDir
    Path temporaryDirectory;

    private FilmRepository repository;
    private ImageStorageService storage;
    private FilmService service;

    @BeforeEach
    void setUp() {
        repository = mock(FilmRepository.class);
        storage = new ImageStorageService(temporaryDirectory.toString(), 1024 * 1024, 12000);
        service = new FilmService(repository, storage);
    }

    @Test
    void trimsInputAndSavesValidatedFilm() {
        when(repository.findByNameAndYear("Interstellar", 2014)).thenReturn(null);
        when(repository.save(any(Film.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Film result = service.create("  Interstellar  ", 2014, 12, "  A journey.  ", null, null);

        assertEquals("Interstellar", result.getName());
        assertEquals("A journey.", result.getDescription());
        verify(repository).save(any(Film.class));
    }

    @Test
    void rejectsDuplicateTitleAndReleaseYear() {
        when(repository.findByNameAndYear("Interstellar", 2014)).thenReturn(new Film("Interstellar", 2014, 12, "Existing", null));
        assertThrows(ValidationException.class,
                () -> service.create("Interstellar", 2014, 12, "Description", null, null));
        verify(repository, never()).save(any(Film.class));
    }

    @Test
    void rejectsInvalidTitleYearAgeAndDescription() {
        assertThrows(ValidationException.class, () -> service.create(" ", 2020, 12, "x", null, null));
        assertThrows(ValidationException.class, () -> service.create("Movie", 1800, 12, "x", null, null));
        assertThrows(ValidationException.class, () -> service.create("Movie", 2020, 22, "x", null, null));
        assertThrows(ValidationException.class, () -> service.create("Movie", 2020, 12, " ", null, null));
        verify(repository, never()).save(any(Film.class));
    }

    @Test
    void removesPosterIfDatabasePersistenceFails() throws Exception {
        when(repository.findByNameAndYear("Movie", 2020)).thenReturn(null);
        when(repository.save(any(Film.class))).thenThrow(new IllegalStateException("database failure"));

        assertThrows(IllegalStateException.class, () -> service.create("Movie", 2020, 12,
                "Description", png(), "poster.png"));
        try (java.util.stream.Stream<Path> files = Files.list(temporaryDirectory)) {
            assertEquals(0L, files.count());
        }
    }

    @Test
    void persistsTheSniffedUniquePosterName() throws Exception {
        when(repository.findByNameAndYear("Movie", 2020)).thenReturn(null);
        when(repository.save(any(Film.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Film result = service.create("Movie", 2020, 12, "Description", png(), "poster.jpg");

        assertTrue(result.getPosterFilename().endsWith(".png"));
        verify(repository).findByNameAndYear(eq("Movie"), eq(2020));
    }

    private static byte[] png() throws Exception {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
