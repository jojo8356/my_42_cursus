package edu.school21.cinema.services;

import edu.school21.cinema.dto.ChatMessageView;
import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.ChatMessage;
import edu.school21.cinema.models.Film;
import edu.school21.cinema.repositories.ChatMessageRepository;
import edu.school21.cinema.repositories.FilmRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ChatService {
    public static final int MAX_MESSAGE_LENGTH = 1000;
    public static final int HISTORY_LIMIT = 20;

    private final ChatMessageRepository messages;
    private final FilmRepository films;

    public ChatService(ChatMessageRepository messages, FilmRepository films) {
        this.messages = messages;
        this.films = films;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageView> latest(long filmId) {
        if (films.findById(filmId) == null) {
            throw new ResourceNotFoundException("Film not found.");
        }
        List<ChatMessageView> result = new ArrayList<ChatMessageView>();
        for (ChatMessage message : messages.findLatestForFilm(filmId, HISTORY_LIMIT)) {
            result.add(new ChatMessageView(message));
        }
        return result;
    }

    @Transactional
    public ChatMessageView send(long filmId, String browserId, String submittedContent) {
        String identity = canonicalBrowserId(browserId);
        String content = submittedContent == null ? "" : submittedContent.trim();
        if (content.isEmpty() || content.length() > MAX_MESSAGE_LENGTH) {
            throw new ValidationException("Chat messages must contain 1–1,000 characters.");
        }
        Film film = films.findById(filmId);
        if (film == null) {
            throw new ResourceNotFoundException("Film not found.");
        }
        ChatMessage saved = messages.save(new ChatMessage(film, identity, content));
        messages.retainLatestForFilm(filmId, HISTORY_LIMIT);
        return new ChatMessageView(saved);
    }

    public static String canonicalBrowserId(String value) {
        if (value == null || !value.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) {
            throw new ValidationException("A valid browser identifier is required.");
        }
        return UUID.fromString(value).toString();
    }
}
