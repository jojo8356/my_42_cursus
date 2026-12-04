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
import java.time.LocalDateTime;

@Entity
@Table(name = "visitor_events")
public class VisitorEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "film_id", nullable = false)
    private Film film;

    @Column(name = "browser_id", nullable = false, length = 36)
    private String browserId;

    @Column(name = "ip_address", nullable = false, length = 45)
    private String ipAddress;

    @Column(name = "visited_at", nullable = false)
    private LocalDateTime visitedAt;

    protected VisitorEvent() {
    }

    public VisitorEvent(Film film, String browserId, String ipAddress, LocalDateTime visitedAt) {
        this.film = film;
        this.browserId = browserId;
        this.ipAddress = ipAddress;
        this.visitedAt = visitedAt;
    }

    public Long getId() {
        return id;
    }

    public Film getFilm() {
        return film;
    }

    public String getBrowserId() {
        return browserId;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public LocalDateTime getVisitedAt() {
        return visitedAt;
    }
}
