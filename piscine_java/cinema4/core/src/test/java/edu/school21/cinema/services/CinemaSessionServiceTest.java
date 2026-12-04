package edu.school21.cinema.services;

import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.CinemaSession;
import edu.school21.cinema.models.Film;
import edu.school21.cinema.models.Hall;
import edu.school21.cinema.repositories.CinemaSessionRepository;
import edu.school21.cinema.repositories.FilmRepository;
import edu.school21.cinema.repositories.HallRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CinemaSessionServiceTest {
    private CinemaSessionRepository sessions;
    private FilmRepository films;
    private HallRepository halls;
    private CinemaSessionService service;

    @BeforeEach
    void setUp() {
        sessions = mock(CinemaSessionRepository.class);
        films = mock(FilmRepository.class);
        halls = mock(HallRepository.class);
        service = new CinemaSessionService(sessions, films, halls);
    }

    @Test
    void rejectsPastDatesNegativeOrOverPrecisionPricesAndUnknownReferences() {
        LocalDateTime future = LocalDateTime.now().plusDays(1);
        assertThrows(ValidationException.class, () -> service.create(1, 1, null, BigDecimal.ONE));
        assertThrows(ValidationException.class,
                () -> service.create(1, 1, LocalDateTime.now().minusMinutes(1), BigDecimal.ONE));
        assertThrows(ValidationException.class,
                () -> service.create(1, 1, future, new BigDecimal("1.001")));
        assertThrows(ValidationException.class,
                () -> service.create(1, 1, future, new BigDecimal("1000000.00")));

        when(films.findById(1L)).thenReturn(null);
        assertThrows(ResourceNotFoundException.class,
                () -> service.create(1, 1, future, new BigDecimal("4.50")));
        verify(sessions, never()).save(any(CinemaSession.class));
    }

    @Test
    void rejectsUnknownHallAndExistingTimeSlot() {
        long filmId = 1L;
        long hallId = 2L;
        LocalDateTime future = LocalDateTime.now().plusDays(1);
        when(films.findById(filmId)).thenReturn(new Film("Film", 2020, 0, "Description", null));
        when(halls.findById(hallId)).thenReturn(null);
        assertThrows(ResourceNotFoundException.class,
                () -> service.create(filmId, hallId, future, new BigDecimal("4.50")));

        when(halls.findById(hallId)).thenReturn(new Hall("Room", 80));
        when(sessions.existsAtHall(hallId, future)).thenReturn(true);
        assertThrows(ValidationException.class,
                () -> service.create(filmId, hallId, future, new BigDecimal("4.50")));
        verify(sessions, never()).save(any(CinemaSession.class));
    }

    @Test
    void createsValidSessionWithTwoDecimalPrice() {
        long filmId = 1L;
        long hallId = 2L;
        LocalDateTime future = LocalDateTime.now().plusDays(1);
        when(films.findById(filmId)).thenReturn(new Film("Film", 2020, 0, "Description", null));
        when(halls.findById(hallId)).thenReturn(new Hall("Room", 80));
        when(sessions.existsAtHall(hallId, future)).thenReturn(false);
        when(sessions.save(any(CinemaSession.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(filmId, hallId, future, new BigDecimal("4.5"));

        verify(sessions).save(any(CinemaSession.class));
    }
}
