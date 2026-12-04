package edu.school21.cinema.dto;

import edu.school21.cinema.models.CinemaSession;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class SessionSearchResponse {
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final List<SessionItem> sessions;

    public SessionSearchResponse(List<CinemaSession> sessions) {
        this.sessions = new ArrayList<SessionItem>();
        for (CinemaSession session : sessions) {
            this.sessions.add(new SessionItem(session));
        }
    }

    public List<SessionItem> getSessions() {
        return sessions;
    }

    public static class SessionItem {
        private final long id;
        private final String dateTime;
        private final FilmSummary film;

        public SessionItem(CinemaSession session) {
            this.id = session.getId().longValue();
            this.dateTime = DATE_TIME_FORMAT.format(session.getStartsAt());
            this.film = new FilmSummary(session.getFilm().getName(), session.getFilm().getPosterUrl());
        }

        public long getId() {
            return id;
        }

        public String getDateTime() {
            return dateTime;
        }

        public FilmSummary getFilm() {
            return film;
        }
    }

    public static class FilmSummary {
        private final String name;
        private final String posterUrl;

        public FilmSummary(String name, String posterUrl) {
            this.name = name;
            this.posterUrl = posterUrl;
        }

        public String getName() {
            return name;
        }

        public String getPosterUrl() {
            return posterUrl;
        }
    }
}
