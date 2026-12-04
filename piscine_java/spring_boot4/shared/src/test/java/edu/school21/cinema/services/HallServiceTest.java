package edu.school21.cinema.services;

import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.Hall;
import edu.school21.cinema.repositories.HallRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HallServiceTest {
    private HallRepository repository;
    private HallService service;

    @BeforeEach
    void setUp() {
        repository = mock(HallRepository.class);
        service = new HallService(repository);
    }

    @Test
    void trimsNameAndCreatesHallWithinSeatLimit() {
        when(repository.findByName("Studio 4")).thenReturn(null);
        when(repository.save(any(Hall.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Hall saved = service.create("  Studio 4  ", 250);

        assertEquals("Studio 4", saved.getName());
        assertEquals(250, saved.getSeatCount());
        verify(repository).save(any(Hall.class));
    }

    @Test
    void rejectsBlankLongDuplicateNamesAndInvalidSeatCounts() {
        when(repository.findByName("Grand Hall")).thenReturn(new Hall("Grand Hall", 180));

        assertThrows(ValidationException.class, () -> service.create("  ", 20));
        assertThrows(ValidationException.class, () -> service.create(repeat('h', 81), 20));
        assertThrows(ValidationException.class, () -> service.create("Grand Hall", 20));
        assertThrows(ValidationException.class, () -> service.create("No seats", 0));
        assertThrows(ValidationException.class, () -> service.create("Too many", 10001));
        verify(repository, never()).save(any(Hall.class));
    }

    private static String repeat(char value, int count) {
        char[] result = new char[count];
        java.util.Arrays.fill(result, value);
        return new String(result);
    }
}
