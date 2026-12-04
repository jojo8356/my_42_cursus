package edu.school21.cinema.repositories;

import edu.school21.cinema.models.VisitorEvent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VisitorEventRepository extends JpaRepository<VisitorEvent, Long> {
    @EntityGraph(attributePaths = "film")
    @Query("select e from VisitorEvent e where e.film.id = :filmId order by e.visitedAt desc, e.id desc")
    List<VisitorEvent> findAllForFilm(@Param("filmId") long filmId);
}
