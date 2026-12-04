package edu.school21.cinema.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Entity
@Table(name = "cinema_sessions", uniqueConstraints = @UniqueConstraint(
        name = "uk_session_hall_start", columnNames = {"hall_id", "starts_at"}))
public class CinemaSession {
    private static final DateTimeFormatter SCHEDULE_FORMAT =
            DateTimeFormatter.ofPattern("EEE · dd MMM, HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter LONG_DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy 'at' HH:mm", Locale.ENGLISH);
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "film_id", nullable = false)
    private Film film;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hall_id", nullable = false)
    private Hall hall;

    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;

    @Column(name = "ticket_price", nullable = false, precision = 8, scale = 2)
    private BigDecimal ticketPrice;

    protected CinemaSession() {
    }

    public CinemaSession(Film film, Hall hall, LocalDateTime startsAt, BigDecimal ticketPrice) {
        this.film = film;
        this.hall = hall;
        this.startsAt = startsAt;
        this.ticketPrice = ticketPrice;
    }

    public Long getId() {
        return id;
    }

    public Film getFilm() {
        return film;
    }

    public Hall getHall() {
        return hall;
    }

    public LocalDateTime getStartsAt() {
        return startsAt;
    }

    public BigDecimal getTicketPrice() {
        return ticketPrice;
    }

    public String getScheduleDisplay() {
        return startsAt.format(SCHEDULE_FORMAT);
    }

    public String getDateTimeDisplay() {
        return startsAt.format(DATE_TIME_FORMAT);
    }

    public String getLongDateTimeDisplay() {
        return startsAt.format(LONG_DATE_TIME_FORMAT);
    }
}
