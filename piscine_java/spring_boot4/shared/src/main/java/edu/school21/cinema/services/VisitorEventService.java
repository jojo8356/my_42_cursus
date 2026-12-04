package edu.school21.cinema.services;

import edu.school21.cinema.dto.VisitorEventView;
import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.models.Film;
import edu.school21.cinema.models.VisitorEvent;
import edu.school21.cinema.repositories.FilmRepository;
import edu.school21.cinema.repositories.VisitorEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class VisitorEventService {
    private final VisitorEventRepository events;
    private final FilmRepository films;

    public VisitorEventService(VisitorEventRepository events, FilmRepository films) {
        this.events = events;
        this.films = films;
    }

    @Transactional
    public void recordChatVisit(long filmId, String browserId, String remoteAddress) {
        String identity = ChatService.canonicalBrowserId(browserId);
        Film film = films.findById(filmId);
        if (film == null) {
            throw new ResourceNotFoundException("Film not found.");
        }
        String ipAddress = remoteAddress == null ? "unknown" : remoteAddress.trim();
        if (ipAddress.isEmpty()) {
            ipAddress = "unknown";
        }
        if (ipAddress.length() > 45) {
            ipAddress = ipAddress.substring(0, 45);
        }
        events.save(new VisitorEvent(film, identity, ipAddress, LocalDateTime.now()));
    }

    @Transactional(readOnly = true)
    public List<VisitorEventView> history(long filmId) {
        if (films.findById(filmId) == null) {
            throw new ResourceNotFoundException("Film not found.");
        }
        List<VisitorEventView> result = new ArrayList<VisitorEventView>();
        for (VisitorEvent event : events.findAllForFilm(filmId)) {
            result.add(new VisitorEventView(event));
        }
        return result;
    }
}
