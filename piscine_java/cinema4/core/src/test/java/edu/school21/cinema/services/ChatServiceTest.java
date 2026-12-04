package edu.school21.cinema.services;

import edu.school21.cinema.dto.ChatMessageView;
import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.ChatMessage;
import edu.school21.cinema.models.Film;
import edu.school21.cinema.repositories.ChatMessageRepository;
import edu.school21.cinema.repositories.FilmRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatServiceTest {
    private ChatMessageRepository messages;
    private FilmRepository films;
    private ChatService service;

    @BeforeEach
    void setUp() {
        messages = mock(ChatMessageRepository.class);
        films = mock(FilmRepository.class);
        service = new ChatService(messages, films);
    }

    @Test
    void trimsAndPersistsMessagesForCanonicalBrowserIdentity() {
        String browser = UUID.randomUUID().toString();
        when(films.findById(7L)).thenReturn(new Film("Film", 2020, 0, "Description", null));
        when(messages.save(any(ChatMessage.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ChatMessageView saved = service.send(7L, browser.toUpperCase(), "  Hello cinema!  ");

        assertEquals("Hello cinema!", saved.getContent());
        assertEquals("Visitor " + browser.substring(0, 8), saved.getAuthor());
        verify(messages).save(any(ChatMessage.class));
        verify(messages).retainLatestForFilm(7L, ChatService.HISTORY_LIMIT);
    }

    @Test
    void rejectsEmptyLongAndMalformedMessagesWithoutSaving() {
        String browser = UUID.randomUUID().toString();
        when(films.findById(7L)).thenReturn(new Film("Film", 2020, 0, "Description", null));
        assertThrows(ValidationException.class, () -> service.send(7L, browser, "  "));
        assertThrows(ValidationException.class, () -> service.send(7L, browser, repeat('x', 1001)));
        assertThrows(ValidationException.class, () -> service.send(7L, "not-a-uuid", "hello"));
        verify(messages, never()).save(any(ChatMessage.class));
    }

    @Test
    void rejectsMessagesForUnknownFilms() {
        when(films.findById(9L)).thenReturn(null);
        assertThrows(ResourceNotFoundException.class,
                () -> service.send(9L, UUID.randomUUID().toString(), "hello"));
        verify(messages, never()).save(any(ChatMessage.class));
    }

    @Test
    void validatesFilmBeforeReturningHistory() {
        when(films.findById(9L)).thenReturn(null);
        assertThrows(ResourceNotFoundException.class, () -> service.latest(9L));
        verify(messages, never()).findLatestForFilm(9L, ChatService.HISTORY_LIMIT);
    }

    private static String repeat(char value, int count) {
        char[] values = new char[count];
        java.util.Arrays.fill(values, value);
        return new String(values);
    }
}
