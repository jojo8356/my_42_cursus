package edu.school21.cinema.repositories;

import edu.school21.cinema.models.CinemaSession;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CinemaSessionRepository extends JpaRepository<CinemaSession, Long> {
    @EntityGraph(attributePaths = {"film", "hall"})
    @Query("select s from CinemaSession s where s.id = :id")
    Optional<CinemaSession> findWithFilmAndHallById(@Param("id") long id);

    @EntityGraph(attributePaths = {"film", "hall"})
    @Query("select s from CinemaSession s order by s.startsAt, s.id")
    List<CinemaSession> findAllWithFilmAndHall();

    @EntityGraph(attributePaths = {"film", "hall"})
    @Query("select s from CinemaSession s where lower(s.film.name) like lower(:pattern) escape '!' order by s.startsAt, s.id")
    List<CinemaSession> findByFilmNamePattern(@Param("pattern") String pattern, Pageable pageRequest);

    boolean existsByHall_IdAndStartsAt(Long hallId, LocalDateTime startsAt);

    @Modifying
    @Query("delete from CinemaSession s where s.id = :id")
    int deleteSessionById(@Param("id") long id);

    default CinemaSession findById(long id) {
        return findWithFilmAndHallById(id).orElse(null);
    }

    default List<CinemaSession> findAll() {
        return findAllWithFilmAndHall();
    }

    default List<CinemaSession> findByFilmName(String filmName) {
        String escaped = filmName.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return findByFilmNamePattern("%" + escaped + "%", PageRequest.of(0, 100));
    }

    default boolean existsAtHall(long hallId, LocalDateTime startsAt) {
        return existsByHall_IdAndStartsAt(Long.valueOf(hallId), startsAt);
    }
}
