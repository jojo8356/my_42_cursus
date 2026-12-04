package edu.school21.cinema.services;

import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.CinemaSession;
import edu.school21.cinema.models.Film;
import edu.school21.cinema.models.Hall;
import edu.school21.cinema.repositories.CinemaSessionRepository;
import edu.school21.cinema.repositories.FilmRepository;
import edu.school21.cinema.repositories.HallRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class CinemaSessionService {
    private final CinemaSessionRepository sessions;
    private final FilmRepository films;
    private final HallRepository halls;

    public CinemaSessionService(CinemaSessionRepository sessions, FilmRepository films, HallRepository halls) {
        this.sessions = sessions;
        this.films = films;
        this.halls = halls;
    }

    @Transactional(readOnly = true)
    public List<CinemaSession> findAll() {
        return sessions.findAll();
    }

    @Transactional(readOnly = true)
    public List<CinemaSession> search(String query) {
        if (query == null || query.trim().isEmpty()) {
            return sessions.findAll();
        }
        return sessions.findByFilmName(query.trim());
    }

    @Transactional(readOnly = true)
    public CinemaSession findById(long id) {
        CinemaSession session = sessions.findById(id);
        if (session == null) {
            throw new ResourceNotFoundException("Screening session not found.");
        }
        return session;
    }

    @Transactional
    public CinemaSession create(long filmId, long hallId, LocalDateTime startsAt, BigDecimal ticketPrice) {
        if (startsAt == null || !startsAt.isAfter(LocalDateTime.now())) {
            throw new ValidationException("Choose a screening time in the future.");
        }
        if (ticketPrice == null || ticketPrice.scale() > 2 || ticketPrice.signum() < 0
                || ticketPrice.compareTo(new BigDecimal("999999.99")) > 0) {
            throw new ValidationException("Ticket price must be between 0 and 999,999.99.");
        }
        Film film = films.findById(filmId);
        if (film == null) {
            throw new ResourceNotFoundException("Selected film does not exist.");
        }
        Hall hall = halls.findById(hallId);
        if (hall == null) {
            throw new ResourceNotFoundException("Selected hall does not exist.");
        }
        if (sessions.existsAtHall(hallId, startsAt)) {
            throw new ValidationException("This hall already has a screening at that time.");
        }
        return sessions.save(new CinemaSession(film, hall, startsAt, ticketPrice.setScale(2)));
    }
}
