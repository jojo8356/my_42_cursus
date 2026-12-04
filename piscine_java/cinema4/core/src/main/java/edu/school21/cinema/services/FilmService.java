package edu.school21.cinema.services;

import edu.school21.cinema.dto.StoredImage;
import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.Film;
import edu.school21.cinema.repositories.FilmRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Year;
import java.util.List;

@Service
public class FilmService {
    private final FilmRepository films;
    private final ImageStorageService imageStorage;

    public FilmService(FilmRepository films, ImageStorageService imageStorage) {
        this.films = films;
        this.imageStorage = imageStorage;
    }

    @Transactional(readOnly = true)
    public List<Film> findAll() {
        return films.findAll();
    }

    @Transactional(readOnly = true)
    public Film findById(long id) {
        Film film = films.findById(id);
        if (film == null) {
            throw new ResourceNotFoundException("Film not found.");
        }
        return film;
    }

    @Transactional
    public Film create(String submittedName, int releaseYear, int ageRestriction,
                       String submittedDescription, byte[] posterBytes, String posterName) {
        String name = submittedName == null ? "" : submittedName.trim();
        String description = submittedDescription == null ? "" : submittedDescription.trim();
        int maximumYear = Year.now().getValue() + 5;
        if (name.isEmpty() || name.length() > 160) {
            throw new ValidationException("Enter a film title between 1 and 160 characters.");
        }
        if (releaseYear < 1888 || releaseYear > maximumYear) {
            throw new ValidationException("Enter a valid release year.");
        }
        if (ageRestriction < 0 || ageRestriction > 21) {
            throw new ValidationException("Age restriction must be between 0 and 21.");
        }
        if (description.isEmpty() || description.length() > 2000) {
            throw new ValidationException("Enter a description between 1 and 2,000 characters.");
        }
        if (films.findByNameAndYear(name, releaseYear) != null) {
            throw new ValidationException("This film and release year already exist.");
        }

        StoredImage poster = null;
        if (posterBytes != null && posterBytes.length > 0) {
            poster = imageStorage.store(posterBytes, posterName);
        }
        try {
            Film film = new Film(name, releaseYear, ageRestriction, description,
                    poster == null ? null : poster.getFilename());
            return films.save(film);
        } catch (RuntimeException exception) {
            if (poster != null) {
                try {
                    imageStorage.delete(poster.getFilename());
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw exception;
        }
    }
}
