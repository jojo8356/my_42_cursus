package edu.school21.cinema.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(name = "films")
public class Film {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(name = "release_year", nullable = false)
    private int releaseYear;

    @Column(name = "age_restriction", nullable = false)
    private int ageRestriction;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "poster_filename", length = 80)
    private String posterFilename;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Film() {
    }

    public Film(String name, int releaseYear, int ageRestriction, String description, String posterFilename) {
        this.name = name;
        this.releaseYear = releaseYear;
        this.ageRestriction = ageRestriction;
        this.description = description;
        this.posterFilename = posterFilename;
    }

    @javax.persistence.PrePersist
    protected void beforeInsert() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getReleaseYear() {
        return releaseYear;
    }

    public int getAgeRestriction() {
        return ageRestriction;
    }

    public String getDescription() {
        return description;
    }

    public String getPosterFilename() {
        return posterFilename;
    }

    public String getPosterUrl() {
        return posterFilename == null ? "/assets/images/poster-placeholder.svg" : "/images/" + posterFilename;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
